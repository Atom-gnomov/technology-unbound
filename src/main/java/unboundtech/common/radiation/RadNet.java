package unboundtech.common.radiation;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/** Что клиенту надо знать о радиации: идёт ли гроза, где очаг и кто из мобов мечен. */
public final class RadNet {

    private static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel("unboundtech_rad");

    private RadNet() {
    }

    public static void register() {
        NET.registerMessage(OnMark.class, Mark.class, 0, Side.CLIENT);
        NET.registerMessage(OnStorm.class, Storm.class, 1, Side.CLIENT);
        NET.registerMessage(OnLand.class, Land.class, 2, Side.CLIENT);
    }

    static void mutated(Entity body) {
        NET.sendToAllTracking(new Mark(body.getEntityId()), body);
    }

    static void mutated(Entity body, EntityPlayerMP viewer) {
        NET.sendTo(new Mark(body.getEntityId()), viewer);
    }

    static void storm(WorldServer world, RadStorm storm) {
        BlockPos at = storm.focus();
        for (EntityPlayer player : world.playerEntities) {
            NET.sendTo(new Storm((int) storm.left(world), at != null && RadStorm.heard(player, at) ? at : null,
                    storm.waveLeft(), storm.rooted()), (EntityPlayerMP) player);
        }
    }

    static void wastes(EntityPlayerMP player, int left, BlockPos crater) {
        NET.sendTo(new Land(left, crater), player);
    }

    /** Игрок в Гниющих Пустошах: сколько мутантов до Щупальца и где Кратер. */
    public static final class Land implements IMessage {
        private int left;
        private BlockPos crater;

        public Land() {
        }

        private Land(int left, BlockPos crater) {
            this.left = left;
            this.crater = crater;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.left = buf.readUnsignedByte();
            this.crater = buf.readBoolean() ? BlockPos.fromLong(buf.readLong()) : null;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.left);
            buf.writeBoolean(this.crater != null);
            if (this.crater != null) {
                buf.writeLong(this.crater.toLong());
            }
        }
    }

    public static final class OnLand implements IMessageHandler<Land, IMessage> {
        @Override
        public IMessage onMessage(Land message, MessageContext ctx) {
            show(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void show(Land message) {
            Minecraft.getMinecraft().addScheduledTask(() ->
                    unboundtech.client.RadView.wastes(message.left, message.crater));
        }
    }

    public static final class Mark implements IMessage {
        private int id;

        public Mark() {
        }

        private Mark(int id) {
            this.id = id;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.id = buf.readInt();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(this.id);
        }
    }

    public static final class Storm implements IMessage {
        private int left;
        private BlockPos focus;
        private int wave;
        private boolean rooted;

        public Storm() {
        }

        private Storm(int left, BlockPos focus, int wave, boolean rooted) {
            this.left = left;
            this.focus = focus;
            this.wave = wave;
            this.rooted = rooted;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.left = buf.readInt();
            this.wave = buf.readUnsignedByte();
            this.rooted = buf.readBoolean();
            this.focus = buf.readBoolean() ? BlockPos.fromLong(buf.readLong()) : null;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(this.left);
            buf.writeByte(this.wave);
            buf.writeBoolean(this.rooted);
            buf.writeBoolean(this.focus != null);
            if (this.focus != null) {
                buf.writeLong(this.focus.toLong());
            }
        }
    }

    public static final class OnMark implements IMessageHandler<Mark, IMessage> {
        @Override
        public IMessage onMessage(Mark message, MessageContext ctx) {
            show(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void show(Mark message) {
            Minecraft.getMinecraft().addScheduledTask(() -> unboundtech.client.RadView.mark(message.id));
        }
    }

    public static final class OnStorm implements IMessageHandler<Storm, IMessage> {
        @Override
        public IMessage onMessage(Storm message, MessageContext ctx) {
            show(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void show(Storm message) {
            Minecraft.getMinecraft().addScheduledTask(() ->
                    unboundtech.client.RadView.storm(message.left, message.focus, message.wave,
                            message.rooted));
        }
    }
}
