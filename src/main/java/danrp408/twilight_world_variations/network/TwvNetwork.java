package danrp408.twilight_world_variations.network;

import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import cpw.mods.fml.relauncher.Side;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.world.WorldTreeGenerator;

/** Tiny network channel: only carries the World Tree centre to clients for the aurora renderer. */
public final class TwvNetwork {
    public static SimpleNetworkWrapper INSTANCE;

    private TwvNetwork() {
    }

    public static void init() {
        if (INSTANCE == null) {
            INSTANCE = NetworkRegistry.INSTANCE.newSimpleChannel(TwilightWorldVariations.MODID);
            INSTANCE.registerMessage(MessageTreeCentre.Handler.class, MessageTreeCentre.class, 0, Side.CLIENT);
        }
    }

    public static void sendCentre(EntityPlayerMP player, int centreX, int centreZ) {
        if (INSTANCE != null && player != null) {
            INSTANCE.sendTo(new MessageTreeCentre(centreX, centreZ), player);
        }
    }

    /** Sends the current World Tree centre to every connected player. */
    public static void notifyPlayers(World world) {
        if (!(world instanceof WorldServer)) {
            return;
        }
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) {
            return;
        }
        int cx = WorldTreeGenerator.getCentreX();
        int cz = WorldTreeGenerator.getCentreZ();
        for (Object o : server.getConfigurationManager().playerEntityList) {
            if (o instanceof EntityPlayerMP) {
                sendCentre((EntityPlayerMP) o, cx, cz);
            }
        }
    }
}
