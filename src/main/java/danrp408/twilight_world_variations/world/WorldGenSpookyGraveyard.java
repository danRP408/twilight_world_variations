package danrp408.twilight_world_variations.world;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntityMobSpawner;
import net.minecraft.world.World;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.content.SpookyForestContent;
import twilightforest.entity.EntityTFWraith;

/**
 * G2 Spooky Forest graveyard feature (1.7.10 port of high-version
 * {@code twilightforest:graveyard}).
 *
 * <p>The high-version base template is a 22x13 clearing with dirt below a
 * grass layer. Its boundary canopy fence is intentionally not ported (the
 * 1.7.10 version has no TF wood fences); everything else follows the high
 * template's 3x3 flat gravestones, buried TNT trap, trapped chest with the
 * graveyard loot table, cobwebs, wraith, and occasional zombie spawner.
 * Smooth-stone slabs become 1.7.10 {@code minecraft:stone_slab:0} as agreed.</p>
 */
public final class WorldGenSpookyGraveyard {
    private static final int WIDTH = 22;
    private static final int DEPTH = 13;

    private WorldGenSpookyGraveyard() {
    }

    public static boolean generate(World world, Random rand, int chunkX, int chunkZ) {
        if (SpookyForestContent.biome == null) {
            return false;
        }
        // Center the 22x13 clearing roughly on the decorating chunk.
        int baseX = chunkX - 3;
        int baseZ = chunkZ + 2;
        if (world.getBiomeGenForCoords(baseX + WIDTH / 2, baseZ + DEPTH / 2) != SpookyForestContent.biome) {
            return false;
        }

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        long sumY = 0;
        for (int dx = 0; dx < WIDTH; dx++) {
            for (int dz = 0; dz < DEPTH; dz++) {
                int y = surfaceY(world, baseX + dx, baseZ + dz);
                if (y <= 1) {
                    return false;
                }
                Block top = world.getBlock(baseX + dx, y - 1, baseZ + dz);
                if (top != Blocks.grass && top != Blocks.dirt && top != Blocks.stone) {
                    return false;
                }
                minY = Math.min(minY, y);
                maxY = Math.max(maxY, y);
                sumY += y;
            }
        }
        if (maxY - minY > 4) {
            return false;
        }
        int baseY = (int) Math.round((double) sumY / (WIDTH * DEPTH));

        // Base template: y=baseY-1 dirt, y=baseY grass, air above. Boundary
        // canopy fences are omitted because TF wood products are not ported.
        for (int dx = 0; dx < WIDTH; dx++) {
            for (int dz = 0; dz < DEPTH; dz++) {
                int x = baseX + dx;
                int z = baseZ + dz;
                world.setBlock(x, baseY - 1, z, Blocks.dirt, 0, 2);
                world.setBlock(x, baseY, z, Blocks.grass, 0, 2);
                for (int y = baseY + 1; y <= baseY + 5; y++) {
                    world.setBlock(x, y, z, Blocks.air, 0, 2);
                }
                // Fill under the foundation so the clearing does not float
                // over a locally low terrain sample.
                for (int y = baseY - 2; y >= baseY - 4 && world.getBlock(x, y, z) == Blocks.air; y--) {
                    world.setBlock(x, y, z, Blocks.dirt, 0, 2);
                }
            }
        }

        List<int[]> spawnerCandidates = new ArrayList<int[]>();
        int innerMinX = 2;
        int innerMaxX = WIDTH - 3;
        int innerMinZ = 2;
        int innerMaxZ = DEPTH - 3;
        for (int x = innerMinX; x <= innerMaxX; x += 3) {
            for (int z = innerMinZ; z <= innerMaxZ; z += 3) {
                // Leave a small central aisle, like the high-version grid.
                if (Math.abs(x - (WIDTH - 1) / 2) <= 1 && Math.abs(z - (DEPTH - 1) / 2) <= 1) {
                    continue;
                }
                if (rand.nextInt(3) == 0) {
                    continue;
                }
                int dir = rand.nextInt(4);
                int dirX = dir == 0 ? 1 : dir == 2 ? -1 : 0;
                int dirZ = dir == 1 ? 1 : dir == 3 ? -1 : 0;
                int gx = baseX + x;
                int gz = baseZ + z;
                int gy = baseY - 1;
                placeGrave(world, rand, gx, gy, gz, dirX, dirZ, spawnerCandidates);
            }
        }

        // Scatter spider webs in empty spots above the grass.
        for (int dx = 1; dx < WIDTH - 1; dx++) {
            for (int dz = 1; dz < DEPTH - 1; dz++) {
                if (rand.nextInt(12) == 0
                        && world.isAirBlock(baseX + dx, baseY + 1, baseZ + dz)) {
                    world.setBlock(baseX + dx, baseY + 1, baseZ + dz, Blocks.web, 0, 2);
                }
            }
        }

        // Convert grave DATA markers to spawners (25% each).
        for (int[] marker : spawnerCandidates) {
            if (rand.nextInt(4) == 0) {
                int x = marker[0];
                int y = marker[1];
                int z = marker[2];
                world.setBlock(x, y, z, Blocks.mob_spawner, 0, 2);
                TileEntity tile = world.getTileEntity(x, y, z);
                if (tile instanceof TileEntityMobSpawner) {
                    ((TileEntityMobSpawner) tile).func_145881_a().setEntityName("twilight_world_variations.RisingZombie");
                }
            }
        }
        return true;
    }

