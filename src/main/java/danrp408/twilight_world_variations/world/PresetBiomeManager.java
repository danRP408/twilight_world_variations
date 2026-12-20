package danrp408.twilight_world_variations.world;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.Random;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase;
import twilightforest.TFFeature;
import twilightforest.biomes.TFBiomeBase;
import twilightforest.world.TFWorldChunkManager;

/**
 * LIMITED_MAP world chunk manager: an 80x80-chunk preset derived from the abandoned 1.7.2-era
 * preset tables, with a seeded shuffle of complete boss-theme packages.
 *
 * <p>The 5x5 preset is split into four 2x2 quadrants and a nine-cell cross. Each quadrant is a
 * single theme package: all of its themed biome cells and all associated landmarks move together.
 * Moving a package to another corner mirrors its inner/outer layout onto that corner, so an L-shaped
 * dark-forest, snowy, or swamp rim always faces outward and the Final Castle stays on the outer
 * corner of the highlands. No package ever borrows a biome cell from another theme.</p>
 *
 * <p>Package contents, matching the original preset counts:</p>
 * <ul>
 *   <li>Twilight Highlands: 2x2 highlands, Final Castle + 3 Troll Lairs (cloud castle each).</li>
 *   <li>Dark Forest: 3 dark-forest cells, Dark Tower + 2 Knight Strongholds.</li>
 *   <li>Snow / Glacier: 2 snowy-forest cells + glacier, 2 Yeti Lairs + Ice (Aurora) Tower.</li>
 *   <li>Swamp / Fire Swamp: 2 swamp cells + fire swamp, 2 Minotaur Labyrinths + Hydra Lair.</li>
 * </ul>
 *
 * <p>The nine neutral packages (Naga Courtyard, Lich Tower, Quest Grove, one small / two medium /
 * two large hollow hills and the Twilight Lake) are shuffled independently across the available
 * cross-arm cells and the inner-diagonal cell of whichever quadrant is not occupied by the
 * Highlands. Each neutral package also carries its own biome. The centre cell stays empty for the
 * custom World Tree. The lake therefore gets a different cell in every world and is no longer
 * fixed on the north arm; its outline is a seed-driven irregular shape (per-seed base radius,
 * 2/3/5-lobe angular modulation and fractal edge noise) kept inside its own 256x256 cell.</p>
 *
 * <p>The Final Castle cell uses Twilight Forest's own Highlands Center biome so that the stone
 * below the castle becomes deadrock just like the native Final Plateau. Around that cell a 32-block
 * wide Thornlands belt is returned by the biome function; both biomes use deadrock as their surface
 * and the native {@code TFBiomeThornlands.decorate} places twilight thorns on the belt.</p>
 */
public final class PresetBiomeManager extends TFWorldChunkManager {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    /** Side of one preset cell in chunks. */
    public static final int CELL_CHUNKS = 16;
    /** Preset is 5x5 cells. */
    public static final int PRESET_RADIUS = 2;
    /** Side in chunks of the preset content (-40..39). */
    public static final int PRESET_CONTENT_CHUNKS = 80;
    /** Minimum continent side: preset + at least 8 chunks of coast buffer on every side. */
    public static final int MIN_SIZE_CHUNKS = 129;

    /** Per-seed range of the lake's baseline radius; the lobes add up to +/-23% around it. */
    private static final int LAKE_MIN_BASE_RADIUS = 80;
    private static final int LAKE_BASE_RADIUS_SPREAD = 9;
    /** Maximum displacement in blocks of the lake outline by fractal edge noise. */
    private static final double LAKE_NOISE_AMPLITUDE = 12.0;
    /** Maximum seed-driven offset of the lake centre inside its reserved 256x256 cell. */
    private static final int LAKE_CENTER_JITTER = 5;
    /** Width in blocks of the Thornlands belt around the Final Castle highlands-center cell. */
    public static final int THORN_RING_WIDTH = 32;
    /** FeatureID of TFFeature.finalCastle. */
    private static final int FINAL_CASTLE_FEATURE_ID = 19;

    /** Target corners as sign pairs: left/right X, top/bottom Z. */
    private static final int[][] CORNER_SIGNS = {
        { -1, -1 }, { -1, 1 }, { 1, -1 }, { 1, 1 }
    };

    /**
     * Non-corner cells available to neutral packages: the seven cross arms other than the north
     * lake and the centre, plus the inner diagonal of non-highlands quadrants (added dynamically).
     */
    private static final int[][] NEUTRAL_ARM_CELLS = {
        { 0, -2 }, { 0, -1 }, { 0, 1 }, { 0, 2 },
        { -2, 0 }, { -1, 0 }, { 1, 0 }, { 2, 0 }
    };

    /**
     * A complete corner theme in inner-to-outer quadrant coordinates. Arrays are indexed [v][u]:
     * u=0 is the inner column (towards region X=0), u=1 the outer column; v=0 is the inner row
     * (towards region Z=0), v=1 the outer row. '\0' means the inner diagonal is deliberately left
     * for a neutral package.
     */
    private static final class CornerPackage {
        final String label;
        final char[][] biomes;
        final int[][] features;

        CornerPackage(String label, String[] biomeRows, int[][] featureRows) {
            this.label = label;
            this.biomes = new char[2][2];
            this.features = new int[2][2];
            for (int v = 0; v < 2; v++) {
                for (int u = 0; u < 2; u++) {
                    this.biomes[v][u] = biomeRows[v].charAt(u);
                    this.features[v][u] = featureRows[v][u];
                }
            }
        }
    }

