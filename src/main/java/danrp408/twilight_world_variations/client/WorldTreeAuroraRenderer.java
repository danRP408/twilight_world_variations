package danrp408.twilight_world_variations.client;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityClientPlayerMP;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import twilightforest.TwilightForestMod;
import danrp408.twilight_world_variations.config.ModConfig;
import danrp408.twilight_world_variations.config.WorldVariation;
import danrp408.twilight_world_variations.world.WorldTreeGenerator;

/**
 * Client-side aurora curtains circling the World Tree in LIMITED_MAP worlds.
 *
 * <p>Inspired by the node-strip aurora of OreCruncher's BetterRain / Dynamic Surroundings
 * ({@code client/aurora/AuroraRenderer.java} and {@code Node.java}, MIT licence): each aurora band
 * is a vertical strip built from many nodes along a curve, fading from a base alpha at its bottom
 * edge to fully transparent at its top edge. This renderer is our own 1.7.10 implementation using
 * the Tessellator: seven bands orbit the World Tree (base radius {@code aurora.ringRadius}, default
 * 24 blocks for the innermost ribbon, each further ribbon 6.5 blocks further out; height around
 * Y=176-252) with multi-frequency radius and height modulation so the ribbons are wavy and lobed
 * rather than circles, thicken/thin along their length, and drift slowly over time. The visible
 * distance is {@code aurora.visibleRange} (default 320 blocks; full strength within about 31% of
 * it, then fading out). The leaves of the tree correctly occlude bands behind them because the
 * depth test stays enabled (depth writes are off).</p>
 */
@SideOnly(Side.CLIENT)
public final class WorldTreeAuroraRenderer {
    private static final int STEPS = 144;
    private static final int BANDS = 7;
    /** Base colours (r, g, b) of the seven ribbons from the inside out. */
    private static final float[][] COLOURS = {
            { 0.30F, 1.00F, 0.72F },
            { 0.25F, 0.88F, 0.95F },
            { 0.42F, 0.72F, 1.00F },
            { 0.58F, 0.55F, 1.00F },
            { 0.82F, 0.52F, 1.00F },
            { 1.00F, 0.82F, 0.48F },
            { 0.45F, 1.00F, 0.80F },
    };

