package danrp408.twilight_world_variations.client;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraftforge.client.event.RenderGameOverlayEvent;

/**
 * Client-side action-bar HUD notice shown above the hotbar when the Naga's angry charge breaks
 * the player's shield. Displays the prompt and remaining seconds; there is no chat message.
 * Text is written with Unicode escapes to stay independent of source encoding.
 */
@SideOnly(Side.CLIENT)
public final class NagaShieldHudHandler {
    private static int remainingTicks = 0;

    public static void update(int ticks) {
        remainingTicks = Math.max(0, ticks);
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.END && remainingTicks > 0) {
            remainingTicks--;
        }
    }

    @SubscribeEvent
    public void onRenderGameOverlayPost(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || remainingTicks <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.fontRenderer == null || mc.gameSettings == null || mc.gameSettings.hideGUI) {
            return;
        }
        int seconds = (remainingTicks + 19) / 20;
        String text = "\u76fe\u724c\u5df2\u7834\u635f\uff01\u65e0\u6cd5\u4f7f\u7528\u76fe\u724c: " + seconds + "\u79d2";
        int width = mc.fontRenderer.getStringWidth(text);
        int x = (event.resolution.getScaledWidth() - width) / 2;
        int y = event.resolution.getScaledHeight() - 59;
        GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_ENABLE_BIT);
        GL11.glEnable(GL11.GL_BLEND);
        mc.fontRenderer.drawStringWithShadow(text, x, y, 0xFF5555);
        GL11.glPopAttrib();
    }
}