    /** A single-cell neutral package, carrying its own biome and optional hollow-hill flag. */
    private static final class CellPackage {
        final String label;
        final char biomeCode;
        final int featureId;
        final boolean hollowHill;

        CellPackage(String label, char biomeCode, int featureId, boolean hollowHill) {
            this.label = label;
            this.biomeCode = biomeCode;
            this.featureId = featureId;
            this.hollowHill = hollowHill;
        }
    }

    private final World world;
    private final ModConfig.Settings settings;
    private final long worldSeed;
    private final int halfChunks;
    /** True when the finite ocean outside the continent becomes an adjustable ocean ring. */
    private final boolean outerRingEnabled;
    /** Width in blocks of the ocean ring outside the coastline when outerRingEnabled is true. */
    private final int outerRingThickness;
    /** Unmodified Twilight Forest biome layer used for the infinite outer world. */
    private final TFWorldChunkManager outerWorldBiomes;
    /** Width in blocks of the plain Twilight Forest rim between the preset edge (640) and the coast. */
    private final double edgeForestWidth;
    /** Amplitude in blocks of the fractal noise that makes the coastline ragged. */
    private final double coastRoughness;
    private final BiomeGenBase[][] presetBiomes = new BiomeGenBase[5][5];
    private final Map<Long, TFFeature> centerFeatures = new HashMap<Long, TFFeature>();
    /**
     * Exact-coordinate cache for {@link #getBiomeGenAt(int, int)}. The TF magic map samples the
     * biome of every block in a pixel (16x16 blocks) on every update pass and asks again on the
     * next pass; for unloaded chunks that goes to this manager. getBiomeAtBlock() runs coastal /
     * lake / warp / thorn noise each time, so repeated samples of the same block were recomputed
     * tens of thousands of times per tick. Cached values are identical to getBiomeAtBlock().
     */
    private final Map<Long, BiomeGenBase> biomeLookupCache = new ConcurrentHashMap<Long, BiomeGenBase>();
    private static final int BIOME_LOOKUP_CACHE_LIMIT = 262144;
    private int lakeCellX;
    private int lakeCellZ;
    private double lakeCenterX;
    private double lakeCenterZ;
    private double lakeBaseRadius;
    private double lakePhase2;
    private double lakePhase3;
    private double lakePhase5;
    private int finalCastleCellX = Integer.MIN_VALUE;
    private int finalCastleCellZ = Integer.MIN_VALUE;
    private boolean decorating = false;
    private int decorateQueryX;
    private int decorateQueryZ;
    private BiomeGenBase decorateBiome;

    /** Chebyshev half-size of the 80x80-chunk preset content in blocks (640). */
    private static final double PRESET_HALF_BLOCKS = PRESET_CONTENT_CHUNKS * 8.0;

    public PresetBiomeManager(World world, ModConfig.Settings settings) {
        super(world);
        this.world = world;
        this.settings = settings;
        this.worldSeed = world.getSeed();
        this.halfChunks = settings.limitedMapSizeChunks / 2;
        this.edgeForestWidth = settings.limitedMapEdgeForestWidth;
        this.coastRoughness = settings.limitedMapCoastRoughness;
        this.outerRingEnabled = settings.limitedMapOuterRingEnabled;
        this.outerRingThickness = settings.limitedMapOuterRingThickness;
        this.outerWorldBiomes = outerRingEnabled ? new TFWorldChunkManager(world) : null;
        Random rng = new Random(worldSeed ^ 0x9D2C5680C4A1F17L);
        initDefaultBiomes();
        initLayout(rng);
    }

    /** Defaults for cells not owned by a package: ordinary forest. */
    private void initDefaultBiomes() {
        for (int iz = 0; iz < 5; iz++) {
            for (int ix = 0; ix < 5; ix++) {
                presetBiomes[iz][ix] = TFBiomeBase.twilightForest;
            }
        }
    }

    private static BiomeGenBase biomeFor(char c) {
        switch (c) {
            case 'P':
                return BiomeGenBase.ocean;
            case 'F':
                return TFBiomeBase.twilightForest;
            case 'f':
                return TFBiomeBase.twilightForest2;
            case 'E':
                return TFBiomeBase.enchantedForest;
            case 'm':
                return TFBiomeBase.mushrooms;
            case 'M':
                return TFBiomeBase.deepMushrooms;
            case 'C':
                return TFBiomeBase.clearing;
            case 'S':
                return TFBiomeBase.tfSwamp;
            case 'Y':
                return TFBiomeBase.fireSwamp;
            case 'D':
                return TFBiomeBase.darkForest;
            case 'L':
                return TFBiomeBase.tfLake;
            case 'O':
                return TFBiomeBase.tfSnow;
            case 'G':
                return TFBiomeBase.glacier;
            case 'H':
                return TFBiomeBase.highlands;
            case 'K':
                return TFBiomeBase.highlandsCenter;
            default:
                return BiomeGenBase.ocean;
        }
    }