    @SubscribeEvent
    public void onRenderWorldLast(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.theWorld == null || mc.thePlayer == null) {
            return;
        }
        if (!shouldRender(mc.theWorld)) {
            return;
        }
        EntityClientPlayerMP player = mc.thePlayer;
        float partial = event.partialTicks;
        double px = player.lastTickPosX + (player.posX - player.lastTickPosX) * partial;
        double py = player.lastTickPosY + (player.posY - player.lastTickPosY) * partial;
        double pz = player.lastTickPosZ + (player.posZ - player.lastTickPosZ) * partial;
        double dx = WorldTreeGenerator.getCentreX() + 0.5D - px;
        double dz = WorldTreeGenerator.getCentreZ() + 0.5D - pz;
        double distance = Math.sqrt(dx * dx + dz * dz);
        int visibleRange = Math.max(32, Math.min(1024, ModConfig.auroraVisibleRange));
        int ringRadius = Math.max(4, Math.min(512, ModConfig.auroraRingRadius));
        if (distance > (double) visibleRange) {
            return;
        }
        double fullDistance = visibleRange * 0.3125D; // 100 blocks at the default range of 320
        float distanceFade = (float) Math.max(0.15D,
                Math.min(1.0D, (visibleRange - distance) / Math.max(1.0D, visibleRange - fullDistance)));
        double time = (System.nanoTime() / 1000000000.0D) % 4000.0D;

        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDepthMask(false);
        GL11.glShadeModel(GL11.GL_SMOOTH);
        GL11.glTranslated(dx, -py, dz);
        try {
            Tessellator tess = Tessellator.instance;
            for (int band = 0; band < BANDS; band++) {
                drawBand(tess, band, time, distanceFade, ringRadius);
            }
        } finally {
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glEnable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glShadeModel(GL11.GL_FLAT);
            GL11.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
            GL11.glPopMatrix();
        }
    }

    private static boolean shouldRender(World world) {
        if (world.provider == null || world.provider.dimensionId != TwilightForestMod.dimensionID) {
            return false;
        }
        return ModConfig.variation == WorldVariation.LIMITED_MAP && ModConfig.worldTreeEnabled;
    }

    /**
     * Draws one ribbon: two radius values per node (inner and outer edge) give it a variable
     * width; its centre line is radius(theta) and base height(theta), both built from several sine
     * harmonics plus a slow time drift. Each node's bottom vertex carries the base colour/alpha and
     * the top vertex fades to alpha 0, like the front face of BetterRain's aurora strips.
     */
    private static void drawBand(Tessellator tess, int band, double time, float distanceFade, double baseRingRadius) {
        float[] c = COLOURS[band % COLOURS.length];
        double phase = band * 1.7D + 0.6D;
        double r0 = baseRingRadius + band * 6.5D;
        float baseAlpha = (0.30F + 0.06F * (float) Math.sin(band * 2.3D)) * distanceFade;

        double[] outerR = new double[STEPS + 1];
        double[] innerR = new double[STEPS + 1];
        double[] yBase = new double[STEPS + 1];
        double[] yTop = new double[STEPS + 1];
        double[] alpha = new double[STEPS + 1];
        for (int i = 0; i <= STEPS; i++) {
            double theta = (double) i / (double) STEPS * Math.PI * 2.0D;
            double r = r0 * (1.0D + 0.30D * Math.sin(2.0D * theta + phase + 0.13D * time)
                    + 0.15D * Math.sin(3.0D * theta - 0.7D * band + 0.21D * time)
                    + 0.08D * Math.sin(5.0D * theta + phase * 2.0D + 0.30D * time))
                    + 2.5D * Math.sin(7.0D * theta + phase + 0.5D * time);
            double halfWidth = 1.4D + 0.9D * Math.sin(4.0D * theta + phase + 0.23D * time);
            outerR[i] = r + halfWidth;
            innerR[i] = Math.max(4.0D, r - halfWidth);

            double yb = 176.0D + band * 3.0D
                    + 16.0D * Math.sin(2.0D * theta + phase * 1.3D + 0.11D * time)
                    + 9.0D * Math.sin(3.0D * theta + band + 0.19D * time)
                    + 4.0D * Math.sin(5.0D * theta - phase + 0.31D * time)
                    + 2.5D * Math.sin(9.0D * theta + 0.43D * time);
            double h = 36.0D + 12.0D * Math.sin(3.0D * theta + phase + 0.17D * time)
                    + 7.0D * Math.sin(7.0D * theta - phase + 0.37D * time)
                    + 4.0D * Math.sin(2.0D * theta + phase);
            yBase[i] = yb;
            yTop[i] = Math.min(252.0D, Math.max(yb + 6.0D, yb + h));

            double pulse = 0.55D + 0.45D * Math.sin(2.0D * theta + phase * 0.7D + 0.35D * time + band);
            alpha[i] = Math.max(0.0D, Math.min(1.0D, baseAlpha * pulse));
        }

        for (int side = 0; side < 2; side++) {
            double[] rr = side == 0 ? outerR : innerR;
            float sideAlpha = side == 0 ? 1.0F : 0.72F;
            tess.startDrawingQuads();
            for (int i = 0; i < STEPS; i++) {
                double t0 = (double) i / (double) STEPS * Math.PI * 2.0D;
                double t1 = (double) (i + 1) / (double) STEPS * Math.PI * 2.0D;
                double x0 = Math.cos(t0) * rr[i];
                double z0 = Math.sin(t0) * rr[i];
                double x1 = Math.cos(t1) * rr[i + 1];
                double z1 = Math.sin(t1) * rr[i + 1];
                float a0 = (float) alpha[i] * sideAlpha;
                float a1 = (float) alpha[i + 1] * sideAlpha;
                if (a0 <= 0.002F && a1 <= 0.002F) {
                    continue;
                }
                // Bottom vertices carry the base colour and alpha, top vertices fade to zero.
                tess.setColorRGBA_F(c[0], c[1], c[2], a0);
                tess.addVertex(x0, yBase[i], z0);
                tess.setColorRGBA_F(c[0], c[1], c[2], a1);
                tess.addVertex(x1, yBase[i + 1], z1);
                tess.setColorRGBA_F(c[0], c[1], c[2], 0.0F);
                tess.addVertex(x1, yTop[i + 1], z1);
                tess.addVertex(x0, yTop[i], z0);
            }
            tess.draw();
        }
    }
}
