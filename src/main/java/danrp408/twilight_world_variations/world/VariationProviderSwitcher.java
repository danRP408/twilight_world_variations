package danrp408.twilight_world_variations.world;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import danrp408.twilight_world_variations.TwilightWorldVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.config.WorldVariation;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.event.world.WorldEvent;
import twilightforest.world.ChunkProviderTwilightForest;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * Installs {@link VariationChunkProvider} around the genuine Twilight Forest chunk provider when
 * a server-side Twilight Forest dimension is loaded.
 *
 * <p>{@code WorldEvent.Load} fires after {@code WorldServer} has created its
 * {@code ChunkProviderServer} (and therefore its provider's chunk generator) but before the
 * initial spawn chunks are generated.</p>
 */
public final class VariationProviderSwitcher {
    private static final Logger LOGGER = LogManager.getLogger(TwilightWorldVariations.MODID);

    public static final VariationProviderSwitcher INSTANCE = new VariationProviderSwitcher();

    private VariationProviderSwitcher() {
    }

    @SubscribeEvent
    public void onWorldLoad(WorldEvent.Load event) {
        World world = event.world;
        if (world == null || world.isRemote) {
            return;
        }
        WorldVariation variation = ModConfig.variation;
        if (variation == WorldVariation.NORMAL) {
            // NORMAL means: do not touch the Twilight Forest world generation at all.
            return;
        }
        if (!(world instanceof WorldServer)) {
            return;
        }
        if (!(world.provider instanceof WorldProviderTwilightForest)) {
            return;
        }
        WorldServer server = (WorldServer) world;
        ChunkProviderServer cps = server.theChunkProviderServer;
        if (cps == null) {
            LOGGER.warn("[TwilightWorldVariations] Twilight dimension {} loaded but theChunkProviderServer is null; variation {} not installed",
                    world.provider.dimensionId, variation);
            return;
        }
        IChunkProvider current = cps.currentChunkProvider;
        if (current instanceof VariationChunkProvider) {
            return;
        }
        if (!(current instanceof ChunkProviderTwilightForest)) {
            LOGGER.warn("[TwilightWorldVariations] Twilight dimension {} uses unexpected chunk provider {}; variation {} not installed",
                    world.provider.dimensionId, current == null ? "null" : current.getClass().getName(), variation);
            return;
        }
        ModConfig.Settings settings = ModConfig.snapshot();
        PresetBiomeManager presetManager = null;
        SkylandsBiomeManager skylandsManager = null;
        if (variation == WorldVariation.LIMITED_MAP) {
            // LIMITED_MAP replaces Twilight Forest's random biome/feature layers with the fixed
            // 5x5 preset and a single deterministic structure per selected boss structure.
            // Install it before any chunk of this dimension is generated.
            WorldTreeGenerator.resetCentre();
            presetManager = new PresetBiomeManager(world, settings);
            world.provider.worldChunkMgr = presetManager;
            LOGGER.info("[TwilightWorldVariations] Installed fixed preset biome manager for LIMITED_MAP (dimension {})",
                    world.provider.dimensionId);
        } else if (variation == WorldVariation.SKYLANDS) {
            // G17 SKYLANDS: keep TF's original biome layers and original 16x16-chunk feature
            // grid. The manager only decides which cells exist and adds the guaranteed
            // subsidiary feature spots in the four special cells.
            skylandsManager = new SkylandsBiomeManager(world, settings);
            world.provider.worldChunkMgr = skylandsManager;
            SkylandsStructureSupport.installRavineDisabler((ChunkProviderTwilightForest) current);
        }
        VariationChunkProvider wrapper = new VariationChunkProvider(world, (ChunkProviderTwilightForest) current,
                variation, settings, presetManager, skylandsManager);
        cps.currentChunkProvider = wrapper;
        LOGGER.info("[TwilightWorldVariations] Installed {} for Twilight Forest dimension {} (world seed {}, world tree {}, limitedMap size {} chunks, skylands cell {} chunks radius {}-{} chance {}%)",
                variation, world.provider.dimensionId, world.getSeed(), settings.worldTreeEnabled,
                settings.limitedMapSizeChunks, settings.skylandsCellChunks, settings.skylandsRadiusMin,
                settings.skylandsRadiusMax, settings.skylandsChancePercent);
    }

    /** No shared world state is kept between server runs; wrapped providers are per-world objects. */
    public static void reset() {
        // Nothing to reset: a new server run creates fresh WorldServer and ChunkProviderServer instances.
    }
}
