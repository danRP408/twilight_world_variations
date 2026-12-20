package danrp408.twilight_world_variations.world;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import net.minecraft.world.gen.structure.StructureStart;
import twilightforest.world.ChunkProviderTwilightForest;

/**
 * G17/G18 SKYLANDS: a true floating-island world on the original Twilight Forest grid.
 *
 * <p>G17: original TF biome layers and the original 16x16-chunk feature grid stay untouched;
 * every TF feature cell is kept or vanished ({@code skylands.islandChance}); a kept cell becomes
 * one floating island around its original feature centre; structures get large rounded islands;
 * columns outside every island are void; islands are trimmed below the surface and sealed.</p>
 *
 * <p>G18 fixes:</p>
 * <ul>
 *   <li>Chunk-border aligned cut faces: structure islands used to be built from TF's
 *       {@code getFullSBBNear}, which returns only one box and misses big/two-structure layouts
 *       per chunk. Now <b>all</b> structure boxes around the chunk are enumerated after
 *       pre-registering starts for feature centres up to +/-24 chunks; every structure box gets
 *       the same large rounded island with radius {@code (halfDiagonal+14)/0.80} (its outline
 *       never falls below {@code halfDiagonal+14}, so the whole structure box is always inside
 *       the island and no rectangular "protected column" plateau is needed). Island membership is
 *       decided purely by these smooth blob outlines (structure islands apply even when the
 *       structure pokes into a vanished neighbour cell). Only the kept depth differs: columns
 *       inside a structure box are cut below {@code box.minY-3} so underground structure parts
 *       stay on solid ground.</li>
 * </ul>
 */
public final class SkylandsTransformer {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    private static final long SALT_GEOMETRY = 0x17A5C333L;
    /** Margin (blocks) kept between a structure box and its island rim. */
    private static final double STRUCTURE_ISLAND_MARGIN = 14.0D;
    /** Lower bound of the irregular outline factor used for structure islands. */
    private static final double STRUCTURE_MIN_OUTLINE = 0.80D;
    /**
     * Per-world, per-chunk record of the island underside heights (bottom parameter for every
     * 16x16 column) computed during the INITIAL (pre-populate) trim. The post-populate re-trim
     * must use these original terrain heights: after populate the chunk may contain surface
     * decorations/ruins/stalagmites (opaque stone blocks) above the real ground, and recomputing
     * the "ground" from the decorated chunk would cut the terrain away underneath those blocks,
     * leaving them floating as detached stone pieces below the island.
     */
    private static final Map<World, Map<Long, byte[]>> INITIAL_BOTTOMS = new java.util.WeakHashMap<World, Map<Long, byte[]>>();

    private static long skylandsChunkKey(int chunkX, int chunkZ) {
        return ((long) chunkX << 32) ^ ((long) chunkZ & 0xFFFFFFFFL);
    }

    private static Map<Long, byte[]> bottomMap(World world, boolean create) {
        synchronized (INITIAL_BOTTOMS) {
            Map<Long, byte[]> map = INITIAL_BOTTOMS.get(world);
            if (map == null && create) {
                map = new java.util.HashMap<Long, byte[]>();
                INITIAL_BOTTOMS.put(world, map);
            }
            return map;
        }
    }

    private static void storeInitialBottoms(World world, int chunkX, int chunkZ, byte[] bottoms) {
        Map<Long, byte[]> map = bottomMap(world, true);
        synchronized (map) {
            map.put(Long.valueOf(skylandsChunkKey(chunkX, chunkZ)), bottoms);
        }
    }

    private static byte[] getInitialBottoms(World world, int chunkX, int chunkZ) {
        Map<Long, byte[]> map = bottomMap(world, false);
        if (map == null) {
            return null;
        }
        synchronized (map) {
            return map.get(Long.valueOf(skylandsChunkKey(chunkX, chunkZ)));
        }
    }

    private SkylandsTransformer() {
    }

    /**
     * Reshapes one already TF-generated chunk into part of the floating-island world.
     *
     * @return true when the chunk kept any land column (island or protected structure ground);
     *         false when the chunk is completely void (its populating must be skipped).
     */
    public static boolean transform(World world, ChunkProviderTwilightForest tf, SkylandsBiomeManager manager, Chunk chunk,
            int chunkX, int chunkZ, ModConfig.Settings settings) {
        return doTransform(world, tf, manager, chunk, chunkX, chunkZ, settings, false);
    }

