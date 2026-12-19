package danrp408.twilight_world_variations.world;

import java.util.Arrays;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;

import twilightforest.TFMagicMapData;
import twilightforest.TwilightForestMod;
import twilightforest.item.ItemTFMagicMap;
import twilightforest.item.TFItems;
import danrp408.twilight_world_variations.TwilightWorldVariations;

/**
 * G16: makes Twilight Forest magic maps show their structure icons in LIMITED_MAP worlds.
 *
 * <p>TF magic maps only register a structure icon when the feature's pixel lies within
 * +/-{@code MAP_MARKER_LIMIT} (64 scaled pixels = 1024 blocks) of the map's centre, and the map
 * centre is rounded to a multiple of 2048 blocks when the map is created (or taken from
 * {@code WorldInfo} spawn when the map data is created lazily). The LIMITED_MAP continent with
 * its 21 preset features sits around (0, 0); a map centred on any other 2048-block grid point
 * (for example a magic map item obtained pre-filled, or one made far away) silently drops every
 * icon. Also, TF's own feature lookups inside the map code already go through our
 * {@link PresetBiomeManager} overrides ({@code isInFeatureChunk}/{@code getFeatureAt}/
 * {@code getFeatureID}), so once the map is centred on the continent every feature icon is added.
 *
 * <p>This tick handler watches players in the Twilight Forest dimension of LIMITED_MAP worlds and
 * recentres any magic maps they carry to the continent centre (0, 0); the colour buffer is cleared
 * so the map is redrawn around the continent. Maps that are already centred are left untouched.
 */
public final class LimitedMapMagicMapFix {
    public static final LimitedMapMagicMapFix INSTANCE = new LimitedMapMagicMapFix();

    private LimitedMapMagicMapFix() {
    }

    /**
     * Recentres a magic map data to the continent centre (0, 0) if it is not already there. Clears
     * the old colour buffer so the map is redrawn for the new area. Returns true when changed.
     */
    public static boolean recenter(TFMagicMapData data) {
        if (data == null) {
            return false;
        }
        if (data.xCenter == 0 && data.zCenter == 0) {
            return false;
        }
        data.xCenter = 0;
        data.zCenter = 0;
        if (data.colors != null) {
            Arrays.fill(data.colors, (byte) 0);
        }
        data.markDirty();
        return true;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        for (Object o : server.getConfigurationManager().playerEntityList) {
            if (!(o instanceof EntityPlayerMP)) {
                continue;
            }
            EntityPlayerMP player = (EntityPlayerMP) o;
            if (player.worldObj == null || player.worldObj.isRemote) {
                continue;
            }
            if (player.dimension != TwilightForestMod.dimensionID) {
                continue;
            }
            if (!(player.worldObj.getWorldChunkManager() instanceof PresetBiomeManager)) {
                continue;
            }
            ItemStack[] inventory = player.inventory.mainInventory;
            for (int i = 0; i < inventory.length; i++) {
                ItemStack stack = inventory[i];
                if (stack == null || stack.getItem() == null || stack.getItem() != TFItems.magicMap) {
                    continue;
                }
                try {
                    TFMagicMapData data = ((ItemTFMagicMap) stack.getItem()).getMapData(stack, player.worldObj);
                    if (data != null && (data.xCenter != 0 || data.zCenter != 0)) {
                        int oldX = data.xCenter;
                        int oldZ = data.zCenter;
                        recenter(data);
                        TwilightWorldVariations.LOGGER.info(
                                "[TwilightWorldVariations] LIMITED_MAP: recentred magic map #{} from ({}, {}) to continent centre (0, 0) so its structure icons can appear",
                                stack.getItemDamage(), oldX, oldZ);
                    }
                } catch (RuntimeException e) {
                    TwilightWorldVariations.LOGGER.warn(
                            "[TwilightWorldVariations] Could not check magic map centre for {}: {}",
                            player.getCommandSenderName(), e.toString());
                }
            }
        }
    }
}