    private void initLayout(Random rng) {
        boolean[][] occupied = new boolean[5][5];

        // A complete themed quadrant. Rows are inner (v=0) / outer (v=1); columns inner (u=0) / outer (u=1).
        List<CornerPackage> corners = new ArrayList<CornerPackage>();
        corners.add(new CornerPackage("TWILIGHT_HIGHLANDS",
                new String[] { "HH", "HK" }, new int[][] { { 18, 18 }, { 18, 19 } }));
        corners.add(new CornerPackage("DARK_FOREST",
                new String[] { "\0D", "DD" }, new int[][] { { 0, 15 }, { 15, 14 } }));
        corners.add(new CornerPackage("SNOW_GLACIER",
                new String[] { "\0O", "OG" }, new int[][] { { 0, 17 }, { 17, 7 } }));
        corners.add(new CornerPackage("SWAMP_FIRE",
                new String[] { "\0S", "SY" }, new int[][] { { 0, 13 }, { 13, 12 } }));
        Collections.shuffle(corners, rng);

        StringBuilder cornerLog = new StringBuilder();
        for (int i = 0; i < CORNER_SIGNS.length; i++) {
            CornerPackage p = corners.get(i);
            int sx = CORNER_SIGNS[i][0];
            int sz = CORNER_SIGNS[i][1];
            for (int v = 0; v < 2; v++) {
                for (int u = 0; u < 2; u++) {
                    int rx = sx * (1 + u);
                    int rz = sz * (1 + v);
                    char biomeCode = p.biomes[v][u];
                    if (biomeCode != '\0') {
                        setCellBiome(rx, rz, biomeCode, occupied, p.label);
                    }
                    int featureId = p.features[v][u];
                    if (featureId != 0) {
                        recordFeature(TFFeature.featureList[featureId], rx, rz, p.label);
                    }
                }
            }
            if (cornerLog.length() > 0) {
                cornerLog.append(", ");
            }
            cornerLog.append(p.label).append("@corner(").append(sx * 2).append(',').append(sz * 2).append(')');
        }

        // Neutral packages are shuffled independently of the corner themes.
        List<CellPackage> neutrals = new ArrayList<CellPackage>();
        neutrals.add(new CellPackage("Naga Courtyard", 'F', 5, false));
        neutrals.add(new CellPackage("Lich Tower", 'f', 6, false));
        neutrals.add(new CellPackage("Quest Grove", 'E', 9, false));
        neutrals.add(new CellPackage("Small Hollow Hill", 'F', 1, true));
        neutrals.add(new CellPackage("Medium Hollow Hill", 'm', 2, true));
        neutrals.add(new CellPackage("Medium Hollow Hill", 'F', 2, true));
        neutrals.add(new CellPackage("Large Hollow Hill", 'M', 3, true));
        neutrals.add(new CellPackage("Large Hollow Hill", 'F', 3, true));
        neutrals.add(new CellPackage("Twilight Lake", 'L', -1, false));
        Collections.shuffle(neutrals, rng);

        List<int[]> cells = new ArrayList<int[]>();
        for (int[] arm : NEUTRAL_ARM_CELLS) {
            cells.add(new int[] { arm[0], arm[1] });
        }
        for (int[] sign : CORNER_SIGNS) {
            cells.add(new int[] { sign[0], sign[1] }); // each quadrant's u=0,v=0 inner diagonal
        }
        Collections.shuffle(cells, rng);

        StringBuilder middleLog = new StringBuilder();
        StringBuilder hillLog = new StringBuilder();
        StringBuilder lakeLog = new StringBuilder();
        int placedNeutrals = 0;
        for (int[] cell : cells) {
            if (placedNeutrals >= neutrals.size()) {
                break;
            }
            if (occupied[cell[1] + PRESET_RADIUS][cell[0] + PRESET_RADIUS]) {
                continue; // the highlands package owns its own fourth cell
            }
            CellPackage p = neutrals.get(placedNeutrals++);
            setCellBiome(cell[0], cell[1], p.biomeCode, occupied, p.label);
            if (p.featureId < 0) {
                initLakeShape(rng, cell[0], cell[1]);
                lakeLog.append("Twilight Lake(40)@(").append(cell[0]).append(',').append(cell[1])
                        .append(")center(").append(Math.round(lakeCenterX)).append(',')
                        .append(Math.round(lakeCenterZ)).append(")baseRadius=").append(lakeBaseRadius);
                continue;
            }
            TFFeature feature = TFFeature.featureList[p.featureId];
            ChunkCoordinates center = recordFeature(feature, cell[0], cell[1], p.label);
            StringBuilder target = p.hollowHill ? hillLog : middleLog;
            if (target.length() > 0) {
                target.append(", ");
            }
            target.append(feature.name).append('(').append(feature.featureID).append(")@(")
                    .append(cell[0]).append(',').append(cell[1]).append(")center(")
                    .append(center.posX).append(',').append(center.posZ).append(')');
        }
        if (placedNeutrals != neutrals.size()) {
            throw new IllegalStateException("Not enough neutral cells: placed " + placedNeutrals + " of "
                    + neutrals.size());
        }

        if (settings.debugLogging) {
            for (Map.Entry<Long, TFFeature> entry : centerFeatures.entrySet()) {
                int cx = (int) (entry.getKey() >> 32);
                int cz = (int) (long) entry.getKey();
                TFFeature feature = entry.getValue();
                int bx = (cx << 4) + 8;
                int bz = (cz << 4) + 8;
                LOGGER.info("[TwilightWorldVariations][limited_map] Placed {} id={} size={} centerChunk=({},{}) centerBlock=({},{}) biome={}",
                        feature.name, feature.featureID, feature.size, cx, cz, bx, bz,
                        getBiomeAtBlock(bx, bz).biomeName);
            }
            StringBuilder grid = new StringBuilder();
            for (int iz = 0; iz < 5; iz++) {
                if (iz > 0) {
                    grid.append('/');
                }
                for (int ix = 0; ix < 5; ix++) {
                    grid.append(presetBiomes[iz][ix].biomeName.replace("Twilight ", "T").replace(" ", "_")).append('|');
                }
            }
            LOGGER.info("[TwilightWorldVariations][limited_map] Biome grid by cell: {}", grid);
        }
        LOGGER.info("[TwilightWorldVariations][limited_map] Randomized layout for seed {}: corners=[{}], neutrals=[{}], hollowHills=[{}], lake=[{}], {} preset features total",
                worldSeed, cornerLog, middleLog, hillLog, lakeLog, centerFeatures.size());
    }

