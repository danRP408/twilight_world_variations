package danrp408.twilight_world_variations.block;

import java.util.Random;

import net.minecraft.block.BlockLeaves;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * World Tree leaves. The texture already carries its own colours, so all biome tint multipliers
 * return white. The leaves never decay, keep their alpha cut-out, and drop nothing when broken.
 */
public class BlockWorldTreeLeaves extends BlockLeaves {
    @SideOnly(Side.CLIENT)
    private IIcon leafIcon;

    public BlockWorldTreeLeaves() {
        super();
        this.setHardness(1.0F);
        this.setLightOpacity(1);
        this.setStepSound(soundTypeGrass);
        this.setCreativeTab(CreativeTabs.tabDecorations);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        this.leafIcon = register.registerIcon(TwilightWorldVariations.MODID + ":worldtree_leaves");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return leafIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getBlockColor() {
        return 0xFFFFFF;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderColor(int meta) {
        return 0xFFFFFF;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int colorMultiplier(IBlockAccess world, int x, int y, int z) {
        return 0xFFFFFF;
    }

    @Override
    public void updateTick(World world, int x, int y, int z, Random rand) {
        // World Tree leaves never decay.
    }

    @Override
    public void dropBlockAsItemWithChance(World world, int x, int y, int z, int meta, float chance, int fortune) {
        // Leaves drop nothing; the tree itself is the source of logs and bark.
    }

    @Override
    public int quantityDropped(Random rand) {
        return 0;
    }

    /** FML leaf-type name for ore dictionary / leaf related helpers. */
    @Override
    public String[] func_150125_e() {
        return new String[] { "worldTreeLeaves" };
    }
}
