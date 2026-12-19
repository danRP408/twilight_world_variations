package danrp408.twilight_world_variations.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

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
 * G17 SKYLANDS world chunk manager.
 *
 * <p>The world keeps the original Twilight Forest biome generation (this class inherits every
 * biome method from {@link TFWorldChunkManager} and never replaces the biome layers) and the
 * original TF 16x16-chunk feature grid: every feature "cell" still owns the feature Twilight
 * Forest places there, at its original seed-derived centre chunk.</p>
 *
 * <p>What changes is existence. Every feature cell is either kept (it becomes one floating island
 * in {@link SkylandsTransformer}) or vanished (void). The roll is deterministic per world seed and
 * cell: {@code unit(hash(seed, rx, rz, SALT_KEEP)) * 100 < skylands.islandChance}. The four late
 * game boss cells never vanish and additionally host a guaranteed subsidiary structure in the
 * same cell:</p>
 * <ul>
 *   <li>Hydra Lair (12) -> Labyrinth / Minotaur Maze (13)</li>
 *   <li>Dark Tower (14) -> Knight Stronghold (15)</li>
 *   <li>Aurora Palace / TFFeature.iceTower (7) -> Yeti Lairs (17)</li>
 *   <li>Final Castle (19) -> Troll Caves (18), whose structure includes the cloud castle / cloud
 *       cottage components</li>
 * </ul>
 *
 * <p>Feature queries ({@code isInFeatureChunk}, {@code getFeatureAt}, {@code getFeatureID}) answer
 * with: nothing for vanished cells; the original TF feature at its original centre chunk for kept
 * cells; and additionally the subsidiary feature at one extra "subsidiary spot" chunk inside each
 * special cell. TF's structure generator ({@code StructureTFMajorFeatureStart}) takes the feature
 * from {@code TFFeature.getFeatureDirectlyAt(chunkX, chunkZ, world)}, which goes through these
 * overrides, so the subsidiary structure is built at that spot. The same overrides feed the TF
 * magic map ({@code ItemTFMagicMap.updateMapData} and {@code TFMagicMapData.checkExistingFeatures}),
 * so magic map icons keep working: kept cells show their original icons, special cells additionally
 * show the subsidiary structure icon, vanished cells show none.</p>
 */
public final class SkylandsBiomeManager extends TFWorldChunkManager {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    /** TF feature grid cell size in chunks (TFFeature.FEATURE_GRID_SIZE = 16). */
    public static final int GRID_CHUNKS = 16;
    private static final int REGION_OFFSET = 8;

    public static final int FEATURE_HYDRA_LAIR = 12;
    public static final int FEATURE_DARK_TOWER = 14;
    public static final int FEATURE_AURORA_PALACE = 7; // TFFeature.iceTower ("Ice Tower" = Snow Queen's Aurora Palace)
    public static final int FEATURE_FINAL_CASTLE = 19;
    public static final int FEATURE_LABYRINTH = 13;
    public static final int FEATURE_KNIGHT_STRONGHOLD = 15; // TFFeature.tfStronghold
    public static final int FEATURE_YETI_CAVES = 17;
    public static final int FEATURE_TROLL_CAVES = 18; // includes cloud castle / cloud cottage components

    private static final long SALT_KEEP = 0x17A5C311L;
    private static final long SALT_SUB = 0x17A5C322L;

    private final World world;
    private final long worldSeed;
    private final int keepChancePercent;
    private final Map<Long, CellInfo> cells = new ConcurrentHashMap<Long, CellInfo>();

