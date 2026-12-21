package danrp408.twilight_world_variations.client;

/**
 * Client-only renderer registration, kept in its own class so the common mod class never resolves
 * client renderer types on a dedicated server.
 */
public final class ClientRenderers {
    private ClientRenderers() {
    }

    public static void register() {
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                danrp408.twilight_world_variations.entity.EntityFinalBoss.class,
                new danrp408.twilight_world_variations.client.renderer.RenderFinalBoss());
        cpw.mods.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
                danrp408.twilight_world_variations.entity.EntityTFRisingZombie.class,
                new danrp408.twilight_world_variations.client.renderer.RenderTFRisingZombie());
    }
}
