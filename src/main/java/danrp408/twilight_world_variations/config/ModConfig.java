package danrp408.twilight_world_variations.config;

import java.io.File;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.Property;

/**
 * Reads {@code config/twilight_world_variations/main.cfg} in mod pre-initialisation.
 *
 * <p>All values are copied into a {@link Settings} snapshot when a world is loaded, so that
 * chunk generation inside one dimension stays consistent.</p>
 */
public final class ModConfig {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    public static final String GENERAL = "general";
    public static final String WORLD_TREE = "worldTree";
    public static final String LIMITED_MAP = "limitedMap";
    public static final String SKYLANDS = "skylands";
    public static final String AURORA = "aurora";
    public static final String FLORA = "worldTreeFlora";
    public static final String FINAL_BOSS = "finalBoss";

    public static WorldVariation variation = WorldVariation.NORMAL;
    public static boolean debugLogging = false;
    public static boolean worldTreeEnabled = true;
    /** Spawn one kobold named "Final Boss" with 1024 health points inside the Final Castle purple force-field gazebo. */
    public static boolean finalBossEnabled = false;
    public static int limitedMapSizeChunks = 129;
    public static int limitedMapEdgeForestWidth = 148;
    public static int limitedMapCoastRoughness = 28;
    public static int skylandsCellChunks = 8;
    public static int skylandsRadiusMin = 76;
    public static int skylandsRadiusMax = 104;
    public static int skylandsChancePercent = 85;
    public static int skylandsIslandDepth = 12;
    /** Base radius (blocks) of the innermost World Tree aurora ribbon (client-side visual). */
    public static int auroraRingRadius = 24;
    /** Maximum distance (blocks) from the World Tree centre at which the aurora is rendered. */
    public static int auroraVisibleRange = 320;
    /** World Tree ground flora (G14): vanilla flowers and glowing magical plants, weighted. */
    public static boolean worldTreeFloraEnabled = true;
    public static int floraVanillaFlowerWeight = 30;
    public static int floraStarBloomWeight = 20;
    public static int floraGlowGrassWeight = 14;
    public static int floraMoonLilyWeight = 14;
    public static int floraPlantsPerTree = 450;

    private ModConfig() {
    }

