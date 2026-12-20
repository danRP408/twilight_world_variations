package danrp408.twilight_world_variations.world;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.event.world.ChunkEvent;
import twilightforest.TFFeature;
import twilightforest.world.TFWorldChunkManager;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Removes cave/ravine voids from Naga Courtyard chunks in every Twilight Forest world variant
 * (NORMAL, SKYLANDS and LIMITED_MAP), including courtyards in already generated saves.
 *
 * <p>For new LIMITED_MAP chunks {@link VariationChunkProvider} already swaps the TF cave/ravine
 * carvers for no-op instances. This chunk-load listener is the general safety net: whenever a
 * Twilight Forest chunk overlapping a Naga Courtyard is loaded (newly generated or from disk), any
 * remaining underground air pockets inside the courtyard bounds are backfilled with stone before
 * the chunk is sent to the client. The heuristic fills air below the terrain roof (natural
 * stone/dirt/grass/etc.) and all air at or below Y=29 inside the courtyard footprint; open air
 * above the courtyard floor and masonry/trees above ground are left intact.</p>
 */
public final class NagaCourtyardCaveCleaner {
    public static final NagaCourtyardCaveCleaner INSTANCE = new NagaCourtyardCaveCleaner();
    private static int cleanedChunks = 0;
    private static int filledAirBlocks = 0;

    /** Extra safety margin around ComponentTFNagaCourtyardMain's bounding box (44/49 blocks). */
    private static final int MARGIN = 8;
    private static final int MAX_SCAN_Y = 80;
    private static final int ALWAYS_FILL_BELOW_Y = 29;

    private NagaCourtyardCaveCleaner() {
    }

    public static int getCleanedChunks() {
        return cleanedChunks;
    }

    public static int getFilledAirBlocks() {
        return filledAirBlocks;
    }

    public static int[] boundsAround(int centerX, int centerZ) {
        return new int[] { centerX - 44 - MARGIN, centerZ - 44 - MARGIN, centerX + 49 + MARGIN, centerZ + 49 + MARGIN };
    }

    /**
     * Finds the actual Naga Courtyard bounds near a chunk. LIMITED_MAP uses the preset manager's
     * placed feature; NORMAL/SKYLANDS probe the native 16-chunk feature grid around the chunk.
     */
    public static int[] findCourtyardBounds(World world, int chunkX, int chunkZ) {
        if (world == null || world.provider == null || world.provider.worldChunkMgr == null) {
            return null;
        }
        if (world.provider.worldChunkMgr instanceof PresetBiomeManager) {
            return ((PresetBiomeManager) world.provider.worldChunkMgr).getNagaCourtyardBoundsBlocks();
        }
        if (!(world.provider.worldChunkMgr instanceof TFWorldChunkManager)) {
            return null;
        }
        int[] offsets = new int[] { 0, -1, 1 };
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        for (int oi = 0; oi < offsets.length; oi++) {
            for (int oj = 0; oj < offsets.length; oj++) {
                int drx = offsets[oi];
                int drz = offsets[oj];
                ChunkCoordinates center = TFFeature.getNearestCenterXYZ(chunkX + drx * 16, chunkZ + drz * 16, world);
                int centerChunkX = center.posX >> 4;
                int centerChunkZ = center.posZ >> 4;
                TFFeature feature = TFFeature.getFeatureDirectlyAt(centerChunkX, centerChunkZ, world);
                if (feature == TFFeature.nagaCourtyard) {
                    int[] candidate = boundsAround((centerChunkX << 4) + 8, (centerChunkZ << 4) + 8);
                    // Adjacent feature-grid regions can contain other Naga Courtyards; only return
                    // the one whose courtyard footprint actually intersects the queried chunk.
                    if (baseX + 15 >= candidate[0] && baseX <= candidate[2]
                            && baseZ + 15 >= candidate[1] && baseZ <= candidate[3]) {
                        return candidate;
                    }
                }
            }
        }
        return null;
    }

    @SubscribeEvent
    public void onChunkLoad(ChunkEvent.Load event) {
        World world = event.world;
        if (world == null || world.isRemote || !(world.provider instanceof WorldProviderTwilightForest)) {
            return;
        }
        Chunk chunk = event.getChunk();
        if (chunk == null) {
            return;
        }
        int chunkX = chunk.xPosition;
        int chunkZ = chunk.zPosition;
        int[] bounds = findCourtyardBounds(world, chunkX, chunkZ);
        if (bounds == null) {
            return;
        }
        int baseX = chunkX << 4;
        int baseZ = chunkZ << 4;
        if (baseX + 15 < bounds[0] || baseX > bounds[2] || baseZ + 15 < bounds[1] || baseZ > bounds[3]) {
            return;
        }
        try {
            if (cleanChunk(world, chunk, bounds)) {
                chunk.generateSkylightMap();
                chunk.setChunkModified();
                cleanedChunks++;
            }
        } catch (RuntimeException ignored) {
            // Never block chunk loading because of the cosmetic cave cleanup.
        }
    }

    private static boolean cleanChunk(World world, Chunk chunk, int[] bounds) {
        int baseX = chunk.xPosition << 4;
        int baseZ = chunk.zPosition << 4;
        boolean changed = false;
        for (int lx = 0; lx < 16; lx++) {
            int wx = baseX + lx;
            if (wx < bounds[0] || wx > bounds[2]) {
                continue;
            }
            for (int lz = 0; lz < 16; lz++) {
                int wz = baseZ + lz;
                if (wz < bounds[1] || wz > bounds[3]) {
                    continue;
                }
                boolean naturalRoofSeen = false;
                for (int y = MAX_SCAN_Y; y >= 1; y--) {
                    Block block = chunk.getBlock(lx, y, lz);
                    if (block == Blocks.air) {
                        if (y <= ALWAYS_FILL_BELOW_Y || naturalRoofSeen) {
                            ChunkBlockStorage.setBlockRaw(world, chunk, lx, y, lz, Blocks.stone, 0);
                            changed = true;
                            filledAirBlocks++;
                        }
                    } else if (isNaturalTerrain(block)) {
                        naturalRoofSeen = true;
                    }
                }
            }
        }
        return changed;
    }

    private static boolean isNaturalTerrain(Block block) {
        return block == Blocks.stone || block == Blocks.dirt || block == Blocks.grass
                || block == Blocks.sand || block == Blocks.gravel || block == Blocks.clay
                || block == Blocks.mycelium || block == Blocks.sandstone;
    }
}