    public SkylandsBiomeManager(World world, ModConfig.Settings settings) {
        // G17: must call the World constructor so TFWorldChunkManager builds its original GenLayer
        // biome layers (unzoomedBiomes/zoomedBiomes) from the world seed; the protected no-arg
        // constructor leaves them null and terrain generation would NPE.
        super(world);
        this.world = world;
        this.worldSeed = world.getSeed();
        int chance = settings.skylandsChancePercent;
        if (chance < 0) {
            chance = 0;
        }
        if (chance > 100) {
            chance = 100;
        }
        this.keepChancePercent = chance;
        LOGGER.info("[TwilightWorldVariations] Installed SKYLANDS feature manager for dimension {}: TF 16x16-chunk feature grid preserved (original biomes + original feature centres); cell keep chance={}% (islandChance, special four always kept); special cells carry: Hydra Lair(12)+Labyrinth(13), Dark Tower(14)+Knight Stronghold(15), Aurora Palace/iceTower(7)+Yeti Lairs(17), Final Castle(19)+Troll Caves/Cloud Cottage(18)",
                world.provider.dimensionId, chance);
    }

    public int getKeepChancePercent() {
        return keepChancePercent;
    }

    /** TF region (cell) index along X for a chunk coordinate: matches (chunkX + 8) >> 4. */
    public static int regionX(int chunkX) {
        return Math.floorDiv(chunkX + REGION_OFFSET, GRID_CHUNKS);
    }

    /** TF region (cell) index along Z for a chunk coordinate: matches (chunkZ + 8) >> 4. */
    public static int regionZ(int chunkZ) {
        return Math.floorDiv(chunkZ + REGION_OFFSET, GRID_CHUNKS);
    }

    /** Subsidiary feature id guaranteed in a special cell, or -1 for ordinary cells. */
    public static int subsidiaryFeatureFor(int mainFeatureId) {
        switch (mainFeatureId) {
            case FEATURE_HYDRA_LAIR:
                return FEATURE_LABYRINTH;
            case FEATURE_DARK_TOWER:
                return FEATURE_KNIGHT_STRONGHOLD;
            case FEATURE_AURORA_PALACE:
                return FEATURE_YETI_CAVES;
            case FEATURE_FINAL_CASTLE:
                return FEATURE_TROLL_CAVES;
            default:
                return -1;
        }
    }

    public static boolean isSpecialFeatureId(int featureId) {
        return subsidiaryFeatureFor(featureId) >= 0;
    }

    /** Complete deterministic description of one TF feature cell. */
    public CellInfo cellInfo(int rx, int rz) {
        long key = ((long) rx << 32) ^ ((long) rz & 0xFFFFFFFFL);
        CellInfo info = cells.get(key);
        if (info != null) {
            return info;
        }
        info = computeCell(rx, rz);
        CellInfo previous = cells.putIfAbsent(key, info);
        return previous != null ? previous : info;
    }

    private CellInfo computeCell(int rx, int rz) {
        TFFeature original = null;
        try {
            original = TFFeature.generateFeatureFor1Point7(rx * GRID_CHUNKS, rz * GRID_CHUNKS, world);
        } catch (RuntimeException e) {
            LOGGER.warn("[TwilightWorldVariations] Could not resolve original TF feature for cell ({}, {}): {}",
                    rx, rz, e.toString());
        }
        if (original == null) {
            original = TFFeature.nothing;
        }
        int originalId = original.featureID;
        int subsidiaryId = subsidiaryFeatureFor(originalId);
        boolean special = subsidiaryId >= 0;
        boolean kept = special || keepRoll(rx, rz);

        ChunkCoordinates center = TFFeature.getNearestCenterXYZ(rx * GRID_CHUNKS, rz * GRID_CHUNKS, world);
        int mainChunkX = center.posX >> 4;
        int mainChunkZ = center.posZ >> 4;

        int subsidiaryChunkX = 0;
        int subsidiaryChunkZ = 0;
        if (special) {
            int gridChunkX = rx * GRID_CHUNKS;
            int gridChunkZ = rz * GRID_CHUNKS;
            int offX = mainChunkX - gridChunkX; // TF keeps the centre within +/-3 chunks of 16*rx
            int offZ = mainChunkZ - gridChunkZ;
            long h = hash(worldSeed, rx, rz, SALT_SUB);
            final int step = 6; // relative to the grid centre; the cell spans gridChunk-8 .. gridChunk+7
            subsidiaryChunkX = gridChunkX + (offX > 0 ? -step : (offX < 0 ? step : (((h >>> 17) & 1L) == 0L ? -step : step)));
            subsidiaryChunkZ = gridChunkZ + (offZ > 0 ? -step : (offZ < 0 ? step : (((h >>> 25) & 1L) == 0L ? -step : step)));
        }
        return new CellInfo(rx, rz, original, originalId, special, kept, mainChunkX, mainChunkZ, subsidiaryId,
                subsidiaryChunkX, subsidiaryChunkZ);
    }

