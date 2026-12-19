package danrp408.twilight_world_variations.world;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.ChunkProviderServer;

import twilightforest.block.TFBlocks;

import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * Keeps the area around the World Tree free of other trees.
 *
 * <p>Two layers cooperate: the guarded TF canopy generator and the hollow-oak biome check refuse
 * new trees inside {@link WorldTreeGenerator#CLEARING_RADIUS}, and this class removes what other
 * generators (vanilla WorldGenBigTree, birchGen / worldGeneratorTrees chosen by TFBiomeBase,
 * hollow oaks of earlier chunks and other tree-like decorations) still place inside the circle.
 * Only foreign tree blocks (TF log/leaf/root blocks, vanilla logs and leaves) are removed; the
 * World Tree's own blocks, the terrain and all other decoration stay untouched.</p>
 */
public final class WorldTreeClearing {
    private static final int MAX_Y = 250;

    private WorldTreeClearing() {
    }

    public static boolean isForeignTreeBlock(Block block) {
        if (block == null || block == Blocks.air) {
            return false;
        }
        return block == TFBlocks.log || block == TFBlocks.leaves || block == TFBlocks.root
                || block == TFBlocks.magicLog || block == TFBlocks.magicLeaves || block == TFBlocks.leaves3
                || block == TFBlocks.darkleaves
                || block == Blocks.log || block == Blocks.log2 || block == Blocks.leaves || block == Blocks.leaves2;
    }

    private static boolean chunkIntersectsClearing(int x0, int z0) {
        double cx = WorldTreeGenerator.getCentreX();
        double cz = WorldTreeGenerator.getCentreZ();
        double nx = Math.max(x0, Math.min(cx, x0 + 15));
        double nz = Math.max(z0, Math.min(cz, z0 + 15));
        double dx = nx - cx;
        double dz = nz - cz;
        return dx * dx + dz * dz <= WorldTreeGenerator.CLEARING_RADIUS * WorldTreeGenerator.CLEARING_RADIUS;
    }

    /** Removes every foreign tree block inside the clearing from one chunk; returns how many were removed. */
    public static int clearChunk(World world, int chunkX, int chunkZ) {
        int x0 = chunkX << 4;
        int z0 = chunkZ << 4;
        if (!chunkIntersectsClearing(x0, z0)) {
            return 0;
        }
        Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
        int removed = 0;
        for (int lx = 0; lx < 16; lx++) {
            int wx = x0 + lx;
            for (int lz = 0; lz < 16; lz++) {
                int wz = z0 + lz;
                if (!WorldTreeGenerator.isInsideClearing(wx, wz)) {
                    continue;
                }
                for (int y = 1; y <= MAX_Y; y++) {
                    if (isForeignTreeBlock(chunk.getBlock(lx, y, lz))) {
                        world.setBlockToAir(wx, y, wz);
                        removed++;
                    }
                }
            }
        }
        return removed;
    }

    /**
     * Called after a chunk was populated. Cleans the freshly populated chunk and its already
     * loaded neighbours (trees can write across chunk borders). When {@code treeJustGrew} is true
     * the entire already loaded area of the clearing is cleaned once, catching chunks that were
     * populated before the World Tree itself existed.
     */
    public static void clearAfterPopulate(World world, int chunkX, int chunkZ, boolean treeJustGrew) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        ChunkProviderServer cps = ((WorldServer) world).theChunkProviderServer;
        if (cps == null) {
            return;
        }
        int total = 0;
        if (treeJustGrew) {
            int c0x = Math.floorDiv((int) Math.floor(WorldTreeGenerator.getCentreX() - WorldTreeGenerator.CLEARING_RADIUS), 16);
            int c1x = Math.floorDiv((int) Math.floor(WorldTreeGenerator.getCentreX() + WorldTreeGenerator.CLEARING_RADIUS), 16);
            int c0z = Math.floorDiv((int) Math.floor(WorldTreeGenerator.getCentreZ() - WorldTreeGenerator.CLEARING_RADIUS), 16);
            int c1z = Math.floorDiv((int) Math.floor(WorldTreeGenerator.getCentreZ() + WorldTreeGenerator.CLEARING_RADIUS), 16);
            for (int cx = c0x; cx <= c1x; cx++) {
                for (int cz = c0z; cz <= c1z; cz++) {
                    if (cps.chunkExists(cx, cz)) {
                        total += clearChunk(world, cx, cz);
                    }
                }
            }
        }
        // Trees can write slightly more than one chunk away from where they were generated, so
        // clean a two-chunk neighbourhood (clearChunk rejects chunks outside the clearing at once).
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int cx = chunkX + dx;
                int cz = chunkZ + dz;
                if (cps.chunkExists(cx, cz)) {
                    total += clearChunk(world, cx, cz);
                }
            }
        }
        if (total > 0) {
            TwilightWorldVariations.LOGGER.info(
                    "[TwilightWorldVariations] World Tree clearing removed {} foreign log/leaf blocks after populate of chunk ({}, {})",
                    total, chunkX, chunkZ);
        }
    }
}