    /**
     * Places one flat 3x3 gravestone. Local grave coordinates:
     * x=0..2 along the facing axis; local y=0..2 corresponds to world
     * y=baseY-1..baseY+1, exactly as the high-version template.
     */
    private static void placeGrave(World world, Random rand, int gx, int gy, int gz,
                                   int dirX, int dirZ, List<int[]> spawnerCandidates) {
        int type = rand.nextInt(3); // 0 full, 1 upper, 2 lower
        // Foundation: mossy cobblestone at the two left-hand cells.
        setAlong(world, gx, gy, gz, dirX, dirZ, 0, Blocks.mossy_cobblestone, 0);
        setAlong(world, gx, gy, gz, dirX, dirZ, 1, Blocks.mossy_cobblestone, 0);
        setAlong(world, gx, gy + 1, gz, dirX, dirZ, 0, Blocks.air, 0);
        setAlong(world, gx, gy + 1, gz, dirX, dirZ, 1, Blocks.air, 0);

        if (type == 0) { // grave_full: two smooth slab halves + wall at z=2
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 0, Blocks.stone_slab, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 1, Blocks.stone_slab, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 2, Blocks.cobblestone_wall, 1);
        } else if (type == 1) { // grave_upper: marker at local (1,1)
            int mx = gx + dirX;
            int mz = gz + dirZ;
            spawnerCandidates.add(new int[] { mx, gy + 1, mz });
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 0, Blocks.air, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 1, Blocks.stone_slab, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 2, Blocks.cobblestone_wall, 1);
        } else { // grave_lower: marker at local (0,1), slab only at x=0
            spawnerCandidates.add(new int[] { gx, gy + 1, gz });
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 0, Blocks.stone_slab, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 1, Blocks.air, 0);
            setAlong(world, gx, gy + 2, gz, dirX, dirZ, 2, Blocks.cobblestone_wall, 1);
        }

        if (type == 0 && rand.nextBoolean()) {
            // Buried TNT ring (only 1/3 of full/random-half graves).
            if (rand.nextInt(3) == 0) {
                int[][] tnt = { { 1, 0 }, { 2, 0 }, { 0, 1 }, { 3, 1 }, { 1, 2 }, { 2, 2 } };
                int perpX = -dirZ;
                int perpZ = dirX;
                for (int[] cell : tnt) {
                    int tx = gx + cell[0] * dirX + cell[1] * perpX;
                    int tz = gz + cell[0] * dirZ + cell[1] * perpZ;
                    world.setBlock(tx, gy, tz, Blocks.tnt, 0, 2);
                }
            }
            // Trapped chest above the mossy foundation, facing a random way.
            int offset = rand.nextInt(2);
            int cx = gx + offset * dirX;
            int cz = gz + offset * dirZ;
            int cy = gy + 1;
            world.setBlock(cx, cy, cz, Blocks.trapped_chest, 2 + rand.nextInt(4), 2);
            world.setBlock(cx, cy - 1, cz, Blocks.mossy_cobblestone, 0, 2);
            TileEntity tile = world.getTileEntity(cx, cy, cz);
            if (tile instanceof TileEntityChest) {
                TileEntityChest chest = (TileEntityChest) tile;
                GraveyardLootTable.fill(chest, rand);
                chest.markDirty();
            } else {
                TwilightWorldVariations.LOGGER.warn("[TwilightWorldVariations] Graveyard chest at {}, {}, {} did not create a TileEntityChest", cx, cy, cz);
            }
            // A Twilight Wraith guards the grave (existing 1.7.10 TF entity).
            EntityTFWraith wraith = new EntityTFWraith(world);
            wraith.setLocationAndAngles(gx + 0.5D, gy + 1.0D, gz + 0.5D, rand.nextFloat() * 360.0F, 0.0F);
            world.spawnEntityInWorld(wraith);
        }
    }

    private static void setAlong(World world, int ox, int y, int oz, int dirX, int dirZ,
                                 int step, Block block, int meta) {
        world.setBlock(ox + step * dirX, y, oz + step * dirZ, block, meta, 2);
    }

    private static int surfaceY(World world, int x, int z) {
        int y = Math.min(world.getHeight() - 1, 250);
        while (y > 0) {
            Block block = world.getBlock(x, y, z);
            // Ignore tree canopy/logs and plants above the real ground: the
            // vanilla heightmap includes leaves and would make the flat
            // graveyard clearing fail its grass/dirt/stone ground check.
            if (block == Blocks.grass || block == Blocks.dirt || block == Blocks.stone) {
                return y + 1;
            }
            y--;
        }
        return 0;
    }
}
