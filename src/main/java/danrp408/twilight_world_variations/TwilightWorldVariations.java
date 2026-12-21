package danrp408.twilight_world_variations;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.Mod.EventHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import danrp408.twilight_world_variations.command.CommandTwilightVariations;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.world.VariationProviderSwitcher;
import net.minecraftforge.common.MinecraftForge;

/**
 * Entry point of Twilight World Variations, a world generation add-on for GTNH Twilight Forest
 * on Minecraft 1.7.10.
 *
 * <p>G1 scope: configurable world generation variations (NORMAL / SKYLANDS / LIMITED_MAP) plus the
 * optional World Tree in the centre of the LIMITED_MAP continent.</p>
 */
@Mod(modid = TwilightWorldVariations.MODID, name = TwilightWorldVariations.NAME, version = TwilightWorldVariations.VERSION, dependencies = "after:TwilightForest")
public class TwilightWorldVariations {
    public static final String MODID = "twilight_world_variations";
    public static final String NAME = "Twilight World Variations";
    public static final String VERSION = "0.3.0-1.7.10";

    public static final Logger LOGGER = LogManager.getLogger(MODID);

    @EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        ModConfig.load(event.getModConfigurationDirectory());
        danrp408.twilight_world_variations.content.WorldTreeContent.register();
        danrp408.twilight_world_variations.content.SpookyForestContent.register();
        danrp408.twilight_world_variations.network.TwvNetwork.init();
        // G2 placeholder entity (registered on both sides; client renderer below in init).
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                danrp408.twilight_world_variations.entity.EntityFinalBoss.class, "FinalBoss", 1, this, 80, 3, true);
        // G2 Rising Zombie: graveyard ambusher that rises out of the ground when looked at.
        cpw.mods.fml.common.registry.EntityRegistry.registerModEntity(
                danrp408.twilight_world_variations.entity.EntityTFRisingZombie.class, "RisingZombie", 2, this, 80, 3, true);
        // Tile entity of the Final Boss Spawner (TFBlocks.bossSpawner metadata 9 -> tile.TFBossSpawner:9).
        cpw.mods.fml.common.registry.GameRegistry.registerTileEntity(
                danrp408.twilight_world_variations.tileentity.TileEntityFinalBossSpawner.class,
                "twv_final_boss_spawner");
        LOGGER.info("[TwilightWorldVariations] preInit: active configured variation = {}", ModConfig.variation);
    }

    /** Client-server channel for HUD-only notices (shield broken countdown). */
    public static cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper NETWORK;

    @EventHandler
    public void init(FMLInitializationEvent event) {
        NETWORK = cpw.mods.fml.common.network.NetworkRegistry.INSTANCE.newSimpleChannel(MODID);
        NETWORK.registerMessage(danrp408.twilight_world_variations.network.NagaShieldLockMessage.Handler.class,
                danrp408.twilight_world_variations.network.NagaShieldLockMessage.class, 0,
                cpw.mods.fml.relauncher.Side.CLIENT);
        MinecraftForge.EVENT_BUS.register(VariationProviderSwitcher.INSTANCE);
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.SpookyForestBiomeInjector.INSTANCE);
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.TwilightSpawnHandler.INSTANCE);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.TwilightSpawnHandler.INSTANCE);
        danrp408.twilight_world_variations.content.WorldTreeContent.registerRecipes();
        // LIMITED_MAP: every arrival in the Twilight Forest dimension lands on the central continent.
        // FML gameevents (TickEvent, PlayerEvent...) are posted on FMLCommonHandler.instance().bus()
        // in 1.7.10, NOT on MinecraftForge.EVENT_BUS. Register these listeners on both buses (the
        // same pattern Twilight Forest itself uses) so server ticks / player logins actually fire.
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.LimitedMapArrival.INSTANCE);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.LimitedMapArrival.INSTANCE);
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.LimitedMapMagicMapFix.INSTANCE);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.LimitedMapMagicMapFix.INSTANCE);
        // Final Boss Spawner: places the spawner once in the Final Castle purple force-field gazebo
        // when a player is in the Twilight Forest dimension; the spawner tile entity then spawns
        // the boss when approached.
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.FinalBossPlaceholder.INSTANCE);
        // High-version-inspired Naga skills (charge/gaze/regeneration/angry charge): Forge LivingHurtEvent / LivingUpdateEvent listeners.
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.NagaSkillHandler.INSTANCE);
        // LIMITED_MAP: align TF's structure-protection aura with the feature actually placed by the preset layout.
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.PresetStructureProtection.INSTANCE);
        // All world variants: backfill any remaining caves/ravines in Naga Courtyard chunks on load (also repairs existing saves).
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.NagaCourtyardCaveCleaner.INSTANCE);
        // Config-gated temporary home override so player attacks can damage the Naga from anywhere when enabled.
        MinecraftForge.EVENT_BUS.register(danrp408.twilight_world_variations.world.NagaAnywhereDamageHandler.INSTANCE);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.NagaAnywhereDamageHandler.INSTANCE);
        cpw.mods.fml.common.FMLCommonHandler.instance().bus()
                .register(danrp408.twilight_world_variations.world.FinalBossPlaceholder.INSTANCE);
        // Client only: aurora ribbons circling the World Tree (visual effect, no blocks).
        if (cpw.mods.fml.common.FMLCommonHandler.instance().getSide().isClient()) {
            MinecraftForge.EVENT_BUS.register(new danrp408.twilight_world_variations.client.WorldTreeAuroraRenderer());
            MinecraftForge.EVENT_BUS.register(new danrp408.twilight_world_variations.client.SpookyForestFogHandler());
            danrp408.twilight_world_variations.client.ClientRenderers.register();
            // HUD-only notice above the hotbar (shield broken + countdown); listens to render + client tick.
            danrp408.twilight_world_variations.client.NagaShieldHudHandler nagaShieldHud =
                    new danrp408.twilight_world_variations.client.NagaShieldHudHandler();
            MinecraftForge.EVENT_BUS.register(nagaShieldHud);
            cpw.mods.fml.common.FMLCommonHandler.instance().bus().register(nagaShieldHud);
        }
        applyAuroraGlow();
        installCanopyGuards();
        LOGGER.info("[TwilightWorldVariations] init: world load listener registered");
    }

    /**
     * Wraps the canopy-tree generator of every Twilight Forest biome decorator with
     * {@link danrp408.twilight_world_variations.world.GuardedCanopyTreeGenerator} so that ordinary
     * Twilight Oaks are not planted inside (or immediately next to) the randomised lake, nor inside
     * preset Dark Forest cells. Installed once at init; the guard is a no-op for worlds whose chunk
     * manager is not the LIMITED_MAP preset manager (NORMAL / SKYLANDS).
     */
    private static void installCanopyGuards() {
        int wrapped = 0;
        try {
            java.lang.reflect.Field canopyField = twilightforest.biomes.TFBiomeDecorator.class
                    .getDeclaredField("canopyTreeGen");
            canopyField.setAccessible(true);
            for (net.minecraft.world.biome.BiomeGenBase biome : net.minecraft.world.biome.BiomeGenBase.getBiomeGenArray()) {
                if (biome == null || !(biome.theBiomeDecorator instanceof twilightforest.biomes.TFBiomeDecorator)) {
                    continue;
                }
                Object current = canopyField.get(biome.theBiomeDecorator);
                if (!(current instanceof twilightforest.world.TFGenCanopyTree)
                        || current instanceof danrp408.twilight_world_variations.world.GuardedCanopyTreeGenerator) {
                    continue;
                }
                canopyField.set(biome.theBiomeDecorator,
                        new danrp408.twilight_world_variations.world.GuardedCanopyTreeGenerator(
                                (twilightforest.world.TFGenCanopyTree) current));
                wrapped++;
            }
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Could not install the Twilight Oak canopy guard: {}",
                    t.toString());
            return;
        }
        LOGGER.info("[TwilightWorldVariations] Twilight Oak canopy guard installed on {} biome decorators", wrapped);
        // Also guard the alternate canopy generator (giant canopy mushrooms) in SKYLANDS: no canopy
        // tree/mushroom is allowed to straddle the island rim where the trimming would cut it apart.
        int alternateWrapped = 0;
        try {
            java.lang.reflect.Field alternateField = twilightforest.biomes.TFBiomeDecorator.class
                    .getDeclaredField("alternateCanopyGen");
            alternateField.setAccessible(true);
            for (net.minecraft.world.biome.BiomeGenBase biome : net.minecraft.world.biome.BiomeGenBase.getBiomeGenArray()) {
                if (biome == null || !(biome.theBiomeDecorator instanceof twilightforest.biomes.TFBiomeDecorator)) {
                    continue;
                }
                Object current = alternateField.get(biome.theBiomeDecorator);
                if (!(current instanceof twilightforest.world.TFTreeGenerator)
                        || current instanceof danrp408.twilight_world_variations.world.GuardedAlternateCanopyGenerator) {
                    continue;
                }
                alternateField.set(biome.theBiomeDecorator,
                        new danrp408.twilight_world_variations.world.GuardedAlternateCanopyGenerator(
                                (twilightforest.world.TFTreeGenerator) current));
                alternateWrapped++;
            }
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Could not install the alternate canopy guard: {}", t.toString());
        }
        LOGGER.info("[TwilightWorldVariations] Alternate canopy guard installed on {} biome decorators", alternateWrapped);
    }

    /** Light level 11 (out of 15), enough to show the aurora colours even without sky light. */
    private static final float AURORA_LIGHT_LEVEL = 0.734F;

    /**
     * Makes Twilight Forest's aurora blocks (brick, pillar, slab) emit light.
     *
     * <p>Twilight Forest colours aurora blocks with a position-dependent multiplier and never
     * makes them luminous. Some columns get a very dark multiplier and every column becomes pure
     * black wherever sky light is absent (night, shadow, interior recesses). Giving the blocks a
     * light level keeps the aurora colours visible at those positions in new worlds.</p>
     */
    private static void applyAuroraGlow() {
        try {
            twilightforest.block.TFBlocks.auroraBlock.setLightLevel(AURORA_LIGHT_LEVEL);
            twilightforest.block.TFBlocks.auroraPillar.setLightLevel(AURORA_LIGHT_LEVEL);
            twilightforest.block.TFBlocks.auroraSlab.setLightLevel(AURORA_LIGHT_LEVEL);
            LOGGER.info("[TwilightWorldVariations] Aurora blocks now emit light (level {})",
                    (int) (15.0F * AURORA_LIGHT_LEVEL));
        } catch (Throwable t) {
            LOGGER.warn("[TwilightWorldVariations] Could not apply the aurora block glow: {}", t.toString());
        }
    }

    @EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new CommandTwilightVariations());
        VariationProviderSwitcher.reset();
    }

    @EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        VariationProviderSwitcher.reset();
    }
}
