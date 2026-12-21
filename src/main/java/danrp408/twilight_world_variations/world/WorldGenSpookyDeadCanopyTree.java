package danrp408.twilight_world_variations.world;

import net.minecraft.block.Block;
import net.minecraft.world.World;
import twilightforest.world.TFGenCanopyTree;

/**
 * G2 dead canopy tree (无叶枯树冠).
 *
 * <p>High-version Spooky Forest's {@code tree/dead_canopy_tree} uses the same
 * branching canopy-log/wood trunk as a canopy tree, but places no leaves at
 * all. For 1.7.10 this subclass reuses {@link TFGenCanopyTree}'s branch
 * generator, turns every leaf blob into a no-op and suppresses the fireflies,
 * leaving only the bare branching canopy skeleton.</p>
 */
public class WorldGenSpookyDeadCanopyTree extends TFGenCanopyTree {
    public WorldGenSpookyDeadCanopyTree() {
        super(false);
        // Canopy log (meta 1) + canopy wood branch meta (13), same as
        // TFGenCanopyTree; no leaf block is ever placed.
        this.treeBlock = twilightforest.block.TFBlocks.log;
        this.treeMeta = 1;
        this.branchMeta = 13;
    }

    @Override
    public void makeLeafCircle(World world, int sx, int sy, int sz, int rad, Block blockValue, int metaValue,
                               boolean useHack) {
        // Dead canopy: intentionally no leaves.
    }

    @Override
    protected void addFirefly(World world, int x, int y, int z, int height, double angle) {
        // Dead trees carry no firefly lanterns.
    }
}
