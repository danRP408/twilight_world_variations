package danrp408.twilight_world_variations.client;

import org.lwjgl.opengl.GL11;

import net.minecraft.block.material.Material;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.client.event.EntityViewRenderEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import danrp408.twilight_world_variations.content.SpookyForestContent;
import twilightforest.world.WorldProviderTwilightForest;

/**
 * G2 Spooky Forest purple mist.
 *
 * <p>High-version TF sets {@code fog_color} = 0x827391 for the biome, makes
 * the sky/terrain fog planes twice as short in Spooky Forest and renders near
 * fog there. Forge 1.7.10 does not expose the fog start/end planes, so this
 * client handler uses the FogColors event for the purple color and switches
 * the canceled FogDensity event to exponential-squared fog with a strong
 * density while the camera is in the Spooky Forest biome.</p>
 */
public class SpookyForestFogHandler {
    private static final float FOG_R = 0x82 / 255.0F;
    private static final float FOG_G = 0x73 / 255.0F;
    private static final float FOG_B = 0x91 / 255.0F;
    /** Exponential-squared density; tuned for a thick purple mist at normal render distances. */
    private static final float SPOOKY_FOG_DENSITY = 0.032F;
    /** Spatial radius of the biome blend around the camera, in blocks. */
    private static final int SAMPLE_RADIUS_BLOCKS = 12;
    private static final int SAMPLE_STEP_BLOCKS = 4;
    private static final int SAMPLE_RANGE = 3;
    /** Temporal smoothing time constant for the fog fade in/out. */
    private static final double FADE_SECONDS = 0.45D;

    private float shownWeight = 0.0F;
    private float targetWeight = 0.0F;
    private long lastFrameNanos = 0L;
    private long lastSampleNanos = 0L;
    private int lastSampleX = Integer.MIN_VALUE;
    private int lastSampleZ = Integer.MIN_VALUE;
    private World lastWorld = null;

    @SubscribeEvent
    public void onFogColors(EntityViewRenderEvent.FogColors event) {
        if (!(event.entity instanceof EntityPlayer) || event.entity.worldObj == null) {
            return;
        }
        float weight = updateWeight(event);
        if (weight <= 0.0005F) {
            return;
        }
        if (event.block != null) {
            Material material = event.block.getMaterial();
            if (material == Material.water || material == Material.lava) {
                return;
            }
        }
        World world = event.entity.worldObj;
        float brightness = world.getSunBrightness((float) event.renderPartialTicks);
        brightness = Math.max(0.2F, Math.min(1.0F, brightness));
        // Same daylight-dependent channel scaling as high-version
        // TwilightForestRenderInfo#getBrightnessDependentFogColor.
        float spookyRed = FOG_R * (brightness * 0.94F + 0.06F);
        float spookyGreen = FOG_G * (brightness * 0.94F + 0.06F);
        float spookyBlue = FOG_B * (brightness * 0.91F + 0.09F);
        // Blend smoothly from the vanilla/biome fog color at the edge to the
        // purple spooky mist in the interior.
        event.red = event.red + (spookyRed - event.red) * weight;
        event.green = event.green + (spookyGreen - event.green) * weight;
        event.blue = event.blue + (spookyBlue - event.blue) * weight;
    }

    @SubscribeEvent
    public void onFogDensity(EntityViewRenderEvent.FogDensity event) {
        if (!(event.entity instanceof EntityPlayer) || event.entity.worldObj == null) {
            return;
        }
        float weight = updateWeight(event);
        if (weight <= 0.0005F) {
            return;
        }
        if (event.block != null) {
            Material material = event.block.getMaterial();
            if (material == Material.water || material == Material.lava) {
                return;
            }
        }
        // Cancel so EntityRenderer applies event.density instead of its
        // linear-distance default; set EXP2 here so density actually drives
        // the purple mist thickness. Other biomes re-enter the vanilla branch
        // on their next setupFog call and reset to linear fog.
        event.setCanceled(true);
        float smoothWeight = weight * weight * (3.0F - 2.0F * weight);
        event.density = SPOOKY_FOG_DENSITY * smoothWeight;
        GL11.glFogi(GL11.GL_FOG_MODE, GL11.GL_EXP2);
        GL11.glFogf(GL11.GL_FOG_DENSITY, event.density);
    }

