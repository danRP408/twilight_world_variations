package danrp408.twilight_world_variations.block;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * One-block-high cross-rendered magical plant of the World Tree ground flora (star bloom, glow
 * grass). Emits the light level baked into its texture idea (set through setLightLevel by the
 * caller), needs no support block, never pops off and is never overwritten by neighbours.
 */
public class BlockWorldTreeFlower extends Block {
    public BlockWorldTreeFlower(String unlocalizedName, float lightLevel) {
        super(Material.vine);
        this.setHardness(0.2F);
        this.setStepSound(Block.soundTypeGrass);
        this.setCreativeTab(CreativeTabs.tabDecorations);
        this.setBlockName(unlocalizedName);
        this.setLightLevel(lightLevel);
        this.setLightOpacity(0);
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    public int getRenderType() {
        return 1; // crossed planes like flowers / grass
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block block) {
        // Magical flora stays in place regardless of neighbours.
    }

    @Override
    public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return true;
    }
}
