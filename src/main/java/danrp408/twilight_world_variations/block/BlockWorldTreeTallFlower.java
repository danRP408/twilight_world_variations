package danrp408.twilight_world_variations.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * Two-block-high magical World Tree plant (moon lily): meta 0 = lower stem half, meta 1 = upper
 * flower half. Both halves are cross-rendered, non-solid, emit light and never pop off. Dropping
 * nothing prevents the upper half from existing as a broken single item.
 */
public class BlockWorldTreeTallFlower extends Block {
    @SideOnly(Side.CLIENT)
    private IIcon lowerIcon;
    @SideOnly(Side.CLIENT)
    private IIcon upperIcon;

    public BlockWorldTreeTallFlower(String unlocalizedName, float lightLevel) {
        super(Material.vine);
        this.setHardness(0.2F);
        this.setStepSound(Block.soundTypeGrass);
        this.setCreativeTab(CreativeTabs.tabDecorations);
        this.setBlockName(unlocalizedName);
        this.setLightLevel(lightLevel);
        this.setLightOpacity(0);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        this.lowerIcon = register.registerIcon(TwilightWorldVariations.MODID + ":moon_lily_lower");
        this.upperIcon = register.registerIcon(TwilightWorldVariations.MODID + ":moon_lily_upper");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        return (meta & 1) == 1 ? this.upperIcon : this.lowerIcon;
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
        return 1;
    }

    @Override
    public AxisAlignedBB getCollisionBoundingBoxFromPool(World world, int x, int y, int z) {
        return null;
    }

    @Override
    public void onNeighborBlockChange(World world, int x, int y, int z, Block block) {
    }

    @Override
    public boolean canPlaceBlockAt(World world, int x, int y, int z) {
        return true;
    }

    @Override
    public int quantityDropped(Random rand) {
        return 0;
    }

    @Override
    public int damageDropped(int meta) {
        return 0;
    }
}