    /**
     * Draws the lake shape parameters of this world. The angular harmonics give the outline long
     * stretches, bays and peninsulas (not a circle); the fractal fbm noise roughens the shore. The
     * baseline radius is at most 88 blocks and the centre offset at most 5 blocks, so even with all
     * harmonics and noise at their maximum the lake stays inside its 256x256 reserved cell.
     */
    private void initLakeShape(Random rng, int cellX, int cellZ) {
        this.lakeCellX = cellX;
        this.lakeCellZ = cellZ;
        this.lakeCenterX = cellX * 256.0 + (rng.nextInt(2 * LAKE_CENTER_JITTER + 1) - LAKE_CENTER_JITTER);
        this.lakeCenterZ = cellZ * 256.0 + (rng.nextInt(2 * LAKE_CENTER_JITTER + 1) - LAKE_CENTER_JITTER);
        this.lakeBaseRadius = LAKE_MIN_BASE_RADIUS + rng.nextInt(LAKE_BASE_RADIUS_SPREAD);
        this.lakePhase2 = rng.nextDouble() * Math.PI * 2.0;
        this.lakePhase3 = rng.nextDouble() * Math.PI * 2.0;
        this.lakePhase5 = rng.nextDouble() * Math.PI * 2.0;
    }

    private void setCellBiome(int regionX, int regionZ, char biomeCode, boolean[][] occupied, String owner) {
        int ix = regionX + PRESET_RADIUS;
        int iz = regionZ + PRESET_RADIUS;
        if (ix < 0 || ix >= 5 || iz < 0 || iz >= 5) {
            throw new IllegalStateException("Package " + owner + " writes outside preset at (" + regionX + ","
                    + regionZ + ")");
        }
        if (occupied[iz][ix]) {
            throw new IllegalStateException("Package " + owner + " overlaps another package at (" + regionX + ","
                    + regionZ + ")");
        }
        presetBiomes[iz][ix] = biomeFor(biomeCode);
        occupied[iz][ix] = true;
    }

    /** Places a feature at its cell and returns the deterministic block centre TF uses. */
    private ChunkCoordinates recordFeature(TFFeature feature, int regionX, int regionZ, String role) {
        if (feature == null) {
            throw new IllegalStateException("Unknown TFFeature " + feature);
        }
        ChunkCoordinates center = TFFeature.getNearestCenterXYZ(regionX * CELL_CHUNKS, regionZ * CELL_CHUNKS, world);
        int centerChunkX = center.posX >> 4;
        int centerChunkZ = center.posZ >> 4;
        if (Math.abs(centerChunkX) > halfChunks || Math.abs(centerChunkZ) > halfChunks
                || Math.abs(centerChunkX) + 4 > halfChunks || Math.abs(centerChunkZ) + 4 > halfChunks) {
            throw new IllegalStateException("Preset feature " + feature + " at chunks (" + centerChunkX + ", "
                    + centerChunkZ + ") does not fit in limitedMap.sizeChunks=" + settings.limitedMapSizeChunks);
        }
        long key = featureKey(centerChunkX, centerChunkZ);
        if (centerFeatures.containsKey(key)) {
            throw new IllegalStateException("Two preset features share centre chunk (" + centerChunkX + ", "
                    + centerChunkZ + "): " + centerFeatures.get(key) + " and " + feature);
        }
        centerFeatures.put(key, feature);
        if (feature.featureID == FINAL_CASTLE_FEATURE_ID) {
            finalCastleCellX = regionX;
            finalCastleCellZ = regionZ;
        }
        return center;
    }

    /** G2: block coordinates of the preset Final Castle feature centre, or null when none was placed. */
    public ChunkCoordinates getFinalCastleCentreBlock() {
        for (Map.Entry<Long, TFFeature> entry : centerFeatures.entrySet()) {
            if (entry.getValue() != null && entry.getValue().featureID == FINAL_CASTLE_FEATURE_ID) {
                long key = entry.getKey().longValue();
                int chunkX = (int) (key >> 32);
                int chunkZ = (int) key;
                return TFFeature.getNearestCenterXYZ(chunkX, chunkZ, world);
            }
        }
        return null;
    }

    /** Cell of the reserved Twilight Lake package, in 256-block preset cells. */
    public int getLakeCellX() {
        return lakeCellX;
    }

    public int getLakeCellZ() {
        return lakeCellZ;
    }

    public double getLakeCenterX() {
        return lakeCenterX;
    }

    public double getLakeCenterZ() {
        return lakeCenterZ;
    }

    public double getLakeBaseRadius() {
        return lakeBaseRadius;
    }

    /**
     * True inside the irregular twilight lake outline. Deliberately independent of the cell
     * warping: the shape is defined in plain block coordinates around the seed-shifted centre.
     */
    public boolean isLakeWaterAt(int blockX, int blockZ) {
        if (lakeBaseRadius <= 0.0) {
            return false;
        }
        double dx = blockX + 0.5 - lakeCenterX;
        double dz = blockZ + 0.5 - lakeCenterZ;
        if (Math.abs(dx) > 135.0 || Math.abs(dz) > 135.0) {
            return false;
        }
        double distance = Math.sqrt(dx * dx + dz * dz);
        double theta = Math.atan2(dz, dx);
        double lobes = 0.10 * Math.sin(2.0 * theta + lakePhase2)
                + 0.08 * Math.sin(3.0 * theta + lakePhase3)
                + 0.05 * Math.sin(5.0 * theta + lakePhase5);
        double radius = lakeBaseRadius * (1.0 + lobes)
                + CoastNoise.fbm(worldSeed ^ 0x1A4EC0DE9L, blockX, blockZ) * LAKE_NOISE_AMPLITUDE;
        return distance <= radius;
    }