    /**
     * Returns the displayed Spooky Forest weight (0..1), combining a spatial
     * biome blend around the camera with temporal smoothing, so walking over
     * the forest edge fades the purple fog in/out instead of switching it
     * abruptly.
     */
    private float updateWeight(EntityViewRenderEvent event) {
        World world = event.entity.worldObj;
        long now = System.nanoTime();
        if (SpookyForestContent.biome == null || world == null
                || !(world.provider instanceof WorldProviderTwilightForest)) {
            this.shownWeight = 0.0F;
            this.targetWeight = 0.0F;
            this.lastFrameNanos = 0L;
            this.lastWorld = null;
            return 0.0F;
        }
        int sampleX = MathHelper.floor_double(event.entity.posX);
        int sampleZ = MathHelper.floor_double(event.entity.posZ);
        if (world != this.lastWorld) {
            this.lastWorld = world;
            this.shownWeight = 0.0F;
            this.targetWeight = 0.0F;
            this.lastFrameNanos = 0L;
            this.lastSampleNanos = 0L;
            this.lastSampleX = Integer.MIN_VALUE;
            this.lastSampleZ = Integer.MIN_VALUE;
        }
        // Resample the spatial biome blend at most every 50 ms or when the
        // player has moved by a block.
        if (this.lastSampleNanos == 0L || now - this.lastSampleNanos > 50000000L
                || sampleX != this.lastSampleX || sampleZ != this.lastSampleZ) {
            this.lastSampleNanos = now;
            this.lastSampleX = sampleX;
            this.lastSampleZ = sampleZ;
            float weightSum = 0.0F;
            float total = 0.0F;
            for (int ox = -SAMPLE_RANGE; ox <= SAMPLE_RANGE; ox++) {
                for (int oz = -SAMPLE_RANGE; oz <= SAMPLE_RANGE; oz++) {
                    int w = (SAMPLE_RANGE + 1 - Math.abs(ox)) * (SAMPLE_RANGE + 1 - Math.abs(oz));
                    total += w;
                    int bx = sampleX + ox * SAMPLE_STEP_BLOCKS;
                    int bz = sampleZ + oz * SAMPLE_STEP_BLOCKS;
                    if (world.getBiomeGenForCoords(bx, bz) == SpookyForestContent.biome) {
                        weightSum += w;
                    }
                }
            }
            this.targetWeight = total > 0.0F ? weightSum / total : 0.0F;
            // Guard the core interior to exactly 1 even with sparse sampling.
            if (world.getBiomeGenForCoords(sampleX, sampleZ) == SpookyForestContent.biome
                    && world.getBiomeGenForCoords(sampleX + SAMPLE_RADIUS_BLOCKS, sampleZ) == SpookyForestContent.biome
                    && world.getBiomeGenForCoords(sampleX - SAMPLE_RADIUS_BLOCKS, sampleZ) == SpookyForestContent.biome
                    && world.getBiomeGenForCoords(sampleX, sampleZ + SAMPLE_RADIUS_BLOCKS) == SpookyForestContent.biome
                    && world.getBiomeGenForCoords(sampleX, sampleZ - SAMPLE_RADIUS_BLOCKS) == SpookyForestContent.biome) {
                this.targetWeight = 1.0F;
            }
        }
        if (this.lastFrameNanos == 0L) {
            // On the first frame entering a world start transparent and fade
            // in rather than popping the fog on.
            this.lastFrameNanos = now;
        } else {
            double dt = Math.min(0.25D, (now - this.lastFrameNanos) / 1000000000.0D);
            this.lastFrameNanos = now;
            if (dt > 0.0D) {
                float alpha = (float) (1.0D - Math.exp(-dt / FADE_SECONDS));
                this.shownWeight += (this.targetWeight - this.shownWeight) * alpha;
            }
        }
        if (this.targetWeight <= 0.0F && this.shownWeight < 0.002F) {
            this.shownWeight = 0.0F;
        } else if (this.targetWeight >= 1.0F && this.shownWeight > 0.998F) {
            this.shownWeight = 1.0F;
        }
        return this.shownWeight;
    }
}