    /**
     * G19: runs after a chunk has been populated by TF. TF decorations, hollow/giant trees and
     * structures write blocks during populate, i.e. after the initial trim. This re-applies the
     * island trimming to the populated chunk and its 8 loaded neighbours:
     * - blocks written below the island bottom (giant tree roots/trunks reaching under the island)
     *   are removed again and the stone seal is restored;
     * - in a kept cell's columns outside every island outline only natural decoration blocks
     *   (wood/leaves/plants/vine/cactus/gourd) are kept, so tree canopies overhanging the island
     *   rim stay complete without leaving terrain in the void;
     * - in vanished cells every column is still cleared completely (true void);
     * - water/lava/ice above the ground on ordinary island columns is drained again.
     */
    public static void reapplyAround(World world, ChunkProviderTwilightForest tf, SkylandsBiomeManager manager,
            int centerChunkX, int centerChunkZ, ModConfig.Settings settings) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        ChunkProviderServer cps = ((WorldServer) world).theChunkProviderServer;
        if (cps == null) {
            return;
        }
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                int cx = centerChunkX + dx;
                int cz = centerChunkZ + dz;
                if (!cps.chunkExists(cx, cz)) {
                    continue;
                }
                Object value = cps.loadedChunkHashMap
                        .getValueByKey(net.minecraft.world.ChunkCoordIntPair.chunkXZ2Int(cx, cz));
                if (!(value instanceof Chunk)) {
                    continue;
                }
                try {
                    doTransform(world, tf, manager, (Chunk) value, cx, cz, settings, true);
                } catch (RuntimeException e) {
                    LOGGER.error("[TwilightWorldVariations] SKYLANDS post-populate trim failed for chunk ({}, {})",
                            cx, cz, e);
                }
            }
        }
    }

    private static boolean doTransform(World world, ChunkProviderTwilightForest tf, SkylandsBiomeManager manager,
            Chunk chunk, int chunkX, int chunkZ, ModConfig.Settings settings, boolean postPopulate) {
        long startNanos = System.nanoTime();
        int blockX = chunkX << 4;
        int blockZ = chunkZ << 4;
        long seed = world.getSeed();
        int cellX = SkylandsBiomeManager.regionX(chunkX);
        int cellZ = SkylandsBiomeManager.regionZ(chunkZ);
        boolean cellKept = manager.isCellKept(cellX, cellZ);
        // Only chunks trimmed in this session have a recorded original underside. For an already
        // populated chunk loaded back from disk the post-populate pass must not touch it again
        // (its decorations must not be mistaken for terrain).
        byte[] storedBottoms = postPopulate ? getInitialBottoms(world, chunkX, chunkZ) : null;
        if (postPopulate && storedBottoms == null) {
            return true;
        }
        byte[] recordBottoms = postPopulate ? null : new byte[256];

        // G18: make sure TF has computed the bounding boxes of every structure that can reach this
        // chunk (TF itself only registers starts within +/-8 chunks), then take ALL boxes.
        if (!postPopulate) {
            SkylandsStructureSupport.ensureStarts(world, tf, chunkX, chunkZ);
        }
        List<StructureBoundingBox> allBoxes = SkylandsStructureSupport.allStructureBoxes(tf);

        int radiusMin = Math.max(1, settings.skylandsRadiusMin);
        int radiusMax = Math.max(radiusMin, settings.skylandsRadiusMax);
        int radiusRange = radiusMax - radiusMin + 1;
        int maxReach = (int) Math.ceil(radiusMax * 1.18) + 2;

        int minRx = SkylandsBiomeManager.regionX((blockX - maxReach) >> 4);
        int maxRx = SkylandsBiomeManager.regionX((blockX + 15 + maxReach) >> 4);
        int minRz = SkylandsBiomeManager.regionZ((blockZ - maxReach) >> 4);
        int maxRz = SkylandsBiomeManager.regionZ((blockZ + 15 + maxReach) >> 4);

        // Cell islands: one per kept TF feature cell, centred on the cell's original TF feature centre.
        List<Island> islands = new ArrayList<Island>();
        for (int rx = minRx; rx <= maxRx; rx++) {
            for (int rz = minRz; rz <= maxRz; rz++) {
                SkylandsBiomeManager.CellInfo cell = manager.cellInfo(rx, rz);
                if (!cell.kept) {
                    continue;
                }
                long geom = SkylandsBiomeManager.hash(seed, rx, rz, SALT_GEOMETRY);
                int radius = radiusMin + (int) ((geom >>> 48) % (long) radiusRange);
                double phaseA = ((geom >>> 8) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                double phaseB = ((geom >>> 20) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                islands.add(new Island((cell.mainChunkX << 4) + 8, (cell.mainChunkZ << 4) + 8, radius, phaseA, phaseB));
                if (cell.special) {
                    long subGeom = SkylandsBiomeManager.hash(seed, rx + 101, rz - 57, SALT_GEOMETRY);
                    double subPhaseA = ((subGeom >>> 8) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                    double subPhaseB = ((subGeom >>> 20) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                    islands.add(new Island((cell.subsidiaryChunkX << 4) + 8, (cell.subsidiaryChunkZ << 4) + 8,
                            radiusMax, subPhaseA, subPhaseB));
                }
            }
        }

        // G18 structure islands: EVERY structure box whose island could reach this chunk gets the
        // same large smooth island, independent of which cells are kept and of TF's single-box lookup.
        List<StructureBoundingBox> nearBoxes = new ArrayList<StructureBoundingBox>();
        int blockMaxX = blockX + 15;
        int blockMaxZ = blockZ + 15;
        for (int i = 0; i < allBoxes.size(); i++) {
            StructureBoundingBox box = allBoxes.get(i);
            int centerX = (box.minX + box.maxX) / 2;
            int centerZ = (box.minZ + box.maxZ) / 2;
            double halfDiagonal = 0.5 * Math.sqrt(
                    (double) (box.maxX - box.minX) * (box.maxX - box.minX)
                            + (double) (box.maxZ - box.minZ) * (box.maxZ - box.minZ));
            int structureRadius = (int) Math.ceil((halfDiagonal + STRUCTURE_ISLAND_MARGIN) / STRUCTURE_MIN_OUTLINE);
            int reach = (int) Math.ceil(structureRadius * 1.18D) + 1;
            // chunk rectangle expanded by reach vs the box centre point
            if (centerX + reach < blockX || centerX - reach > blockMaxX || centerZ + reach < blockZ
                    || centerZ - reach > blockMaxZ) {
                continue;
            }
            islands.add(new Island(centerX, centerZ, structureRadius, 0.37D, 1.91D));
            nearBoxes.add(box);
            if (settings.debugLogging && !postPopulate) {
                LOGGER.info("[TwilightWorldVariations][skylands] chunk ({}, {}) uses TF structure SBB x[{}..{}] y[{}..{}] z[{}..{}] islandRadius={}",
                        chunkX, chunkZ, box.minX, box.maxX, box.minY, box.maxY, box.minZ, box.maxZ, structureRadius);
            }
        }

        // G19: giant hollow trees are positioned during raw terrain generation (before the trim) and
        // placed during populate. Drop any such tree whose bounding box footprint is not entirely on
        // island land, so no giant tree ends up rooted in the void or cut apart at an island rim.
        if (!postPopulate) {
            filterHollowTrees(tf, blockX, blockZ, islands, settings.debugLogging);
        }

        int clearedColumns = 0;
        int landColumns = 0;
        int emptyColumns = 0;
        int protectedColumns = 0;
        int voidCellColumns = 0;
        int outsideIslandColumns = 0;

        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int worldX = blockX + lx;
                int worldZ = blockZ + lz;
                int columnCellX = SkylandsBiomeManager.regionX(worldX >> 4);
                int columnCellZ = SkylandsBiomeManager.regionZ(worldZ >> 4);
                boolean keptCell = manager.isCellKept(columnCellX, columnCellZ);

                // G18: land membership is decided ONLY by the smooth island outlines (cell islands of
                // kept cells + all structure islands); no axis-aligned structure rectangle plateau.
                int bestIsland = -1;
                double bestT = Double.MAX_VALUE;
                for (int i = 0; i < islands.size(); i++) {
                    Island island = islands.get(i);
                    double dx = worldX - island.centerX;
                    double dz = worldZ - island.centerZ;
                    double distSq = dx * dx + dz * dz;
                    if (distSq > island.maxRadiusSq) {
                        continue;
                    }
                    double dist = Math.sqrt(distSq);
                    double effective = island.effectiveRadius(Math.atan2(dz, dx));
                    if (dist <= effective) {
                        double t = dist / effective;
                        if (t < bestT) {
                            bestT = t;
                            bestIsland = i;
                        }
                    }
                }

                if (bestIsland < 0) {
                    if (postPopulate && keptCell) {
                        // G19: keep natural overhanging tree canopy/blocks on a kept island's rim
                        // columns; everything else in these void columns is removed.
                        clearExteriorKeepingDecorations(world, chunk, lx, lz);
                    } else {
                        clearAll(world, chunk, lx, lz);
                    }
                    clearedColumns++;
                    if (!keptCell) {
                        voidCellColumns++;
                    } else {
                        outsideIslandColumns++;
                    }
                    continue;
                }

                if (postPopulate) {
                    int storedBottom = storedBottoms[(lx << 4) | lz] & 0xFF;
                    if (storedBottom <= 0) {
                        clearAll(world, chunk, lx, lz);
                        emptyColumns++;
                        continue;
                    }
                    for (int y = 0; y < storedBottom; y++) {
                        setAir(world, chunk, lx, y, lz);
                    }
                    sealUnderside(world, chunk, lx, storedBottom, lz);
                    landColumns++;
                    continue;
                }
                int groundY = findGroundY(chunk, lx, lz);
                if (groundY < 1) {
                    clearAll(world, chunk, lx, lz);
                    emptyColumns++;
                    continue;
                }

                // G18: columns inside any structure box (all boxes, not only one) keep enough ground
                // beneath the structure (cut below box.minY-3); every such column lies inside that
                // box's smooth structure island, so the silhouette stays rounded.
                int structureBottom = Integer.MAX_VALUE;
                for (int i = 0; i < nearBoxes.size(); i++) {
                    StructureBoundingBox box = nearBoxes.get(i);
                    if (worldX >= box.minX - 1 && worldX <= box.maxX + 1 && worldZ >= box.minZ - 1
                            && worldZ <= box.maxZ + 1) {
                        int bottom = Math.min(Math.max(1, groundY - 3), Math.max(1, box.minY - 3));
                        if (bottom < structureBottom) {
                            structureBottom = bottom;
                        }
                    }
                }
                boolean protectedColumn = structureBottom != Integer.MAX_VALUE;
                if (protectedColumn) {
                    for (int y = 0; y < structureBottom; y++) {
                        setAir(world, chunk, lx, y, lz);
                    }
                    sealUnderside(world, chunk, lx, structureBottom, lz);
                    recordBottoms[(lx << 4) | lz] = (byte) (structureBottom & 0xFF);
                    protectedColumns++;
                    landColumns++;
                    continue;
                }

                // Dry out any lake/ocean water column that belongs to an island. This only runs in
                // the initial trim (before populate), when the water is part of the raw TF terrain.
                // In the post-populate pass (G19 revision) water/lava/ice written during populate
                // (WorldGenLakes ponds, frozen pond surfaces, natural ice) is kept intact: small
                // puddles must keep their water.
                if (!postPopulate) {
                    for (int y = groundY + 1; y <= 255; y++) {
                        Block above = chunk.getBlock(lx, y, lz);
                        if (above == Blocks.air) {
                            continue;
                        }
                        Material material = above.getMaterial();
                        if (material == Material.water || material == Material.lava || material == Material.ice) {
                            setAir(world, chunk, lx, y, lz);
                        }
                    }
                }

                // Thicker in the middle of an island, thinner toward its rim.
                double profile = Math.pow(Math.max(0.0, 1.0 - bestT * bestT), 0.6);
                int cut = 2 + (int) Math.round(settings.skylandsIslandDepth * profile);
                int bottom = Math.max(1, groundY - cut);
                for (int y = 0; y < bottom; y++) {
                    setAir(world, chunk, lx, y, lz);
                }
                sealUnderside(world, chunk, lx, bottom, lz);
                recordBottoms[(lx << 4) | lz] = (byte) (bottom & 0xFF);
                landColumns++;
            }
        }
        if (!postPopulate) {
            storeInitialBottoms(world, chunkX, chunkZ, recordBottoms);
        }

        chunk.generateSkylightMap();
        boolean hasLand = landColumns > 0;

        if (settings.debugLogging && !postPopulate) {
            double millis = (System.nanoTime() - startNanos) / 1_000_000.0;
            LOGGER.info("[TwilightWorldVariations][skylands] chunk ({}, {}) dim={} cell=({},{}) cellKept={} hasLand={} candidates={} structIslands={} islandColumns={} protectedColumns={} clearedColumns={} voidCellColumns={} outsideIslandColumns={} emptyColumns={} time={} ms",
                    chunkX, chunkZ, world.provider.dimensionId, cellX, cellZ, cellKept, hasLand, islands.size(),
                    nearBoxes.size(), landColumns, protectedColumns, clearedColumns, voidCellColumns, outsideIslandColumns,
                    emptyColumns, String.format("%.1f", millis));
        }
        return hasLand;
    }

    /**
     * In a kept cell's column outside every island outline, after populate everything is removed
     * again except the natural blocks of small ponds (water/lava/ice and their soft rim blocks).
     * No tree decoration (wood or leaves) is ever kept outside an island outline, so no canopy or
     * branch can be left floating without its trunk/ground.
     */
    private static void clearExteriorKeepingDecorations(World world, Chunk chunk, int lx, int lz) {
        for (int y = 0; y <= 255; y++) {
            Block current = chunk.getBlock(lx, y, lz);
            if (current == Blocks.air) {
                continue;
            }
            // Outside every island outline after populate only the natural blocks of small ponds
            // (WorldGenLakes water/lava/ice and their sand/gravel/clay/dirt/grass/mycelium rim)
            // that may spill slightly past the rim are kept. ALL tree/plant decoration blocks
            // (logs, leaves, branches, roots, mushrooms, vines, tall plants...) are removed in
            // exterior columns: an overhanging canopy without its trunk/ground is a trunkless
            // floating tree, and cutting the tree cleanly at the island outline is preferable.
            if (isPondBlock(current)) {
                continue;
            }
            ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.air, 0);
        }
    }

    private static boolean isPondBlock(Block block) {
        return block == Blocks.water || block == Blocks.flowing_water || block == Blocks.lava
                || block == Blocks.flowing_lava || block == Blocks.ice || block == Blocks.sand
                || block == Blocks.gravel || block == Blocks.clay || block == Blocks.dirt
                || block == Blocks.grass || block == Blocks.mycelium;
    }

    /** Half-size (blocks) of the column footprint required around a canopy-tree trunk: branches/leaves reach 8 blocks, roots ~5; 9 gives margin. */
    public static final int CANOPY_TREE_FOOTPRINT_RADIUS = 9;

    /**
     * True when every column of the square footprint [centerX-radius .. centerX+radius] x
     * [centerZ-radius .. centerZ+radius] lies on one of the SKYLANDS islands (cell islands of
     * kept cells plus all TF structure islands), using exactly the same deterministic island
     * outlines as {@link #doTransform}. Used to refuse canopy trees at the island rim so they
     * are never cut apart by the island trimming.
     */
    public static boolean isFootprintOnIsland(World world, SkylandsBiomeManager manager, int centerX, int centerZ, int radius) {
        if (!(world instanceof WorldServer) || manager == null
                || !(world.provider instanceof twilightforest.world.WorldProviderTwilightForest)) {
            return true;
        }
        ChunkProviderTwilightForest tf = ((twilightforest.world.WorldProviderTwilightForest) world.provider).getChunkProvider();
        if (tf == null) {
            return true;
        }
        ModConfig.Settings settings = ModConfig.snapshot();
        List<Island> islands = collectIslandsForArea(world, tf, manager, centerX - radius, centerX + radius,
                centerZ - radius, centerZ + radius, settings);
        for (int x = centerX - radius; x <= centerX + radius; x++) {
            for (int z = centerZ - radius; z <= centerZ + radius; z++) {
                if (!isCoveredByIsland(x, z, islands)) {
                    return false;
                }
            }
        }
        return true;
    }

    /** True when the single column (worldX, worldZ) lies on one of the SKYLANDS island outlines. */
    public static boolean isColumnOnIsland(World world, SkylandsBiomeManager manager, int worldX, int worldZ) {
        return isFootprintOnIsland(world, manager, worldX, worldZ, 0);
    }

    /** Builds all cell/structure island outlines whose land can reach [areaMinX..areaMaxX] x [areaMinZ..areaMaxZ]. */
    private static List<Island> collectIslandsForArea(World world, ChunkProviderTwilightForest tf,
            SkylandsBiomeManager manager, int areaMinX, int areaMaxX, int areaMinZ, int areaMaxZ,
            ModConfig.Settings settings) {
        long seed = world.getSeed();
        int radiusMin = Math.max(1, settings.skylandsRadiusMin);
        int radiusMax = Math.max(radiusMin, settings.skylandsRadiusMax);
        int radiusRange = radiusMax - radiusMin + 1;
        int maxReach = (int) Math.ceil(radiusMax * 1.18) + 2;
        int minRx = SkylandsBiomeManager.regionX((areaMinX - maxReach) >> 4);
        int maxRx = SkylandsBiomeManager.regionX((areaMaxX + maxReach) >> 4);
        int minRz = SkylandsBiomeManager.regionZ((areaMinZ - maxReach) >> 4);
        int maxRz = SkylandsBiomeManager.regionZ((areaMaxZ + maxReach) >> 4);
        List<Island> islands = new ArrayList<Island>();
        for (int rx = minRx; rx <= maxRx; rx++) {
            for (int rz = minRz; rz <= maxRz; rz++) {
                SkylandsBiomeManager.CellInfo cell = manager.cellInfo(rx, rz);
                if (!cell.kept) {
                    continue;
                }
                long geom = SkylandsBiomeManager.hash(seed, rx, rz, SALT_GEOMETRY);
                int radius = radiusMin + (int) ((geom >>> 48) % (long) radiusRange);
                double phaseA = ((geom >>> 8) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                double phaseB = ((geom >>> 20) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                islands.add(new Island((cell.mainChunkX << 4) + 8, (cell.mainChunkZ << 4) + 8, radius, phaseA, phaseB));
                if (cell.special) {
                    long subGeom = SkylandsBiomeManager.hash(seed, rx + 101, rz - 57, SALT_GEOMETRY);
                    double subPhaseA = ((subGeom >>> 8) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                    double subPhaseB = ((subGeom >>> 20) & 0x3FFL) * (Math.PI * 2.0 / 1024.0);
                    islands.add(new Island((cell.subsidiaryChunkX << 4) + 8, (cell.subsidiaryChunkZ << 4) + 8,
                            radiusMax, subPhaseA, subPhaseB));
                }
            }
        }
        List<StructureBoundingBox> boxes = SkylandsStructureSupport.allStructureBoxes(tf);
        for (int i = 0; i < boxes.size(); i++) {
            StructureBoundingBox box = boxes.get(i);
            int centerX = (box.minX + box.maxX) / 2;
            int centerZ = (box.minZ + box.maxZ) / 2;
            double halfDiagonal = 0.5 * Math.sqrt(
                    (double) (box.maxX - box.minX) * (box.maxX - box.minX)
                            + (double) (box.maxZ - box.minZ) * (box.maxZ - box.minZ));
            int structureRadius = (int) Math.ceil((halfDiagonal + STRUCTURE_ISLAND_MARGIN) / STRUCTURE_MIN_OUTLINE);
            int reach = (int) Math.ceil(structureRadius * 1.18D) + 1;
            if (centerX + reach < areaMinX || centerX - reach > areaMaxX || centerZ + reach < areaMinZ
                    || centerZ - reach > areaMaxZ) {
                continue;
            }
            islands.add(new Island(centerX, centerZ, structureRadius, 0.37D, 1.91D));
        }
        return islands;
    }

    private static boolean isCoveredByIsland(int worldX, int worldZ, List<Island> islands) {
        for (int i = 0; i < islands.size(); i++) {
            Island island = islands.get(i);
            double dx = worldX - island.centerX;
            double dz = worldZ - island.centerZ;
            double distSq = dx * dx + dz * dz;
            if (distSq > island.maxRadiusSq) {
                continue;
            }
            double dist = Math.sqrt(distSq);
            double effective = island.effectiveRadius(Math.atan2(dz, dx));
            if (dist <= effective) {
                return true;
            }
        }
        return false;
    }

    /**
     * Post-populate cleanup for SKYLANDS: removes floating wood/leaves components in the freshly
     * populated chunk and its 8 neighbours. A component is kept only when it contains a wood block
     * that touches an opaque non-wood/non-leaves solid block (i.e. it is rooted on island ground,
     * embedded in stone or attached to a non-wood structure). Detached canopy/branch/trunk pieces
     * and stray vanilla-tree parts (e.g. trees whose ground block was replaced by a pond or cut by
     * the island trimming) are removed completely. Components touching the scan boundary are left
     * untouched because they may continue into chunks outside the scanned 3x3 region.
     */
    public static void removeFloatingTreeParts(World world, int centerChunkX, int centerChunkZ) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        ChunkProviderServer cps = ((WorldServer) world).theChunkProviderServer;
        if (cps == null) {
            return;
        }
        int minCX = centerChunkX - 1;
        int maxCX = centerChunkX + 1;
        int minCZ = centerChunkZ - 1;
        int maxCZ = centerChunkZ + 1;
        int minX = minCX << 4;
        int maxX = (maxCX << 4) + 15;
        int minZ = minCZ << 4;
        int maxZ = (maxCZ << 4) + 15;
        java.util.HashSet<Long> parts = new java.util.HashSet<Long>();
        for (int cx = minCX; cx <= maxCX; cx++) {
            for (int cz = minCZ; cz <= maxCZ; cz++) {
                Object value = cps.loadedChunkHashMap.getValueByKey(net.minecraft.world.ChunkCoordIntPair.chunkXZ2Int(cx, cz));
                if (!(value instanceof Chunk)) {
                    continue;
                }
                Chunk ch = (Chunk) value;
                for (int lx = 0; lx < 16; lx++) {
                    for (int lz = 0; lz < 16; lz++) {
                        for (int y = 1; y <= 255; y++) {
                            Block b = ch.getBlock(lx, y, lz);
                            if (isTreePartBlock(b)) {
                                parts.add(treeKey((cx << 4) + lx, y, (cz << 4) + lz));
                            }
                        }
                    }
                }
            }
        }
        if (parts.isEmpty()) {
            return;
        }
        int[][] dirs = new int[26][3];
        int dirCount = 0;
        for (int ox = -1; ox <= 1; ox++) {
            for (int oy = -1; oy <= 1; oy++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (ox != 0 || oy != 0 || oz != 0) {
                        dirs[dirCount][0] = ox;
                        dirs[dirCount][1] = oy;
                        dirs[dirCount][2] = oz;
                        dirCount++;
                    }
                }
            }
        }
        int[][] groundDirs = new int[][] { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 }, { 0, 0, -1 } };
        java.util.HashSet<Long> visited = new java.util.HashSet<Long>();
        java.util.HashSet<Long> changedChunks = new java.util.HashSet<Long>();
        for (Long start : parts) {
            if (visited.contains(start)) {
                continue;
            }
            java.util.ArrayDeque<Long> queue = new java.util.ArrayDeque<Long>();
            java.util.ArrayList<Long> comp = new java.util.ArrayList<Long>();
            queue.add(start);
            visited.add(start);
            boolean grounded = false;
            boolean touchesBoundary = false;
            while (!queue.isEmpty()) {
                long key = queue.poll().longValue();
                comp.add(key);
                int x = treeX(key);
                int y = treeY(key);
                int z = treeZ(key);
                Block self = world.getBlock(x, y, z);
                if (self != null && self.getMaterial() == Material.wood) {
                    for (int d = 0; d < 6; d++) {
                        int nx = x + groundDirs[d][0];
                        int ny = y + groundDirs[d][1];
                        int nz = z + groundDirs[d][2];
                        if (ny < 1 || ny > 255) {
                            continue;
                        }
                        Block nb = world.getBlock(nx, ny, nz);
                        if (nb != null && nb != Blocks.air && isSolidTreeSupport(nb)) {
                            grounded = true;
                            break;
                        }
                    }
                }
                if (x <= minX || x >= maxX || z <= minZ || z >= maxZ || y <= 1 || y >= 255) {
                    touchesBoundary = true;
                }
                for (int d = 0; d < dirCount; d++) {
                    int nx = x + dirs[d][0];
                    int ny = y + dirs[d][1];
                    int nz = z + dirs[d][2];
                    if (ny < 1 || ny > 255 || nx < minX || nx > maxX || nz < minZ || nz > maxZ) {
                        continue;
                    }
                    long nk = treeKey(nx, ny, nz);
                    if (parts.contains(nk) && visited.add(nk)) {
                        queue.add(nk);
                    }
                }
            }
            if (!grounded && !touchesBoundary) {
                for (Long key : comp) {
                    int x = treeX(key);
                    int y = treeY(key);
                    int z = treeZ(key);
                    int cx = x >> 4;
                    int cz = z >> 4;
                    Object value = cps.loadedChunkHashMap.getValueByKey(net.minecraft.world.ChunkCoordIntPair.chunkXZ2Int(cx, cz));
                    if (value instanceof Chunk) {
                        ChunkBlockStorage.setBlockRaw(world, (Chunk) value, x & 15, y, z & 15, Blocks.air, 0);
                        changedChunks.add(Long.valueOf(((long) cx << 32) ^ ((long) cz & 0xFFFFFFFFL)));
                    }
                }
            }
        }
        for (Long ck : changedChunks) {
            int cx = (int) (ck.longValue() >> 32);
            int cz = (int) ck.longValue();
            Object value = cps.loadedChunkHashMap.getValueByKey(net.minecraft.world.ChunkCoordIntPair.chunkXZ2Int(cx, cz));
            if (value instanceof Chunk) {
                ((Chunk) value).generateSkylightMap();
            }
        }
    }

    private static boolean isTreePartBlock(Block b) {
        if (b == null) {
            return false;
        }
        Material m = b.getMaterial();
        return m == Material.wood || m == Material.leaves;
    }

    private static boolean isSolidTreeSupport(Block b) {
        Material m = b.getMaterial();
        return m != Material.wood && m != Material.leaves && m != Material.water && m != Material.lava
                && b.isOpaqueCube();
    }

    private static long treeKey(int x, int y, int z) {
        return ((long) (x + 30000000) << 34) | ((long) (z + 30000000) << 8) | (long) y;
    }

    private static int treeX(long k) {
        return (int) (k >> 34) - 30000000;
    }

    private static int treeZ(long k) {
        return (int) ((k >> 8) & 0x3FFFFFFL) - 30000000;
    }

    private static int treeY(long k) {
        return (int) (k & 0xFFL);
    }

    /**
     * G19: removes TF giant hollow-tree starts intersecting this chunk whose bounding-box footprint
     * is not completely covered by island land.
     */
    private static void filterHollowTrees(ChunkProviderTwilightForest tf, int blockX, int blockZ,
            List<Island> islands, boolean debugLogging) {
        Map<?, ?> map;
        try {
            map = SkylandsStructureSupport.hollowTreeMap(tf);
        } catch (RuntimeException e) {
            map = null;
        }
        if (map == null) {
            return;
        }
        try {
            Iterator<?> it = map.values().iterator();
            while (it.hasNext()) {
                Object value = it.next();
                if (!(value instanceof StructureStart)) {
                    continue;
                }
                StructureBoundingBox box = ((StructureStart) value).getBoundingBox();
                if (box == null || !box.intersectsWith(blockX, blockZ, blockX + 15, blockZ + 15)) {
                    continue;
                }
                if (!allColumnsCovered(box, islands)) {
                    it.remove();
                    if (debugLogging) {
                        LOGGER.info("[TwilightWorldVariations][skylands] dropped TF giant hollow tree x[{}..{}] z[{}..{}] (footprint not fully on SKYLANDS island land)",
                                box.minX, box.maxX, box.minZ, box.maxZ);
                    }
                }
            }
        } catch (RuntimeException e) {
            LOGGER.warn("[TwilightWorldVariations] SKYLANDS: could not filter TF hollow trees: {}", e.toString());
        }
    }

    private static boolean allColumnsCovered(StructureBoundingBox box, List<Island> islands) {
        int width = box.maxX - box.minX + 1;
        int depth = box.maxZ - box.minZ + 1;
        if (width <= 0 || depth <= 0 || width > 160 || depth > 160) {
            return false; // unusually large / invalid footprint: do not risk a tree in the void
        }
        for (int x = box.minX; x <= box.maxX; x++) {
            for (int z = box.minZ; z <= box.maxZ; z++) {
                boolean covered = false;
                for (int i = 0; i < islands.size(); i++) {
                    Island island = islands.get(i);
                    double dx = x - island.centerX;
                    double dz = z - island.centerZ;
                    double distSq = dx * dx + dz * dz;
                    if (distSq > island.maxRadiusSq) {
                        continue;
                    }
                    double dist = Math.sqrt(distSq);
                    if (dist <= island.effectiveRadius(Math.atan2(dz, dx))) {
                        covered = true;
                        break;
                    }
                }
                if (!covered) {
                    return false;
                }
            }
        }
        return true;
    }

    private static void clearAll(World world, Chunk chunk, int lx, int lz) {
        for (int y = 0; y <= 255; y++) {
            setAir(world, chunk, lx, y, lz);
        }
    }

    private static void setAir(World world, Chunk chunk, int x, int y, int z) {
        Block current = chunk.getBlock(x, y, z);
        if (current != Blocks.air) {
            ChunkBlockStorage.setBlockRaw(world, chunk, x, y, z, Blocks.air, 0);
        }
    }

    /**
     * Seals cave openings that reach the newly cut underside, so a floating island gets a thin
     * stone floor instead of open caves facing the void.
     */
    private static void sealUnderside(World world, Chunk chunk, int x, int bottom, int z) {
        for (int y = bottom; y <= bottom + 1 && y <= 255; y++) {
            if (y < 1) {
                continue;
            }
            Block current = chunk.getBlock(x, y, z);
            if (!isSolidSeal(current)) {
                ChunkBlockStorage.setBlockRaw(world, chunk, x, y, z, Blocks.stone, 0);
            }
        }
    }

    private static boolean isSolidSeal(Block block) {
        if (block == null || block == Blocks.air) {
            return false;
        }
        Material material = block.getMaterial();
        if (material == Material.water || material == Material.lava || material == Material.plants
                || material == Material.vine || material == Material.leaves || material == Material.snow
                || material == Material.craftedSnow || material == Material.fire || material == Material.web) {
            return false;
        }
        return block.isOpaqueCube();
    }

    /** Finds the topmost terrain surface, ignoring trees, plants, liquids and other non-ground blocks. */
    private static int findGroundY(Chunk chunk, int lx, int lz) {
        for (int y = 255; y >= 1; y--) {
            Block block = chunk.getBlock(lx, y, lz);
            if (block == null || block == Blocks.air) {
                continue;
            }
            Material material = block.getMaterial();
            if (material == Material.air || material == Material.water || material == Material.lava
                    || material == Material.wood || material == Material.leaves || material == Material.plants
                    || material == Material.vine || material == Material.fire || material == Material.web
                    || material == Material.circuits || material == Material.portal || material == Material.cactus
                    || material == Material.gourd || material == Material.cake) {
                continue;
            }
            if (block.isOpaqueCube()) {
                return y;
            }
        }
        return -1;
    }

    private static final class Island {
        final int centerX;
        final int centerZ;
        final int radius;
        final double phaseA;
        final double phaseB;
        final double maxRadiusSq;

        Island(int centerX, int centerZ, int radius, double phaseA, double phaseB) {
            this.centerX = centerX;
            this.centerZ = centerZ;
            this.radius = radius;
            this.phaseA = phaseA;
            this.phaseB = phaseB;
            double maxRadius = radius * 1.18;
            this.maxRadiusSq = maxRadius * maxRadius;
        }

        /** Slightly irregular, deterministic outline instead of a perfect circle. */
        double effectiveRadius(double angle) {
            double factor = 1.0 + 0.11 * Math.sin(3.0 * angle + phaseA) + 0.06 * Math.sin(5.0 * angle + phaseB);
            return radius * factor;
        }
    }
}
