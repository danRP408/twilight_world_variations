package danrp408.twilight_world_variations.world;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import twilightforest.block.TFBlocks;
import twilightforest.world.TFWorld;

/**
 * Rebuilds the noise-shaped LIMITED_MAP ocean and normalises water heights in newly generated
 * chunks.
 *
 * <p><b>Water level.</b> Every levelled water surface (ocean, lakes, ponds and swamp pools) has its
 * highest water block at {@link #OCEAN_SURFACE_Y} = 30, one block below Twilight Forest's
 * {@code TFWorld.SEALEVEL} (31). A water block at Y=30 renders its surface at about Y=30.875, the
 * same height as the top of a grass block at Y=30 (top at Y=31, where the player stands). Putting
 * the top water block at Y=31 instead makes water stand one block higher than those shore plains.</p>
 *
 * <p><b>All surface water at the same level.</b> Every land column whose exposed top block is water
 * has its water surface levelled to {@link #OCEAN_SURFACE_Y}: water above that level is removed and
 * open air below it is filled with still water. This makes inland lakes, ponds and swamp pools share
 * the same water table as the ocean.</p>
 *
 * <p><b>Shore flush with the sea.</b> Only the outermost land strip (columns up to
 * {@link #COAST_EDGE_WIDTH} blocks inland from the waterline) is levelled: its natural terrain top
 * is cut down or filled up so that the finished grass/sand block sits at {@link #OCEAN_SURFACE_Y},
 * with its top flush with the rendered water surface (about 0.875 blocks).
 * Everything further inland keeps its natural Twilight Forest terrain height and is never filled
 * or raised, so the land height is not flattened into artificial terraces.</p>
 *
 * <p><b>Decorative ponds stay natural.</b> The inland water levelling runs only when a chunk is
 * first generated ({@link #transform}). After a chunk has been populated the coast is finished with
 * {@link #finishCoast}, which touches only the ocean and the outermost shore strip. Small random
 * ponds placed by Twilight Forest's decoration (WorldGenLakes and the biome decorators) therefore
 * keep their original water level and shape instead of being drained into bare stone pits or
 * flooded over their banks.</p>
 *
 * <p>All writes go through {@link ChunkBlockStorage} (no block-update or lighting callbacks); the
 * chunk lighting/height map is rebuilt once at the end when anything changed.</p>
 */
public final class PresetOceanTransformer {
    /**
     * Highest water block of the ocean and of every levelled surface water: Y=30, one block below
     * {@code TFWorld.SEALEVEL} (31). A water block at Y=30 renders its surface at about 30.875,
     * flush with the top of a shore grass block placed at Y=30 (top at 31, player feet at 31).
     * Empirically, a top water block at Y=31 stood one visible block higher than the Y=30 grass
     * shore plains of ordinary Twilight Forest lowland.
     */
    public static final int OCEAN_SURFACE_Y = TFWorld.SEALEVEL - 1;

    /** Width in blocks (inland) of the outermost shore strip that is levelled to the sea surface. */
    public static final double COAST_EDGE_WIDTH = 3.0;

    private PresetOceanTransformer() {
    }

    public static void transform(World world, Chunk chunk, int chunkX, int chunkZ, PresetBiomeManager manager) {
        transform(world, chunk, chunkX, chunkZ, manager, true);
    }

    /**
     * Post-populate coast finishing: rebuilds ocean columns and levels the outermost shore strip,
     * but leaves every inland column alone. Decorative ponds created by populate keep their natural
     * water level.
     */
    public static void finishCoast(World world, Chunk chunk, int chunkX, int chunkZ, PresetBiomeManager manager) {
        transform(world, chunk, chunkX, chunkZ, manager, false);
    }