    /**
     * True on the square Thornlands belt that surrounds the Final Castle cell (Chebyshev distance
     * from the cell centre in (128, 128 + {@link #THORN_RING_WIDTH}]). Input coordinates are the
     * warped coordinates used for preset cell selection, so the belt follows the cell boundaries.
     */
    public boolean isThornRingAtWarped(int warpedX, int warpedZ) {
        if (finalCastleCellX == Integer.MIN_VALUE) {
            return false;
        }
        int dx = Math.abs(warpedX - finalCastleCellX * 256);
        int dz = Math.abs(warpedZ - finalCastleCellZ * 256);
        int chebyshev = Math.max(dx, dz);
        return chebyshev > 128 && chebyshev <= 128 + THORN_RING_WIDTH;
    }

    /**
     * True if the column at these block coordinates is land of the LIMITED_MAP continent.
     */
    public boolean isLandAtBlock(int blockX, int blockZ) {
        int chunkX = blockX >> 4;
        int chunkZ = blockZ >> 4;
        if (Math.abs(chunkX) > halfChunks || Math.abs(chunkZ) > halfChunks) {
            return false;
        }
        return coastInlandMargin(blockX, blockZ) > 0.0;
    }

    /** True when the optional boss-free infinite outer world is enabled for this world. */
    public boolean isOuterRingEnabled() {
        return outerRingEnabled;
    }

    public int getOuterRingThickness() {
        return outerRingThickness;
    }

    /**
     * Effective distance from the centre (blocks) to the coastline of the continent. The old
     * finite world boundary ({@code sizeChunks}) still clips the coast exactly as before when it is
     * smaller than the noise-shaped coast.
     */
    public double coastDistanceAt(int blockX, int blockZ) {
        double raw = PRESET_HALF_BLOCKS + edgeForestWidth
                + CoastNoise.fbm(worldSeed, blockX, blockZ) * coastRoughness;
        double halfBlocks = halfChunks * 16.0D + 8.0D;
        return Math.min(raw, halfBlocks);
    }

    /**
     * Signed distance (blocks) from this column to the noise-shaped coastline. Positive values
     * are inland; a small positive margin means the column is part of the coastal rim. The
     * noise-free coast sits at {@code 640 + edgeForestWidth} blocks from the centre (the 640-block
     * preset half-size plus the configured plain-forest rim), displaced by up to
     * {@code +/- coastRoughness} blocks of fractal noise. Both values come from main.cfg
     * ({@code limitedMap.edgeForestWidth} / {@code limitedMap.coastRoughness}); the defaults
     * (148 / 28) reproduce the previous fixed 760-816 block coast.
     */
    public double coastInlandMargin(int blockX, int blockZ) {
        if (!outerRingEnabled) {
            // Preserve the original LIMITED_MAP coast calculation bit-for-bit when the outer
            // ring option is off (including the old finite-world clipping behaviour).
            int chunkX = blockX >> 4;
            int chunkZ = blockZ >> 4;
            if (Math.abs(chunkX) > halfChunks || Math.abs(chunkZ) > halfChunks) {
                return -Math.max(1.0, coastRoughness);
            }
            double distance = Math.max(Math.abs(blockX + 0.5), Math.abs(blockZ + 0.5));
            return PRESET_HALF_BLOCKS + edgeForestWidth
                    + CoastNoise.fbm(worldSeed, blockX, blockZ) * coastRoughness - distance;
        }
        double distance = Math.max(Math.abs(blockX + 0.5), Math.abs(blockZ + 0.5));
        return coastDistanceAt(blockX, blockZ) - distance;
    }

    /**
     * Ocean ring surrounding the continent: outside the noise-shaped coast but not farther than
     * {@link #getOuterRingThickness()} blocks beyond it. Only active with outerRingEnabled.
     */
    public boolean isInOuterOceanRing(int blockX, int blockZ) {
        if (!outerRingEnabled || isLandAtBlock(blockX, blockZ)) {
            return false;
        }
        return coastInlandMargin(blockX, blockZ) > -(double) outerRingThickness;
    }

    /**
     * Boss-free infinite outer world beyond the ocean ring. Only active with outerRingEnabled.
     */
    public boolean isOuterWorld(int blockX, int blockZ) {
        if (!outerRingEnabled || isLandAtBlock(blockX, blockZ)) {
            return false;
        }
        return coastInlandMargin(blockX, blockZ) <= -(double) outerRingThickness;
    }

