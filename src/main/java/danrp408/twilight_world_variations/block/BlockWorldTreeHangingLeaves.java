package danrp408.twilight_world_variations.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;

/**
 * World Tree hanging leaves: cross-rendered (like vines / tall grass) drooping leaf curtains that
 * hang below the World Tree canopy. No collision, no support requirement, never decays and never
 * pops off when neighbours change. Emits no light itself (the glowing fruits at the curtain tips
 * do).
 */
public class BlockWorldTreeHangingLeaves extends Block {
    public BlockWorldTreeHangingLeaves() {
        super(Material.vine);
        this.setHardness(0.2F);
        this.setStepSound(Block.soundTypeGrass);
        this.setCreativeTab(CreativeTabs.tabDecorations);
        this.setBlockName("worldTreeHangingLeaves");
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
        return 1; // crossed planes, like grass / vines
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block block) {
        // Hanging leaf curtains stay in place regardless of neighbours.
    }

    @Override
    public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return true;
    }

    @Override
    public boolean isReplaceable(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return true;
    }

    @Override
    public int quantityDropped(Random rand) {
        return 0;
    }

    @Override
    public boolean isLeaves(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        return true;
    }
}