    public static void load(File configDirectory) {
        File dir = new File(configDirectory, TwilightWorldVariations.MODID);
        if (!dir.exists() && !dir.mkdirs()) {
            LOGGER.warn("[TwilightWorldVariations] Could not create config directory {}", dir.getAbsolutePath());
        }
        Configuration cfg = new Configuration(new File(dir, "main.cfg"));
        try {
            cfg.load();
        } catch (RuntimeException e) {
            LOGGER.error("[TwilightWorldVariations] Failed to read main.cfg, using defaults", e);
        }
        // Old configuration files still carry keys that no longer exist in this version.
        removeLegacyKey(cfg, LIMITED_MAP, "oceanLevel");
        removeLegacyKey(cfg, LIMITED_MAP, "oceanFloor");

        String variationComment = "Twilight Forest world variation. NORMAL = unchanged; SKYLANDS = floating biome islands in the void; LIMITED_MAP = one square continent surrounded by an ocean. Applies when a world/dimension loads. Default: NORMAL.";
        Property variationProp = cfg.get(GENERAL, "worldVariation", WorldVariation.NORMAL.name(), variationComment);
        variationProp.comment = variationComment;
        WorldVariation parsed = WorldVariation.parse(variationProp.getString());
        if (parsed == null) {
            LOGGER.warn("[TwilightWorldVariations] Unknown worldVariation '{}', falling back to NORMAL",
                    variationProp.getString());
            parsed = WorldVariation.NORMAL;
        }
        variation = parsed;

        String debugComment = "Write generation statistics and timing for the key chunk generation path to the log. Default: false.";
        Property debugProp = cfg.get(GENERAL, "debugLogging", false, debugComment);
        debugProp.comment = debugComment;
        debugLogging = debugProp.getBoolean(false);
        String treeComment = "Generate the World Tree at the centre of the LIMITED_MAP continent. Has no effect in NORMAL or SKYLANDS. Default: true.";
        Property treeProp = cfg.get(WORLD_TREE, "enabled", true, treeComment);
        treeProp.comment = treeComment;
        worldTreeEnabled = treeProp.getBoolean(true);
        String finalBossComment = "Spawn a Final Boss Spawner (Twilight Forest's boss spawner block, tile.TFBossSpawner:9) above the \"Final Boss Here\" sign inside the purple force-field gazebo on top of the Twilight Forest Final Castle. When a player approaches the spawner (and the difficulty is not Peaceful), it spawns a kobold named \"Final Boss\" with 1024 health points and removes the spawner block. The spawner is placed once per world. Works in any world variant where a Final Castle exists. Default: false.";
        Property finalBossProp = cfg.get(FINAL_BOSS, "enabled", false, finalBossComment);
        finalBossProp.comment = finalBossComment;
        finalBossEnabled = finalBossProp.getBoolean(false);

        limitedMapSizeChunks = readInt(cfg, LIMITED_MAP, "sizeChunks", 129, 129, 1025,
                "Side length of the square continent in chunks (odd, min 129, max 1025; even values are rounded up to the next odd number). The fixed 5x5 preset covers 80x80 chunks (640 blocks from the centre); the coast lies at 640 + edgeForestWidth +/- coastRoughness blocks from the centre (defaults 148 / 28 give 760-816). 129 chunks (64 chunks each side of centre) leave room for the default preset, rim and open ocean; the effective coast is clipped at half of sizeChunks in blocks.");
        if ((limitedMapSizeChunks & 1) == 0) {
            limitedMapSizeChunks++;
            LOGGER.warn("[TwilightWorldVariations] limitedMap.sizeChunks must be odd; using {}", limitedMapSizeChunks);
        }
        limitedMapEdgeForestWidth = readInt(cfg, LIMITED_MAP, "edgeForestWidth", 148, 0, 2048,
                "Width in blocks of the plain Twilight Forest rim outside the 80x80-chunk preset content: the edge forest ring lies between 640 blocks from the centre (the preset edge) and the noise-free coastline. 0 means no plain-forest rim at all (the coast starts right at the preset edge, moved in or out by coastRoughness). The effective coast is also limited by sizeChunks (half size in blocks = sizeChunks * 8); a rim wider than sizeChunks * 8 - 640 is cut off by the limited world size. With very small values outer structures (the Final Castle reaches about 723 blocks) can end up in the ocean.");
        limitedMapCoastRoughness = readInt(cfg, LIMITED_MAP, "coastRoughness", 28, 0, 256,
                "Amplitude in blocks of the fractal noise that makes the coastline ragged. The shoreline can move up to +/- this many blocks around the noise-free coast (640 + edgeForestWidth blocks from the centre). 0 gives a straight, noise-free square coast; larger values give a more ragged, mottled coast. Applies to the LIMITED_MAP ocean only.");
        skylandsCellChunks = readInt(cfg, SKYLANDS, "cellSizeChunks", 8, 2, 64,
                "Deprecated / ignored since G17: SKYLANDS now uses the original Twilight Forest 16x16-chunk feature grid as its cell grid (kept for config compatibility only).");
        skylandsRadiusMin = readInt(cfg, SKYLANDS, "radiusMin", 76, 4, 512,
                "G17 SKYLANDS: minimum horizontal radius (blocks) of the floating island built for one kept TF feature-grid cell; the island is centred on the cell's original feature centre and shaped as an irregular rounded blob. Default 76; with radiusMax 104 the largest blob stays below the 128-block half-cell so neighbouring islands keep a void gap.");
        skylandsRadiusMax = readInt(cfg, SKYLANDS, "radiusMax", 104, 4, 512,
                "G17 SKYLANDS: maximum horizontal radius (blocks) of the floating island built for one kept TF feature-grid cell (see radiusMin). Default 104. TF structures get their own larger island derived from their bounding box regardless of this value.");
        if (skylandsRadiusMax < skylandsRadiusMin) {
            int tmp = skylandsRadiusMin;
            skylandsRadiusMin = skylandsRadiusMax;
            skylandsRadiusMax = tmp;
            LOGGER.warn("[TwilightWorldVariations] Swapped skylands radiusMin/radiusMax because min > max");
        }
        skylandsChancePercent = readInt(cfg, SKYLANDS, "islandChance", 85, 0, 100,
                "G17 SKYLANDS: percentage (0-100) of TF feature-grid cells that are KEPT as floating islands; the remaining cells vanish into the void. Deterministic per world seed and cell. Default 85 (15% of cells vanish). The four special cells (Hydra Lair, Dark Tower, Aurora Palace/iceTower, Final Castle) are always kept and each additionally hosts its guaranteed subsidiary structure.");
        skylandsIslandDepth = readInt(cfg, SKYLANDS, "islandDepth", 12, 2, 80,
                "Maximum number of terrain layers kept below the surface at the centre of a skyland island (the underside is sealed with stone; columns get thinner toward the island rim). Default 12.");

        auroraRingRadius = readInt(cfg, AURORA, "ringRadius", 24, 4, 512,
                "Base radius in blocks of the innermost World Tree aurora ribbon. Seven ribbons are drawn, each 6.5 blocks further out, so the outermost ribbon is ringRadius + 39 blocks (default 24 gives radii 24-63 blocks around the World Tree centre). Client-side visual only; applies in Twilight Forest LIMITED_MAP worlds with the World Tree enabled.");
        auroraVisibleRange = readInt(cfg, AURORA, "visibleRange", 320, 32, 1024,
                "Maximum distance in blocks from the World Tree centre at which the aurora ribbons are rendered. Inside about 31% of this range they render at full strength and fade linearly to zero at the limit (default 320: full strength within 100 blocks, nothing beyond 320). Client-side visual only; applies in Twilight Forest LIMITED_MAP worlds with the World Tree enabled.");

        String floraEnabledComment = "Generate flowers and glowing magical plants on the ground around the World Tree (LIMITED_MAP only; natural grass/dirt columns inside the clearing). Default: true.";
        Property floraEnabledProp = cfg.get(FLORA, "enabled", true, floraEnabledComment);
        floraEnabledProp.comment = floraEnabledComment;
        worldTreeFloraEnabled = floraEnabledProp.getBoolean(true);
        floraVanillaFlowerWeight = readInt(cfg, FLORA, "vanillaFlowerWeight", 30, 0, 1000,
                "Weight of vanilla flowers (dandelion, poppy, blue orchid, allium, azure bluet, tulips, oxeye daisy) in the World Tree ground flora mix. 0 disables vanilla flowers.");
        floraStarBloomWeight = readInt(cfg, FLORA, "starBloomWeight", 20, 0, 1000,
                "Weight of star bloom (1-block-high cyan/violet glowing flower, light level 9) in the World Tree ground flora mix. 0 disables it.");
        floraGlowGrassWeight = readInt(cfg, FLORA, "glowGrassWeight", 14, 0, 1000,
                "Weight of glow grass (1-block-high teal glowing grass tuft, light level 6) in the World Tree ground flora mix. 0 disables it.");
        floraMoonLilyWeight = readInt(cfg, FLORA, "moonLilyWeight", 14, 0, 1000,
                "Weight of moon lily (2-block-high pale violet glowing flower, light level 9; placed only where both blocks are free) in the World Tree ground flora mix. 0 disables it.");
        floraPlantsPerTree = readInt(cfg, FLORA, "plantsPerTree", 450, 0, 2000,
                "How many ground plants to place around each World Tree (target count; placement is attempted up to 8x that many times on free natural soil columns within radius 8..70 of the centre). Default 450 (denser since G15). 0 disables flora generation.");

        try {
            // Always save: every key exists with a default, missing keys are added, comments carry
            // the default value and obsolete keys removed above stay removed.
            cfg.save();
        } catch (RuntimeException e) {
            LOGGER.warn("[TwilightWorldVariations] Could not save main.cfg: {}", e.toString());
        }
        LOGGER.info("[TwilightWorldVariations] Configuration loaded from {}: variation={} (default NORMAL), debugLogging={} (default false), worldTree.enabled={} (default true), limitedMap.sizeChunks={} (default 129), limitedMap.edgeForestWidth={} (default 148), limitedMap.coastRoughness={} (default 28), skylands.cellSizeChunks={} (default 8), skylands.radiusMin={} (default 76), skylands.radiusMax={} (default 104), skylands.islandChance={} (default 85), skylands.islandDepth={} (default 12), aurora.ringRadius={} (default 24), aurora.visibleRange={} (default 320), worldTreeFlora.enabled={} (default true), flora.vanillaFlowerWeight={} (default 30), flora.starBloomWeight={} (default 20), flora.glowGrassWeight={} (default 14), flora.moonLilyWeight={} (default 14), flora.plantsPerTree={} (default 450), finalBoss.enabled={} (default false)",
                cfg.getConfigFile().getAbsolutePath(), variation, debugLogging, worldTreeEnabled, limitedMapSizeChunks,
                limitedMapEdgeForestWidth, limitedMapCoastRoughness, skylandsCellChunks, skylandsRadiusMin,
                skylandsRadiusMax, skylandsChancePercent, skylandsIslandDepth, auroraRingRadius, auroraVisibleRange,
                worldTreeFloraEnabled, floraVanillaFlowerWeight, floraStarBloomWeight, floraGlowGrassWeight,
                floraMoonLilyWeight, floraPlantsPerTree, finalBossEnabled);
    }