    /** True when every column of the chunk belongs to the boss-free infinite outer world. */
    public boolean isPureOuterChunk(int chunkX, int chunkZ) {
        if (!outerRingEnabled) {
            return false;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        // Coarse corner + centre + edge samples are monotone in Chebyshev distance except for the
        // small coastline noise; sample every 4 blocks for a safe classification.
        for (int lx = 0; lx < 16; lx += 4) {
            for (int lz = 0; lz < 16; lz += 4) {
                if (!isOuterWorld(baseX + lx + 2, baseZ + lz + 2)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** True when at least one column of the chunk belongs to the boss-free infinite outer world. */
    public boolean hasOuterWorldColumn(int chunkX, int chunkZ) {
        if (!outerRingEnabled) {
            return false;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int lx = 0; lx < 16; lx += 4) {
            for (int lz = 0; lz < 16; lz += 4) {
                if (isOuterWorld(baseX + lx + 2, baseZ + lz + 2)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * The outer world uses the unmodified Twilight Forest biome layer, but boss-bearing biomes
     * are replaced by ordinary Twilight Forest forest so no boss-themed biome generates outside
     * the ring.
     */
    public BiomeGenBase outerBiomeAt(int blockX, int blockZ) {
        if (outerWorldBiomes == null) {
            return TFBiomeBase.twilightForest;
        }
        BiomeGenBase raw = outerWorldBiomes.getBiomeGenAt(blockX, blockZ);
        return sanitizeOuterBiome(raw);
    }

    /** Maps boss-bearing Twilight Forest biomes to the ordinary forest biome. */
    public static BiomeGenBase sanitizeOuterBiome(BiomeGenBase biome) {
        if (biome == null) {
            return TFBiomeBase.twilightForest;
        }
        if (biome == TFBiomeBase.highlands || biome == TFBiomeBase.highlandsCenter
                || biome == TFBiomeBase.thornlands || biome == TFBiomeBase.glacier
                || biome == TFBiomeBase.tfSnow || biome == TFBiomeBase.fireSwamp
                || biome == TFBiomeBase.tfSwamp || biome == TFBiomeBase.darkForest
                || biome == TFBiomeBase.darkForestCenter) {
            return TFBiomeBase.twilightForest;
        }
        return biome;
    }

    public static boolean isBossBiome(BiomeGenBase biome) {
        return biome != null && sanitizeOuterBiome(biome) != biome;
    }

    /** Whitelist of structures allowed in the boss-free outer world. */
    public static boolean isAllowedOuterFeature(TFFeature feature) {
        return feature == null || feature == TFFeature.nothing || feature == TFFeature.hill1
                || feature == TFFeature.hill2 || feature == TFFeature.hill3
                || feature == TFFeature.hedgeMaze || feature == TFFeature.questIsland
                || feature == TFFeature.questGrove || feature == TFFeature.mushroomTower;
    }

    /**
     * Actual preset feature nearest to the given block coordinates (used to align Twilight
     * Forest's structure-protection aura with the feature that was really placed here rather
     * than the vanilla feature-grid lookup).
     */
    public TFFeature getActualFeatureNear(int blockX, int blockZ) {
        int cx = blockX >> 4;
        int cz = blockZ >> 4;
        TFFeature best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Map.Entry<Long, TFFeature> entry : centerFeatures.entrySet()) {
            long key = entry.getKey().longValue();
            int fcx = (int) (key >> 32);
            int fcz = (int) key;
            double dx = fcx - cx;
            double dz = fcz - cz;
            double dist = dx * dx + dz * dz;
            if (dist < bestDistance) {
                bestDistance = dist;
                best = entry.getValue();
            }
        }
        return bestDistance <= 100.0D ? best : null; // within 10 chunks of the structure centre
    }

    /**
     * Bounding box in blocks [minX, minZ, maxX, maxZ] of the preset Naga Courtyard including a
     * safety margin, or null when this layout has no Naga Courtyard. Used to suppress cave and
     * ravine generation in the courtyard.
     */
    public int[] getNagaCourtyardBoundsBlocks() {
        for (Map.Entry<Long, TFFeature> entry : centerFeatures.entrySet()) {
            if (entry.getValue() == TFFeature.nagaCourtyard) {
                long key = entry.getKey().longValue();
                int centerX = ((int) (key >> 32) << 4) + 8;
                int centerZ = ((int) key << 4) + 8;
                // ComponentTFNagaCourtyardMain: RADIUS 44, bounding box width 94 (x-44 .. x+49);
                // add 8 blocks around it so edge terraces/hedges are covered as well.
                return new int[] { centerX - 44 - 8, centerZ - 44 - 8, centerX + 49 + 8, centerZ + 49 + 8 };
            }
        }
        return null;
    }

    /** True if the chunk intersects the preset Naga Courtyard (used to skip cave/ravine carving). */
    public boolean isNagaCourtyardChunk(int chunkX, int chunkZ) {
        int[] bounds = getNagaCourtyardBoundsBlocks();
        if (bounds == null) {
            return false;
        }
        int minChunkX = Math.floorDiv(bounds[0], 16);
        int maxChunkX = Math.floorDiv(bounds[2], 16);
        int minChunkZ = Math.floorDiv(bounds[1], 16);
        int maxChunkZ = Math.floorDiv(bounds[3], 16);
        return chunkX >= minChunkX && chunkX <= maxChunkX && chunkZ >= minChunkZ && chunkZ <= maxChunkZ;
    }

    /** True if any column of this chunk belongs to the continent. */
    public boolean hasLandInChunk(int chunkX, int chunkZ) {
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                if (isLandAtBlock(baseX + lx, baseZ + lz)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Biome for the final terrain. Ocean outside the noise-shaped coast, the shuffled preset biome
     * on land, and a thin warped border between neighbouring cells. Twilight Lake cells are
     * reserved as an irregular, seed-shaped lake inside its own cell; everything beyond its shore is
     * ordinary twilight forest. Around the Final Castle cell the function returns Thornlands.
     */
    public BiomeGenBase getBiomeAtBlock(int blockX, int blockZ) {
        if (isOuterWorld(blockX, blockZ)) {
            return outerBiomeAt(blockX, blockZ);
        }
        if (!isLandAtBlock(blockX, blockZ)) {
            return BiomeGenBase.ocean;
        }
        if (isLakeWaterAt(blockX, blockZ)) {
            return TFBiomeBase.tfLake;
        }
        double warpX = CoastNoise.noise(worldSeed ^ 0x0D47C0DE4L, blockX, blockZ, 23) * 18.0;
        double warpZ = CoastNoise.noise(worldSeed ^ 0x0E57C0DE5L, blockX, blockZ, 23) * 18.0;
        int wx = blockX + (int) Math.round(warpX);
        int wz = blockZ + (int) Math.round(warpZ);
        if (isThornRingAtWarped(wx, wz)) {
            return TFBiomeBase.thornlands;
        }
        int cellX = Math.floorDiv(wx + 128, 256);
        int cellZ = Math.floorDiv(wz + 128, 256);
        if (cellX >= -PRESET_RADIUS && cellX <= PRESET_RADIUS && cellZ >= -PRESET_RADIUS && cellZ <= PRESET_RADIUS) {
            BiomeGenBase biome = presetBiomes[cellZ + PRESET_RADIUS][cellX + PRESET_RADIUS];
            if (biome == TFBiomeBase.tfLake) {
                // Inside the shaped outline the early isLakeWaterAt check already returned tfLake;
                // here we are on the forest rim of the lake's reserved cell.
                return TFBiomeBase.twilightForest;
            }
            return biome;
        }
        return TFBiomeBase.twilightForest;
    }

    @Override
    public BiomeGenBase getBiomeGenAt(int x, int z) {
        if (decorating && decorateBiome != null && x == decorateQueryX && z == decorateQueryZ) {
            return decorateBiome;
        }
        if (isOuterWorld(x, z)) {
            return outerBiomeAt(x, z);
        }
        return getBiomeAtBlockCached(x, z);
    }

    /** Same result as {@link #getBiomeAtBlock(int, int)}, memoised per exact block coordinate. */
    private BiomeGenBase getBiomeAtBlockCached(int blockX, int blockZ) {
        Long key = Long.valueOf((((long) blockX) << 32) ^ ((long) blockZ & 0xFFFFFFFFL));
        BiomeGenBase cached = biomeLookupCache.get(key);
        if (cached != null) {
            return cached;
        }
        BiomeGenBase computed = getBiomeAtBlock(blockX, blockZ);
        if (computed == null) {
            computed = TFBiomeBase.twilightForest;
        }
        if (biomeLookupCache.size() >= BIOME_LOOKUP_CACHE_LIMIT) {
            biomeLookupCache.clear();
        }
        biomeLookupCache.put(key, computed);
        return computed;
    }

    /**
     * Prepares the decoration of one chunk. Twilight Forest's chunk populator asks the world for
     * the biome at (chunkBlockX + 16, chunkBlockZ + 16) - the south-east corner of the chunk, which
     * on our 256-block preset cells is frequently a neighbouring cell. It would then fill this
     * chunk with the neighbouring biome's trees (ordinary Twilight Oaks in a Dark Forest patch or
     * in the lake). For the single decoration lookup of this chunk we answer with the chunk's own
     * centre biome instead.
     */
    public void beginChunkDecoration(int chunkX, int chunkZ) {
        int blockX = chunkX << 4;
        int blockZ = chunkZ << 4;
        this.decorateQueryX = blockX + 16;
        this.decorateQueryZ = blockZ + 16;
        this.decorateBiome = getBiomeAtBlock(blockX + 8, blockZ + 8);
        this.decorating = this.decorateBiome != null;
    }

    public void endChunkDecoration() {
        this.decorating = false;
        this.decorateBiome = null;
    }

    /** Biome used for decorating the chunk whose decoration is currently active. */
    public BiomeGenBase getDecorationBiome() {
        return decorateBiome;
    }

    /**
     * The preset cell biome at these block coordinates without the border warping. Used to keep
     * lake / dark-forest dependent decoration out of those cells even along their warped borders.
     */
    public BiomeGenBase getUnwarpedPresetBiome(int blockX, int blockZ) {
        int cellX = Math.floorDiv(blockX + 128, 256);
        int cellZ = Math.floorDiv(blockZ + 128, 256);
        if (cellX >= -PRESET_RADIUS && cellX <= PRESET_RADIUS && cellZ >= -PRESET_RADIUS && cellZ <= PRESET_RADIUS) {
            return presetBiomes[cellZ + PRESET_RADIUS][cellX + PRESET_RADIUS];
        }
        return TFBiomeBase.twilightForest;
    }

    /**
     * True inside the lake outline or within {@code margin} blocks outside it. Deliberately
     * unwarped like {@link #isLakeWaterAt(int, int)}, so decorations can keep clear of the water.
     */
    public boolean isNearLakeAt(int blockX, int blockZ, double margin) {
        if (lakeBaseRadius <= 0.0) {
            return false;
        }
        double dx = blockX + 0.5 - lakeCenterX;
        double dz = blockZ + 0.5 - lakeCenterZ;
        double limit = 135.0 + margin;
        if (Math.abs(dx) > limit || Math.abs(dz) > limit) {
            return false;
        }
        double distance = Math.sqrt(dx * dx + dz * dz);
        double theta = Math.atan2(dz, dx);
        double lobes = 0.10 * Math.sin(2.0 * theta + lakePhase2)
                + 0.08 * Math.sin(3.0 * theta + lakePhase3)
                + 0.05 * Math.sin(5.0 * theta + lakePhase5);
        double radius = lakeBaseRadius * (1.0 + lobes)
                + CoastNoise.fbm(worldSeed ^ 0x1A4EC0DE9L, blockX, blockZ) * LAKE_NOISE_AMPLITUDE;
        return distance <= radius + margin;
    }

    /**
     * TFWorldChunkManager samples its own GenLayer chain here, which knows nothing about the
     * LIMITED_MAP preset layout. The largest user of that check is TF's hollow Twilight Oak
     * generator: judged against the vanilla layer it placed giant oaks inside our lake and inside
     * Dark Forest patches. Sampling the actual preset biome function fixes that. In addition the
     * reserved lake cell and Dark Forest cells are never considered viable for such placements,
     * even on their warped borders.
     */
    @Override
    @SuppressWarnings("rawtypes")
    public boolean areBiomesViable(int x, int z, int radius, List allowedBiomes) {
        for (int bx = x - radius; bx <= x + radius; bx += 4) {
            for (int bz = z - radius; bz <= z + radius; bz += 4) {
                if (isOuterWorld(bx, bz)) {
                    if (!allowedBiomes.contains(outerBiomeAt(bx, bz))) {
                        return false;
                    }
                    continue;
                }
                if (settings.worldTreeEnabled && WorldTreeGenerator.isInsideClearing(bx, bz)) {
                    // No hollow Twilight Oaks inside the open clearing around the World Tree.
                    return false;
                }
                BiomeGenBase biome = getBiomeAtBlock(bx, bz);
                if (!allowedBiomes.contains(biome)) {
                    return false;
                }
                BiomeGenBase raw = getUnwarpedPresetBiome(bx, bz);
                if (raw == TFBiomeBase.darkForest || raw == TFBiomeBase.darkForestCenter
                        || raw == TFBiomeBase.tfLake) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public float[] getRainfall(float[] rainfall, int x, int z, int width, int length) {
        int area = width * length;
        if (rainfall == null || rainfall.length < area) {
            rainfall = new float[area];
        }
        for (int dz = 0; dz < length; dz++) {
            for (int dx = 0; dx < width; dx++) {
                int bx = x + dx;
                int bz = z + dz;
                BiomeGenBase biome = isOuterWorld(bx, bz) ? outerBiomeAt(bx, bz) : getBiomeAtBlock(bx, bz);
                rainfall[dx + dz * width] = Math.min(1.0F, biome.getIntRainfall() / 65536.0F);
            }
        }
        return rainfall;
    }

    @Override
    public BiomeGenBase[] getBiomesForGeneration(BiomeGenBase[] biomes, int x, int z, int length, int width) {
        int area = length * width;
        if (biomes == null || biomes.length < area) {
            biomes = new BiomeGenBase[area];
        }
        BiomeGenBase[] normal = null;
        if (outerRingEnabled && outerWorldBiomes != null) {
            normal = new BiomeGenBase[area];
            normal = outerWorldBiomes.getBiomesForGeneration(normal, x, z, length, width);
        }
        for (int dz = 0; dz < width; dz++) {
            for (int dx = 0; dx < length; dx++) {
                int bx = (x + dx) << 2;
                int bz = (z + dz) << 2;
                int idx = dx + dz * length;
                if (normal != null && isOuterWorld(bx, bz)) {
                    biomes[idx] = sanitizeOuterBiome(normal[idx]);
                } else {
                    biomes[idx] = getBiomeAtBlock(bx, bz);
                }
            }
        }
        return biomes;
    }

    @Override
    public BiomeGenBase[] loadBlockGeneratorData(BiomeGenBase[] biomes, int x, int z, int width, int depth) {
        return getBiomeGenAt(biomes, x, z, width, depth, true);
    }

    @Override
    public BiomeGenBase[] getBiomeGenAt(BiomeGenBase[] biomes, int x, int z, int width, int length,
            boolean cacheFlag) {
        int area = width * length;
        if (biomes == null || biomes.length < area) {
            biomes = new BiomeGenBase[area];
        }
        BiomeGenBase[] normal = null;
        if (outerRingEnabled && outerWorldBiomes != null) {
            normal = new BiomeGenBase[area];
            normal = outerWorldBiomes.getBiomeGenAt(normal, x, z, width, length, cacheFlag);
        }
        for (int dz = 0; dz < length; dz++) {
            for (int dx = 0; dx < width; dx++) {
                int bx = x + dx;
                int bz = z + dz;
                int idx = dx + dz * width;
                if (normal != null && isOuterWorld(bx, bz)) {
                    biomes[idx] = sanitizeOuterBiome(normal[idx]);
                } else {
                    biomes[idx] = getBiomeAtBlock(bx, bz);
                }
            }
        }
        return biomes;
    }

    @Override
    public TFFeature getFeatureAt(int mapX, int mapZ, World worldIn) {
        if (isOuterWorld(mapX + 8, mapZ + 8)) {
            TFFeature outer = super.getFeatureAt(mapX, mapZ, worldIn);
            return isAllowedOuterFeature(outer) ? (outer != null ? outer : TFFeature.nothing) : TFFeature.nothing;
        }
        TFFeature feature = centerFeatures.get(featureKey(mapX >> 4, mapZ >> 4));
        return feature != null ? feature : TFFeature.nothing;
    }

    @Override
    public boolean isInFeatureChunk(World worldIn, int mapX, int mapZ) {
        if (isOuterWorld(mapX + 8, mapZ + 8)) {
            if (!super.isInFeatureChunk(worldIn, mapX, mapZ)) {
                return false;
            }
            TFFeature outer = getFeatureAt(mapX, mapZ, worldIn);
            return outer != null && outer != TFFeature.nothing;
        }
        return centerFeatures.containsKey(featureKey(mapX >> 4, mapZ >> 4));
    }

    @Override
    public int getFeatureID(int mapX, int mapZ, World worldIn) {
        return getFeatureAt(mapX, mapZ, worldIn).featureID;
    }

    @Override
    public void cleanupCache() {
        super.cleanupCache();
        if (outerWorldBiomes != null) {
            outerWorldBiomes.cleanupCache();
        }
    }

    private static long featureKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ ((long) chunkZ & 0xFFFFFFFFL);
    }
}
