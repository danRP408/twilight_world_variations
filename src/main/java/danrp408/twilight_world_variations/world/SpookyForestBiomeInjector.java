package danrp408.twilight_world_variations.world;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.event.world.WorldEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import danrp408.twilight_world_variations.content.SpookyForestContent;
import twilightforest.world.TFWorldChunkManager;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Adds the Spooky Forest biome to the genuine TFWorldChunkManager layer chain
 * of every Twilight Forest world (NORMAL and SKYLANDS). Registered on the
 * Forge event bus after VariationProviderSwitcher so the active manager is
 * already in place.
 */
public final class SpookyForestBiomeInjector {
    public static final SpookyForestBiomeInjector INSTANCE = new SpookyForestBiomeInjector();

    private SpookyForestBiomeInjector() {
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        World world = event.world;
        if (world == null || world.isRemote || !(world instanceof WorldServer)) {
            return;
        }
        if (!(world.provider instanceof WorldProviderTwilightForest)) {
            return;
        }
        if (world.provider.worldChunkMgr instanceof TFWorldChunkManager) {
            SpookyForestContent.injectBiomeInto((TFWorldChunkManager) world.provider.worldChunkMgr);
        }
    }
}