    private static int readInt(Configuration cfg, String category, String key, int defaultValue, int min, int max,
            String comment) {
        String fullComment = comment + " Default: " + defaultValue + " (range " + min + "-" + max + ").";
        Property prop = cfg.get(category, key, defaultValue, fullComment);
        prop.comment = fullComment;
        int raw = prop.getInt(defaultValue);
        int clamped = Math.max(min, Math.min(max, raw));
        if (clamped != raw) {
            LOGGER.warn("[TwilightWorldVariations] {}.{}={} is outside [{}, {}]; using {}", category, key, raw, min,
                    max, clamped);
        }
        if (clamped != raw) {
            prop.set(clamped);
        }
        return clamped;
    }

    /** Removes a key that existed in an older version of the mod, if the loaded configuration has it. */
    private static void removeLegacyKey(Configuration cfg, String category, String key) {
        String lower = category.toLowerCase(java.util.Locale.ROOT);
        if (!cfg.hasCategory(lower)) {
            return;
        }
        ConfigCategory cat = cfg.getCategory(lower);
        if (cat != null && cat.getValues() != null && cat.getValues().containsKey(key)) {
            cat.remove(key);
            LOGGER.info("[TwilightWorldVariations] Removed obsolete config key {}.{}", category, key);
        }
    }

