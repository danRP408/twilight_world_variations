package danrp408.twilight_world_variations.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

/**
 * Server -> client HUD notice for the angry-charge shield break. Carries only the remaining
 * lockout ticks; the client draws the prompt and countdown in the action-bar area above the
 * hotbar. No chat message is ever sent.
 */
public class NagaShieldLockMessage implements IMessage {
    private int ticks;

    public NagaShieldLockMessage() {
    }

    public NagaShieldLockMessage(int ticks) {
        this.ticks = ticks;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.ticks = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.ticks);
    }

    /**
     * Plain (not @SideOnly) handler so the dedicated server can load/register it; it calls the
     * client-only HUD reflectively, and the method only runs on the physical client.
     */
    public static class Handler implements IMessageHandler<NagaShieldLockMessage, IMessage> {
        @Override
        public IMessage onMessage(NagaShieldLockMessage message, MessageContext ctx) {
            try {
                Class<?> hud = Class.forName("danrp408.twilight_world_variations.client.NagaShieldHudHandler");
                hud.getMethod("update", int.class).invoke(null, Integer.valueOf(message.ticks));
            } catch (Throwable ignored) {
            }
            return null;
        }
    }
}