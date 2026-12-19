package danrp408.twilight_world_variations.network;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

import danrp408.twilight_world_variations.world.WorldTreeGenerator;

/**
 * Server -> client: actual block position of the generated World Tree centre, so the client-side
 * aurora ribbons orbit the real tree even when the generator had to pick a nearby site instead of
 * the preferred (8, 8) centre.
 */
public class MessageTreeCentre implements IMessage {
    public int centreX;
    public int centreZ;

    public MessageTreeCentre() {
    }

    public MessageTreeCentre(int centreX, int centreZ) {
        this.centreX = centreX;
        this.centreZ = centreZ;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        this.centreX = buf.readInt();
        this.centreZ = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(this.centreX);
        buf.writeInt(this.centreZ);
    }

    public static class Handler implements IMessageHandler<MessageTreeCentre, IMessage> {
        @Override
        public IMessage onMessage(MessageTreeCentre message, MessageContext ctx) {
            WorldTreeGenerator.setActiveCentre(message.centreX, message.centreZ);
            return null;
        }
    }
}
