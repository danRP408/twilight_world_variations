package danrp408.twilight_world_variations.world;

import java.util.Random;

import net.minecraft.world.World;
import twilightforest.world.TFTreeGenerator;

/**
 * Wraps Twilight Forest's alternate canopy generator (e.g. the giant canopy mushroom
 * {@code TFGenCanopyMushroom}) for SKYLANDS worlds. Like {@link GuardedCanopyTreeGenerator} for
 * ordinary canopy trees, it refuses placements whose whole footprint would not lie on island
 * land, so the island trimming can never cut a canopy tree/mushroom apart at the rim and leave
 * floating canopy/branch wood in the void. Other world variations pass straight through.
 */
public final class GuardedAlternateCanopyGenerator extends TFTreeGenerator {
    private final TFTreeGenerator delegate;

    public GuardedAlternateCanopyGenerator(TFTreeGenerator delegate) {
        this.delegate = delegate;
    }

    @Override
    public boolean generate(World world, Random random, int x, int y, int z) {
        if (world != null && world.provider != null
                && world.provider.worldChunkMgr instanceof SkylandsBiomeManager) {
            if (!SkylandsTransformer.isFootprintOnIsland(world, (SkylandsBiomeManager) world.provider.worldChunkMgr,
                    x, z, SkylandsTransformer.CANOPY_TREE_FOOTPRINT_RADIUS)) {
                return false;
            }
        }
        return delegate.generate(world, random, x, y, z);
    }
}
