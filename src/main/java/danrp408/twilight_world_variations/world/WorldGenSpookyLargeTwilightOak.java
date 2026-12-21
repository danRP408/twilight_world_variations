package danrp408.twilight_world_variations.world;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;
import twilightforest.block.TFBlocks;
import twilightforest.world.TFTreeGenerator;

/**
 * G2 large twilight oak (大型暮色橡树).
 *
 * <p>High-version {@code tree/large_twilight_oak} uses vanilla's fancy-oak
 * trunk shape: a single-block-thick (1x1) twilight oak trunk, branches and a
 * wide leaf crown, with total trunk height in the 3..14 range
 * ({@code FancyTrunkPlacer(3, 11, 0)}). The previous 1.7.10 port reused
 * {@code TFGenCanopyOak}, which produces a 2x2 trunk and the much taller
 * canopy-tree skeleton. This generator builds a compact 1x1 fancy oak
 * using twilight oak log/leaves instead.</p>
 */
public class WorldGenSpookyLargeTwilightOak extends TFTreeGenerator {
    public WorldGenSpookyLargeTwilightOak() {
        super(false);
        this.treeBlock = TFBlocks.log;
        this.treeMeta = 0;       // Twilight Oak Log (vertical)
        this.branchMeta = 12;    // Twilight Oak Wood (branches, all-bark)
        this.leafBlock = TFBlocks.leaves;
        this.leafMeta = 0;       // Twilight Oak Leaves
        this.rootBlock = TFBlocks.log;
        this.rootMeta = 0;
    }

    @Override
    public boolean generate(World world, Random random, int x, int y, int z) {
        if (y < 1 || y + 16 >= world.getHeight()) {
            return false;
        }
        Material soil = world.getBlock(x, y - 1, z).getMaterial();
        if (soil != Material.grass && soil != Material.ground) {
            return false;
        }

        // FancyTrunkPlacer(3, 11, 0) in high-version TF: a modest 1x1 trunk,
        // not a giant canopy tree. 4..11 blocks keeps the profile close to
        // the high-version fancy oak while avoiding the tall canopy look.
        int height = 4 + random.nextInt(8);

        // Check trunk column is free (air/leaves/replaceable only).
        for (int dy = 0; dy < height; dy++) {
            Block block = world.getBlock(x, y + dy, z);
            if (block != null && block != net.minecraft.init.Blocks.air
                    && !block.isLeaves(world, x, y + dy, z)
                    && !block.isReplaceable(world, x, y + dy, z)) {
                return false;
            }
        }

        // 1x1 straight trunk.
        for (int dy = 0; dy < height; dy++) {
            setBlockAndMetadata(world, x, y + dy, z, treeBlock, treeMeta);
        }
        world.getBlock(x, y - 1, z).onPlantGrow(world, x, y - 1, z, x, y, z);

        int topY = y + height - 1;
        // Central crown: wide top, smaller cap above.
        makeCrownLayer(world, random, x, topY - 1, z, 2);
        makeCrownLayer(world, random, x, topY, z, 2);
        makeCrownLayer(world, random, x, topY + 1, z, 1);
        drawLeafBlob(world, x, topY, z, 2, leafBlock, leafMeta);

        // Fancy oak branches: 2-4 short branches on the upper half, each
        // ending in a small leaf cluster. Branch wood uses meta 12 (bark on
        // all sides) just like TFGenSmallTwilightOak's branchMeta.
        int numBranches = 2 + random.nextInt(3);
        int[] dirX = { 1, -1, 0, 0 };
        int[] dirZ = { 0, 0, 1, -1 };
        for (int branch = 0; branch < numBranches; branch++) {
            int direction = random.nextInt(4);
            int branchY = topY - 2 - random.nextInt(Math.min(3, Math.max(1, height - 2)));
            int length = 2 + random.nextInt(2);
            int bx = x;
            int bz = z;
            int by = branchY;
            for (int step = 1; step <= length; step++) {
                bx = x + dirX[direction] * step;
                bz = z + dirZ[direction] * step;
                if (step >= 2) {
                    by++;
                }
                Block existing = world.getBlock(bx, by, bz);
                if (existing == net.minecraft.init.Blocks.air
                        || existing.isLeaves(world, bx, by, bz)
                        || existing.isReplaceable(world, bx, by, bz)) {
                    setBlockAndMetadata(world, bx, by, bz, treeBlock, branchMeta);
                }
            }
            drawLeafBlob(world, bx, by + 1, bz, 2, leafBlock, leafMeta);
        }
        return true;
    }

    /**
     * Draws a flat 5x5-ish leaf layer with corner trimming, matching the
     * high-version oak's rounded, slightly irregular fancy crown.
     */
    private void makeCrownLayer(World world, Random random, int cx, int cy, int cz, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                int ax = Math.abs(dx);
                int az = Math.abs(dz);
                if (ax == radius && az == radius) {
                    continue;
                }
                if (ax == radius && az == radius - 1 && random.nextBoolean()) {
                    continue;
                }
                if (az == radius && ax == radius - 1 && random.nextBoolean()) {
                    continue;
                }
                putLeafBlock(world, cx + dx, cy, cz + dz, leafBlock, leafMeta);
            }
        }
    }
}