    private static void transform(World world, Chunk chunk, int chunkX, int chunkZ, PresetBiomeManager manager,
            boolean normalizeInland) {
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        if (manager.isPureOuterChunk(chunkX, chunkZ)) {
            // Outside the optional ocean ring the delegate's normal Twilight Forest terrain, biomes
            // and decorations are kept untouched (the biome layer already answers with the
            // boss-free outer biome at block level).
            return;
        }
        long seed = world.getSeed();
        boolean changed = false;
        byte[] biomeArray = chunk.getBiomeArray();
        for (int lx = 0; lx < 16; lx++) {
            int worldX = baseX + lx;
            for (int lz = 0; lz < 16; lz++) {
                int worldZ = baseZ + lz;
                double margin = manager.coastInlandMargin(worldX, worldZ);
                if (manager.isOuterWorld(worldX, worldZ)) {
                    // This column belongs to the infinite outer world: do not rebuild it as ocean.
                    biomeArray[lx + lz * 16] = (byte) manager.getBiomeAtBlock(worldX, worldZ).biomeID;
                    continue;
                }
                biomeArray[lx + lz * 16] = (byte) manager.getBiomeAtBlock(worldX, worldZ).biomeID;
                if (margin <= 0.0) {
                    fillOceanColumn(world, chunk, lx, lz, worldX, worldZ, seed);
                    changed = true;
                } else if (margin <= COAST_EDGE_WIDTH) {
                    if (normalizeLandColumn(world, chunk, lx, lz, margin) != 0) {
                        changed = true;
                    }
                } else if (normalizeInland && normalizeLandColumn(world, chunk, lx, lz, margin) != 0) {
                    changed = true;
                }
            }
        }
        if (changed) {
            chunk.generateSkylightMap();
        }
    }