    /** Immutable copy of the configuration for one world/dimension. */
    public static Settings snapshot() {
        return new Settings(variation, debugLogging, worldTreeEnabled, limitedMapSizeChunks,
                limitedMapEdgeForestWidth, limitedMapCoastRoughness, skylandsCellChunks, skylandsRadiusMin,
                skylandsRadiusMax, skylandsChancePercent, skylandsIslandDepth, worldTreeFloraEnabled,
                floraVanillaFlowerWeight, floraStarBloomWeight, floraGlowGrassWeight, floraMoonLilyWeight,
                floraPlantsPerTree);
    }

    public static final class Settings {
        public final WorldVariation variation;
        public final boolean debugLogging;
        public final boolean worldTreeEnabled;
        public final int limitedMapSizeChunks;
        public final int limitedMapEdgeForestWidth;
        public final int limitedMapCoastRoughness;
        public final int skylandsCellChunks;
        public final int skylandsRadiusMin;
        public final int skylandsRadiusMax;
        public final int skylandsChancePercent;
        public final int skylandsIslandDepth;
        public final boolean worldTreeFloraEnabled;
        public final int floraVanillaFlowerWeight;
        public final int floraStarBloomWeight;
        public final int floraGlowGrassWeight;
        public final int floraMoonLilyWeight;
        public final int floraPlantsPerTree;

        private Settings(WorldVariation variation, boolean debugLogging, boolean worldTreeEnabled,
                int limitedMapSizeChunks, int limitedMapEdgeForestWidth, int limitedMapCoastRoughness,
                int skylandsCellChunks, int skylandsRadiusMin, int skylandsRadiusMax, int skylandsChancePercent,
                int skylandsIslandDepth, boolean worldTreeFloraEnabled, int floraVanillaFlowerWeight,
                int floraStarBloomWeight, int floraGlowGrassWeight, int floraMoonLilyWeight, int floraPlantsPerTree) {
            this.variation = variation;
            this.debugLogging = debugLogging;
            this.worldTreeEnabled = worldTreeEnabled;
            this.limitedMapSizeChunks = limitedMapSizeChunks;
            this.limitedMapEdgeForestWidth = limitedMapEdgeForestWidth;
            this.limitedMapCoastRoughness = limitedMapCoastRoughness;
            this.skylandsCellChunks = skylandsCellChunks;
            this.skylandsRadiusMin = skylandsRadiusMin;
            this.skylandsRadiusMax = skylandsRadiusMax;
            this.skylandsChancePercent = skylandsChancePercent;
            this.skylandsIslandDepth = skylandsIslandDepth;
            this.worldTreeFloraEnabled = worldTreeFloraEnabled;
            this.floraVanillaFlowerWeight = floraVanillaFlowerWeight;
            this.floraStarBloomWeight = floraStarBloomWeight;
            this.floraGlowGrassWeight = floraGlowGrassWeight;
            this.floraMoonLilyWeight = floraMoonLilyWeight;
            this.floraPlantsPerTree = floraPlantsPerTree;
        }
    }
}
