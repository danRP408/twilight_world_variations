package danrp408.twilight_world_variations.block;

import java.util.Random;

import net.minecraft.block.Block;
import net.minecraft.block.BlockRotatedPillar;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.content.WorldTreeContent;

/**
 * The World Tree log, in a bark-covered and a stripped variant.
 *
 * <p>Right-clicking a bark-covered World Tree log with an axe strips it: the block turns into the
 * stripped log with the same axis and drops 1-2 pieces of World Tree bark, which can be crafted
 * into paper. A single axe durability point is used per strip (not in creative mode).</p>
 */
public class BlockWorldTreeLog extends BlockRotatedPillar {
    private final boolean stripped;
    private final boolean glowing;

    @SideOnly(Side.CLIENT)
    private IIcon sideIcon;
    @SideOnly(Side.CLIENT)
    private IIcon topIcon;

    public BlockWorldTreeLog(boolean stripped) {
        this(stripped, false);
    }

    /**
     * @param glowing true for the glowing log variant (light level 12) that is embedded as random
     *                luminous spots in the World Tree trunk and branches
     */
    public BlockWorldTreeLog(boolean stripped, boolean glowing) {
        super(Material.wood);
        this.stripped = stripped;
        this.glowing = glowing;
        this.setHardness(2.5F);
        this.setResistance(8.0F);
        this.setStepSound(Block.soundTypeWood);
        this.setCreativeTab(CreativeTabs.tabBlock);
        if (glowing) {
            this.setLightLevel(12.0F / 15.0F);
        }
    }

    public boolean isStripped() {
        return stripped;
    }

    public boolean isGlowing() {
        return glowing;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        String base = TwilightWorldVariations.MODID + ":"
                + (stripped ? "worldtree_stripped_log" : (glowing ? "worldtree_glow_log" : "worldtree_log"));
        this.sideIcon = register.registerIcon(base + "_side");
        this.topIcon = register.registerIcon(base + "_top");
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected IIcon getSideIcon(int meta) {
        return sideIcon;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected IIcon getTopIcon(int meta) {
        return topIcon;
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
            float hitY, float hitZ) {
        if (stripped) {
            return false;
        }
        ItemStack held = player.getCurrentEquippedItem();
        if (!isAxe(held)) {
            return false;
        }
        if (!world.isRemote) {
            int dropped = stripLog(world, x, y, z, world.rand);
            if (dropped > 0) {
                world.playSoundEffect(x + 0.5D, y + 0.5D, z + 0.5D, "dig.wood", 1.0F,
                        0.85F + world.rand.nextFloat() * 0.2F);
                if (!player.capabilities.isCreativeMode && held != null) {
                    held.damageItem(1, player);
                }
            }
        }
        return true;
    }

    /**
     * Strips a bark-covered World Tree log at the given position: replaces it with the stripped
     * log (same axis metadata) and spawns 1-2 World Tree bark items. Returns the number of bark
     * items spawned, or 0 when the block there is not a bark-covered World Tree log.
     */
    public static int stripLog(World world, int x, int y, int z, Random rand) {
        Block block = world.getBlock(x, y, z);
        if (!(block instanceof BlockWorldTreeLog) || ((BlockWorldTreeLog) block).stripped) {
            return 0;
        }
        int meta = world.getBlockMetadata(x, y, z);
        world.setBlock(x, y, z, WorldTreeContent.strippedWorldTreeLog, meta, 3);
        int count = 1 + (rand.nextInt(3) == 0 ? 1 : 0);
        for (int i = 0; i < count; i++) {
            EntityItem item = new EntityItem(world, x + 0.5D, y + 0.85D, z + 0.5D,
                    new ItemStack(WorldTreeContent.worldTreeBark, 1));
            item.motionX = (rand.nextDouble() - 0.5D) * 0.12D;
            item.motionY = 0.15D + rand.nextDouble() * 0.08D;
            item.motionZ = (rand.nextDouble() - 0.5D) * 0.12D;
            item.delayBeforeCanPickup = 10;
            world.spawnEntityInWorld(item);
        }
        return count;
    }

    /** True when the stack is an axe (vanilla or a modded axe registered through Forge's tool classes). */
    public static boolean isAxe(ItemStack stack) {
        if (stack == null || stack.getItem() == null) {
            return false;
        }
        if (stack.getItem() instanceof ItemAxe) {
            return true;
        }
        try {
            return stack.getItem().getToolClasses(stack).contains("axe");
        } catch (RuntimeException e) {
            return false;
        }
    }
}