    /**
     * Rebuilds one ocean column: bedrock at Y=0, stone below the floor, sand/gravel at the floor
     * (19..28) and still water above it up to {@link #OCEAN_SURFACE_Y}. Everything above the sea
     * surface is cleared.
     */
    private static void fillOceanColumn(World world, Chunk chunk, int lx, int lz, int worldX, int worldZ, long seed) {
        int floorTop = 24 + (int) Math.round(
                3.5 * CoastNoise.noise(seed ^ 0x0F67C0DE6L, worldX, worldZ, 23));
        if (floorTop < 19) {
            floorTop = 19;
        }
        if (floorTop > 28) {
            floorTop = 28;
        }
        boolean gravelTop = CoastNoise.noise(seed ^ 0x0F87C0DE8L, worldX, worldZ, 7) > 0.15;
        for (int y = 0; y <= OCEAN_SURFACE_Y; y++) {
            Block desired;
            if (y > floorTop) {
                desired = Blocks.water;
            } else if (y == 0) {
                desired = Blocks.bedrock;
            } else if (y == floorTop) {
                desired = gravelTop ? Blocks.gravel : Blocks.sand;
            } else if (y >= floorTop - 1) {
                desired = Blocks.sand;
            } else {
                desired = Blocks.stone;
            }
            Block existing = chunk.getBlock(lx, y, lz);
            if (existing != desired) {
                ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, desired, 0);
            }
        }
        for (int y = OCEAN_SURFACE_Y + 1; y <= 255; y++) {
            Block existing = chunk.getBlock(lx, y, lz);
            if (existing == Blocks.air) {
                continue;
            }
            ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.air, 0);
        }
    }

    /**
     * Applies the land rules to one column.
     *
     * @return 1 when something was changed, 0 otherwise
     */
    private static int normalizeLandColumn(World world, Chunk chunk, int lx, int lz, double margin) {
        SurfaceProbe probe = probeSurface(chunk, lx, lz);
        if (probe.waterTop >= 0) {
            return levelWaterColumn(world, chunk, lx, lz, probe.waterTop);
        }
        if (probe.groundTop < 0) {
            return 0;
        }
        if (margin <= COAST_EDGE_WIDTH) {
            return levelShoreColumn(world, chunk, lx, lz, probe.groundTop);
        }
        return 0;
    }

    /**
     * Looks down from the top of the column, ignoring air, plants, leaves, wood and twilight thorns.
     * The first remaining block decides the column type: water gives {@code waterTop}, anything
     * else gives {@code groundTop}.
     */
    private static SurfaceProbe probeSurface(Chunk chunk, int lx, int lz) {
        SurfaceProbe probe = new SurfaceProbe();
        for (int y = 255; y >= 1; y--) {
            Block block = chunk.getBlock(lx, y, lz);
            if (block == null || block == Blocks.air) {
                continue;
            }
            if (block == TFBlocks.thorns || block == TFBlocks.burntThorns || block == TFBlocks.thornRose) {
                continue;
            }
            Material material = block.getMaterial();
            if (material == Material.water) {
                probe.waterTop = y;
                return probe;
            }
            if (material == Material.air || material == Material.plants || material == Material.vine
                    || material == Material.leaves || material == Material.wood || material == Material.snow
                    || material == Material.craftedSnow || material == Material.fire || material == Material.web
                    || material == Material.circuits || material == Material.portal || material == Material.cactus
                    || material == Material.gourd || material == Material.cake) {
                continue;
            }
            probe.groundTop = y;
            return probe;
        }
        return probe;
    }

    /**
     * Levels the exposed water surface of one land column to the sea surface. Water above the sea
     * level is drained down to the sea surface (or until a non-water block such as ice or soil is
     * met). Water below the sea level is raised by filling the open space above it with still
     * water; air, plants, snow layers and leaves are replaceable for this, a solid block or log
     * obstructing the column makes it stay untouched.
     *
     * @return 1 when something was changed, 0 otherwise
     */
    private static int levelWaterColumn(World world, Chunk chunk, int lx, int lz, int waterTop) {
        if (waterTop > OCEAN_SURFACE_Y) {
            int changed = 0;
            for (int y = waterTop; y > OCEAN_SURFACE_Y; y--) {
                Block block = chunk.getBlock(lx, y, lz);
                if (block.getMaterial() != Material.water) {
                    break;
                }
                ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.air, 0);
                changed = 1;
            }
            return changed;
        }
        if (waterTop < OCEAN_SURFACE_Y) {
            for (int y = waterTop + 1; y <= OCEAN_SURFACE_Y; y++) {
                Block block = chunk.getBlock(lx, y, lz);
                Material material = block.getMaterial();
                if (block != Blocks.air && material != Material.water && material != Material.plants
                        && material != Material.vine && material != Material.snow
                        && material != Material.craftedSnow && material != Material.leaves) {
                    return 0;
                }
            }
            for (int y = waterTop + 1; y <= OCEAN_SURFACE_Y; y++) {
                Block block = chunk.getBlock(lx, y, lz);
                if (block != Blocks.water) {
                    ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.water, 0);
                }
            }
            return 1;
        }
        return 0;
    }

    /**
     * Levels the natural terrain top of the outermost shore strip to the sea surface: a top above
     * the sea is cut down, a top below the sea is filled up with soil. Non-natural surfaces
     * (masonry, wood, ...) are never touched. Columns further inland never reach this method.
     *
     * @return 1 when something was changed, 0 otherwise
     */
    private static int levelShoreColumn(World world, Chunk chunk, int lx, int lz, int groundTop) {
        if (groundTop == OCEAN_SURFACE_Y) {
            return 0;
        }
        Block surface = chunk.getBlock(lx, groundTop, lz);
        boolean natural = surface == Blocks.grass || surface == Blocks.dirt || surface == Blocks.sand
                || surface == Blocks.gravel || surface == Blocks.clay || surface == Blocks.mycelium
                || surface == Blocks.stone;
        if (!natural) {
            return 0;
        }
        Block newTop = surface == Blocks.sand ? Blocks.sand
                : surface == Blocks.stone ? Blocks.stone
                : surface == Blocks.gravel ? Blocks.gravel
                : surface == Blocks.clay ? Blocks.clay
                : surface == Blocks.mycelium ? Blocks.mycelium : Blocks.grass;
        if (groundTop > OCEAN_SURFACE_Y) {
            for (int y = groundTop; y > OCEAN_SURFACE_Y; y--) {
                ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.air, 0);
            }
            ChunkBlockStorage.setBlockRaw(world, chunk, lx, OCEAN_SURFACE_Y, lz, newTop, 0);
            return 1;
        }
        for (int y = groundTop + 1; y < OCEAN_SURFACE_Y; y++) {
            ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.dirt, 0);
        }
        ChunkBlockStorage.setBlockRaw(world, chunk, lx, OCEAN_SURFACE_Y, lz, newTop, 0);
        return 1;
    }

    private static final class SurfaceProbe {
        int groundTop = -1;
        int waterTop = -1;
    }
}
