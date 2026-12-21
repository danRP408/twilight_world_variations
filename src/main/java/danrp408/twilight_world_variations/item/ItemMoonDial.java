package danrp408.twilight_world_variations.item;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * G2 Moon Dial (月相罗盘).
 *
 * <p>High-version Twilight Forest implements this item as a tooltip-only
 * item: it reports the current moon phase of the natural dimension (0 = full
 * moon ... 7 = waxing gibbous). 1.7.10 exposes the same phase through
 * {@link net.minecraft.world.World#getMoonPhase()}.</p>
 */
public class ItemMoonDial extends Item {
    public ItemMoonDial() {
        this.setUnlocalizedName("moonDial");
        this.setTextureName(TwilightWorldVariations.MODID + ":moon_dial");
        this.setMaxStackSize(1);
        this.setCreativeTab(net.minecraft.creativetab.CreativeTabs.tabTools);
    }

    @Override
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public void addInformation(ItemStack stack, EntityPlayer player, List tooltip, boolean advanced) {
        int phase = -1;
        if (player != null) {
            World world = player.worldObj;
            if (world != null) {
                phase = world.getMoonPhase() & 7;
            }
        }
        String key = phase >= 0
                ? "item.moonDial.phase_" + phase
                : "item.moonDial.phase_unknown";
        tooltip.add(EnumChatFormatting.GRAY + StatCollector.translateToLocal(key));
    }
}