    private boolean keepRoll(int rx, int rz) {
        if (keepChancePercent <= 0) {
            return false;
        }
        if (keepChancePercent >= 100) {
            return true;
        }
        return unit(hash(worldSeed, rx, rz, SALT_KEEP)) * 100.0D < keepChancePercent;
    }

    /** True when the TF feature cell (rx, rz) is kept as a floating island. */
    public boolean isCellKept(int rx, int rz) {
        return cellInfo(rx, rz).kept;
    }

    // ------------------------------------------------------------------
    // G18: completely disable TF streams (GenLayerTFStream river biome)
    // ------------------------------------------------------------------
    // Streams in Twilight Forest are TFBiomeStream (a shallow-water biome) produced by the river
    // layer. In SKYLANDS island water is drained (and dry riverbed channels would remain), so the
    // stream biome is replaced by the ordinary twilight forest biome everywhere a biome is
    // generated or queried: no stream channels, no depressed riverbed, no water ribbons.

    private static boolean isDisabledBiome(BiomeGenBase biome) {
        // G18: stream; G19: lake biome (Twilight Lake / tfLake) must not generate on SKYLANDS either.
        return biome == TFBiomeBase.stream || biome == TFBiomeBase.tfLake;
    }

    private static BiomeGenBase sanitizeBiome(BiomeGenBase biome) {
        return isDisabledBiome(biome) ? TFBiomeBase.twilightForest : biome;
    }

    private static BiomeGenBase[] sanitizeBiomes(BiomeGenBase[] biomes) {
        if (biomes != null) {
            for (int i = 0; i < biomes.length; i++) {
                if (isDisabledBiome(biomes[i])) {
                    biomes[i] = TFBiomeBase.twilightForest;
                }
            }
        }
        return biomes;
    }

    @Override
    public BiomeGenBase getBiomeGenAt(int x, int z) {
        return sanitizeBiome(super.getBiomeGenAt(x, z));
    }

    @Override
    public BiomeGenBase[] getBiomesForGeneration(BiomeGenBase[] biomes, int x, int z, int length, int width) {
        return sanitizeBiomes(super.getBiomesForGeneration(biomes, x, z, length, width));
    }

    @Override
    public BiomeGenBase[] loadBlockGeneratorData(BiomeGenBase[] biomes, int x, int z, int width, int depth) {
        return sanitizeBiomes(super.loadBlockGeneratorData(biomes, x, z, width, depth));
    }

    @Override
    public BiomeGenBase[] getBiomeGenAt(BiomeGenBase[] biomes, int x, int z, int width, int length, boolean cacheFlag) {
        return sanitizeBiomes(super.getBiomeGenAt(biomes, x, z, width, length, cacheFlag));
    }

    // ------------------------------------------------------------------
    // TFWorldChunkManager feature-query overrides
    // ------------------------------------------------------------------

