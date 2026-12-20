package danrp408.twilight_world_variations.world;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;
import twilightforest.TFFeature;
import twilightforest.TFGenericPacketHandler;
import twilightforest.TwilightForestMod;
import twilightforest.world.ChunkProviderTwilightForest;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Fixes Twilight Forest's structure-protection aura in LIMITED_MAP worlds.
 *
 * <p>TF's {@code TFTickHandler.updateStructureProtection} asks
 * {@code TFFeature.getFeatureForRegion(...)}, a static vanilla-grid lookup that bypasses a custom
 * world chunk manager. In LIMITED_MAP the preset structure at a given place is unrelated to that
 * vanilla-grid feature, so the aura (green protection box/packet) can appear around a Naga
 * Courtyard even though {@code TFFeature.nagaCourtyard} has no required achievement and is not
 * protected. This listener runs after TF's handler at the same 100-tick cadence (and immediately
 * when the state changes) and sends the correct protection/clear packet based on the feature
 * actually placed in the preset layout.</p>
 */
public final class PresetStructureProtection {
    public static final PresetStructureProtection INSTANCE = new PresetStructureProtection();

    private static final int CHECK_INTERVAL = 100;
    private final Map<UUID, Boolean> lastSentProtected = new WeakHashMap<UUID, Boolean>();

    private PresetStructureProtection() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayer player = event.player;
        World world = player.worldObj;
        if (world == null || world.isRemote || !(world.provider instanceof WorldProviderTwilightForest)) {
            return;
        }
        if (!(world.provider.worldChunkMgr instanceof PresetBiomeManager)) {
            return;
        }
        if (!world.getGameRules().getGameRuleBooleanValue(TwilightForestMod.ENFORCED_PROGRESSION_RULE)) {
            return;
        }
        if (player.capabilities.isCreativeMode) {
            return; // TF sends its own clear packet for creative players every interval
        }
        PresetBiomeManager manager = (PresetBiomeManager) world.provider.worldChunkMgr;
        ChunkProviderTwilightForest chunkProvider = ((WorldProviderTwilightForest) world.provider).getChunkProvider();
        if (chunkProvider == null) {
            return;
        }
        int x = MathHelper.floor_double(player.posX);
        int z = MathHelper.floor_double(player.posZ);
        StructureBoundingBox sbb = chunkProvider.getFullSBBNear(x, z, 100);
        TFFeature actualFeature = null;
        if (sbb != null) {
            actualFeature = manager.getActualFeatureNear(sbb.getCenterX(), sbb.getCenterZ());
        }
        boolean shouldProtect = sbb != null && actualFeature != null && actualFeature.hasProtectionAura
                && !actualFeature.doesPlayerHaveRequiredAchievement(player);
        boolean boundaryTick = world.getTotalWorldTime() % CHECK_INTERVAL == 0L;
        UUID uuid = player.getUniqueID();
        Boolean previous = lastSentProtected.get(uuid);
        if (!boundaryTick && previous != null && previous.booleanValue() == shouldProtect) {
            return;
        }
        try {
            if (shouldProtect) {
                // Locked preset structure: show the correct aura around the real structure box.
                TwilightForestMod.genericChannel.sendTo(
                        TFGenericPacketHandler.makeStructureProtectionPacket(sbb), (EntityPlayerMP) player);
            } else {
                // Naga Courtyard (no required achievement), an unlocked structure or no structure:
                // remove any wrong protection box that TF's vanilla-grid lookup may have sent.
                TwilightForestMod.genericChannel.sendTo(
                        TFGenericPacketHandler.makeStructureProtectionClearPacket(), (EntityPlayerMP) player);
            }
            lastSentProtected.put(uuid, Boolean.valueOf(shouldProtect));
        } catch (Throwable ignored) {
            // Never let a cosmetic protection packet break the player tick.
        }
    }

    /** Test helper: would the actual preset feature near the player require the protection aura? */
    public static boolean isActualStructureProtected(PresetBiomeManager manager, World world, EntityPlayer player) {
        if (manager == null || world == null || player == null) {
            return false;
        }
        if (!(world.provider instanceof WorldProviderTwilightForest)) {
            return false;
        }
        ChunkProviderTwilightForest cp = ((WorldProviderTwilightForest) world.provider).getChunkProvider();
        if (cp == null) {
            return false;
        }
        int x = MathHelper.floor_double(player.posX);
        int z = MathHelper.floor_double(player.posZ);
        StructureBoundingBox sbb = cp.getFullSBBNear(x, z, 100);
        if (sbb == null) {
            return false;
        }
        TFFeature actual = manager.getActualFeatureNear(sbb.getCenterX(), sbb.getCenterZ());
        return actual != null && actual.hasProtectionAura && !actual.doesPlayerHaveRequiredAchievement(player);
    }
}
