package danrp408.twilight_world_variations.client.renderer;

import org.lwjgl.opengl.GL11;

import net.minecraft.client.model.ModelZombie;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import danrp408.twilight_world_variations.entity.EntityTFRisingZombie;

/**
 * G2 Rising Zombie renderer: vanilla zombie model/texture with the
 * high-version rise animation (80 ticks rising + 50 ticks settling, legs
 * hidden until tick 40, shadow growing with the rise).
 */
public class RenderTFRisingZombie extends RenderBiped {
    private static final ResourceLocation ZOMBIE_TEXTURE =
            new ResourceLocation("textures/entity/zombie/zombie.png");

    public RenderTFRisingZombie() {
        super(new ModelZombie(), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityLiving entity) {
        return ZOMBIE_TEXTURE;
    }

    @Override
    public void doRender(EntityLiving entity, double x, double y, double z, float yaw, float partialTicks) {
        if (entity instanceof EntityTFRisingZombie) {
            EntityTFRisingZombie zombie = (EntityTFRisingZombie) entity;
            float tick = getRenderTicks(zombie, partialTicks);
            boolean showLegs = tick > 40.0F;
            this.modelBipedMain.bipedLeftLeg.showModel = showLegs;
            this.modelBipedMain.bipedRightLeg.showModel = showLegs;
            this.shadowSize = 0.5F * (Math.min(130.0F, tick) / 130.0F);
        }
        super.doRender(entity, x, y, z, yaw, partialTicks);
    }

    /**
     * The high-version renderer applies the rise transform after the body yaw
     * rotation (super.setupRotations). In Forge 1.7.10 that exact point is
     * inside rotateCorpse, before RendererLivingEntity applies model scaling.
     */
    @Override
    protected void rotateCorpse(EntityLivingBase entity, float headYaw, float bodyYaw, float partialTicks) {
        super.rotateCorpse(entity, headYaw, bodyYaw, partialTicks);
        if (!(entity instanceof EntityTFRisingZombie)) {
            return;
        }
        float tick = getRenderTicks((EntityTFRisingZombie) entity, partialTicks);
        // High-version RisingZombieRenderer.setupRotations transforms.
        GL11.glTranslated(0.0D, -(80.0F - Math.min(80.0F, tick)) / 80.0D, 0.0D);
        GL11.glTranslated(0.0D, -(40.0F - Math.min(40.0F, Math.max(0.0F, tick - 80.0F))) / 40.0D, 0.0D);
        GL11.glTranslated(0.0D, 1.0D, 0.0D);
        GL11.glRotatef(120.0F * (80.0F - Math.min(80.0F, tick)) / 80.0F, 1.0F, 0.0F, 0.0F);
        GL11.glRotatef(-30.0F * (40.0F - Math.min(40.0F, Math.max(0.0F, tick - 80.0F))) / 40.0F,
                1.0F, 0.0F, 0.0F);
        GL11.glTranslated(0.0D, -1.0D, 0.0D);
    }

    private static float getRenderTicks(EntityTFRisingZombie zombie, float partialTicks) {
        float tick = zombie.getRisingTicks();
        // Interpolate one tick back for a smoother rise between 20 TPS updates.
        if (partialTicks > 0.0F && tick > 0.0F) {
            tick = Math.max(0.0F, tick - (1.0F - partialTicks));
        }
        return tick;
    }
}