    @Override
    public boolean isInFeatureChunk(World worldIn, int mapX, int mapZ) {
        int cx = mapX >> 4;
        int cz = mapZ >> 4;
        // Performance fast path (magic map calls this for every sampled block, tens of thousands
        // of times per tick): a feature spot can only be an original TF centre chunk (offset
        // -3..3 chunks from a multiple of 16, i.e. 0..3 or 13..15 modulo 16) or a subsidiary spot
        // (+/-6 chunks from the grid centre, i.e. 6 or 10 modulo 16). Everything else is rejected
        // with a couple of bit operations before touching the cell map.
        int offX = cx & 15;
        int offZ = cz & 15;
        boolean mainCandidate = (offX <= 3 || offX >= 13) && (offZ <= 3 || offZ >= 13);
        boolean subCandidate = (offX == 6 || offX == 10) && (offZ == 6 || offZ == 10);
        if (!mainCandidate && !subCandidate) {
            return false;
        }
        CellInfo info = cellInfo(regionX(cx), regionZ(cz));
        if (!info.kept) {
            return false; // vanished cell: no feature and no structure here
        }
        if (subCandidate && info.special && cx == info.subsidiaryChunkX && cz == info.subsidiaryChunkZ) {
            return true; // guaranteed subsidiary structure spot
        }
        if (mainCandidate) {
            return super.isInFeatureChunk(worldIn, mapX, mapZ);
        }
        return false;
    }

    @Override
    public TFFeature getFeatureAt(int mapX, int mapZ, World worldIn) {
        int cx = mapX >> 4;
        int cz = mapZ >> 4;
        CellInfo info = cellInfo(regionX(cx), regionZ(cz));
        if (!info.kept) {
            return TFFeature.nothing;
        }
        if (info.special && cx == info.subsidiaryChunkX && cz == info.subsidiaryChunkZ) {
            TFFeature subsidiary = TFFeature.featureList[info.subsidiaryFeatureId];
            return subsidiary != null ? subsidiary : TFFeature.nothing;
        }
        return super.getFeatureAt(mapX, mapZ, worldIn);
    }

    @Override
    public int getFeatureID(int mapX, int mapZ, World worldIn) {
        return getFeatureAt(mapX, mapZ, worldIn).featureID;
    }

    // ------------------------------------------------------------------
    // deterministic hashing (same mixer as SkylandsTransformer)
    // ------------------------------------------------------------------

    public static long hash(long seed, int cellX, int cellZ, long salt) {
        long h = mix(seed ^ salt);
        h = mix(h + cellX * 0x9E3779B97F4A7C15L);
        h = mix(h + cellZ * 0xC2B2AE3D27D4EB4FL);
        return mix(h + salt);
    }

    public static long mix(long z) {
        z = (z ^ (z >>> 33)) * 0xff51afd7ed558ccdL;
        z = (z ^ (z >>> 33)) * 0xc4ceb9fe1a85ec53L;
        return z ^ (z >>> 33);
    }

    public static double unit(long hash) {
        return (hash >>> 11) * 0x1.0p-53;
    }

    /** Immutable description of one TF feature grid cell. */
    public static final class CellInfo {
        public final int regionX;
        public final int regionZ;
        /** Original TF feature of this cell (TFFeature.featureList[id]). */
        public final TFFeature originalFeature;
        public final int originalFeatureId;
        /** One of the four protected boss cells (never vanishes, carries a subsidiary). */
        public final boolean special;
        /** False = the whole cell vanished into the void. */
        public final boolean kept;
        public final int mainChunkX;
        public final int mainChunkZ;
        /** Subsidiary feature id for special cells, -1 otherwise. */
        public final int subsidiaryFeatureId;
        /** Chunk where the subsidiary structure is generated (special cells only). */
        public final int subsidiaryChunkX;
        public final int subsidiaryChunkZ;

        CellInfo(int regionX, int regionZ, TFFeature originalFeature, int originalFeatureId, boolean special,
                boolean kept, int mainChunkX, int mainChunkZ, int subsidiaryFeatureId, int subsidiaryChunkX,
                int subsidiaryChunkZ) {
            this.regionX = regionX;
            this.regionZ = regionZ;
            this.originalFeature = originalFeature;
            this.originalFeatureId = originalFeatureId;
            this.special = special;
            this.kept = kept;
            this.mainChunkX = mainChunkX;
            this.mainChunkZ = mainChunkZ;
            this.subsidiaryFeatureId = subsidiaryFeatureId;
            this.subsidiaryChunkX = subsidiaryChunkX;
            this.subsidiaryChunkZ = subsidiaryChunkZ;
        }
    }
}
