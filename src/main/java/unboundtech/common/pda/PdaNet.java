package unboundtech.common.pda;

import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import unboundtech.common.rift.RiftKind;

/** Разговор КПК с сервером: клиент просит местность, сервер шлёт её и список Разломов. */
public final class PdaNet {

    public static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel("unboundtech_pda");
    /** Точек карты на стороне плитки; ещё ряд слева и сверху идёт запасом под берега. */
    public static final int TILE = 32;
    public static final int ROW = TILE + 1;
    /** Больше плиток за раз просить незачем: столько помещается на экран прибора. */
    public static final int ASK_LIMIT = 81;

    private PdaNet() {
    }

    public static void register() {
        NET.registerMessage(OnAsk.class, Ask.class, 0, Side.SERVER);
        NET.registerMessage(OnSet.class, Set.class, 1, Side.SERVER);
        NET.registerMessage(OnTile.class, Tile.class, 2, Side.CLIENT);
        NET.registerMessage(OnSignals.class, Signals.class, 3, Side.CLIENT);
    }

    /** Нужна местность: пары координат плиток в этом масштабе. */
    public static final class Ask implements IMessage {
        int zoom;
        int[] at = {};

        public Ask() {
        }

        public Ask(int zoom, int[] at) {
            this.zoom = zoom;
            this.at = at;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.zoom = buf.readByte() == 1 ? 1 : 0;
            this.at = new int[Math.min(ASK_LIMIT, buf.readUnsignedByte()) * 2];
            for (int i = 0; i < this.at.length; i++) {
                this.at[i] = buf.readInt();
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.zoom);
            buf.writeByte(this.at.length / 2);
            for (int next : this.at) {
                buf.writeInt(next);
            }
        }
    }

    /** Игрок выбрал масштаб и цель. */
    public static final class Set implements IMessage {
        EnumHand hand = EnumHand.MAIN_HAND;
        int zoom;
        boolean led;
        BlockPos origin = BlockPos.ORIGIN;

        public Set() {
        }

        public Set(EnumHand hand, int zoom, @javax.annotation.Nullable BlockPos origin) {
            this.hand = hand;
            this.zoom = zoom;
            this.led = origin != null;
            this.origin = origin == null ? BlockPos.ORIGIN : origin;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.hand = buf.readBoolean() ? EnumHand.OFF_HAND : EnumHand.MAIN_HAND;
            this.zoom = buf.readByte() == 1 ? 1 : 0;
            this.led = buf.readBoolean();
            this.origin = BlockPos.fromLong(buf.readLong());
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeBoolean(this.hand == EnumHand.OFF_HAND);
            buf.writeByte(this.zoom);
            buf.writeBoolean(this.led);
            buf.writeLong(this.origin.toLong());
        }
    }

    /** Местность одной плитки: номера биомов по рядам. */
    public static final class Tile implements IMessage {
        public int zoom;
        public int x;
        public int z;
        public short[] biomes = new short[ROW * ROW];

        public Tile() {
        }

        Tile(int zoom, int x, int z, short[] biomes) {
            this.zoom = zoom;
            this.x = x;
            this.z = z;
            this.biomes = biomes;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.zoom = buf.readByte();
            this.x = buf.readInt();
            this.z = buf.readInt();
            int at = 0;
            while (at < this.biomes.length && buf.isReadable()) {   // подряд идущие одинаковые
                int run = buf.readUnsignedShort();
                short biome = buf.readShort();
                while (run-- > 0 && at < this.biomes.length) {
                    this.biomes[at++] = biome;
                }
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeByte(this.zoom);
            buf.writeInt(this.x);
            buf.writeInt(this.z);
            for (int from = 0; from < this.biomes.length; ) {
                int to = from;
                while (to < this.biomes.length && this.biomes[to] == this.biomes[from]) {
                    to++;
                }
                buf.writeShort(to - from);
                buf.writeShort(this.biomes[from]);
                from = to;
            }
        }
    }

    /** Разлом, каким его видит прибор. */
    public static final class Signal {
        public final BlockPos origin;
        public final BlockPos entrance;
        public final RiftKind kind;
        public final boolean small;
        public final boolean visited;
        public final boolean cleared;

        Signal(BlockPos origin, BlockPos entrance, RiftKind kind, boolean small, boolean visited,
               boolean cleared) {
            this.origin = origin;
            this.entrance = entrance;
            this.kind = kind;
            this.small = small;
            this.visited = visited;
            this.cleared = cleared;
        }
    }

    /** Все Разломы вокруг и сколько участков ещё осматривается. */
    public static final class Signals implements IMessage {
        public final List<Signal> all = new ArrayList<>();
        public int waiting;

        @Override
        public void fromBytes(ByteBuf buf) {
            this.waiting = buf.readUnsignedShort();
            for (int i = buf.readUnsignedShort(); i > 0; i--) {
                BlockPos origin = BlockPos.fromLong(buf.readLong());
                BlockPos entrance = BlockPos.fromLong(buf.readLong());
                int flags = buf.readByte();
                this.all.add(new Signal(origin, entrance, RiftKind.byIndex(flags & 7),
                        (flags & 8) != 0, (flags & 16) != 0, (flags & 32) != 0));
            }
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeShort(this.waiting);
            buf.writeShort(this.all.size());
            for (Signal next : this.all) {
                buf.writeLong(next.origin.toLong());
                buf.writeLong(next.entrance.toLong());
                buf.writeByte(next.kind.ordinal() | (next.small ? 8 : 0) | (next.visited ? 16 : 0)
                        | (next.cleared ? 32 : 0));
            }
        }
    }

    public static final class OnAsk implements IMessageHandler<Ask, IMessage> {
        @Override
        public IMessage onMessage(Ask message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> PdaService.ask(player, message));
            return null;
        }
    }

    public static final class OnSet implements IMessageHandler<Set, IMessage> {
        @Override
        public IMessage onMessage(Set message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> PdaService.set(player, message));
            return null;
        }
    }

    public static final class OnTile implements IMessageHandler<Tile, IMessage> {
        @Override
        public IMessage onMessage(Tile message, MessageContext ctx) {
            show(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void show(Tile message) {
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(
                    () -> unboundtech.client.pda.PdaData.put(message));
        }
    }

    public static final class OnSignals implements IMessageHandler<Signals, IMessage> {
        @Override
        public IMessage onMessage(Signals message, MessageContext ctx) {
            show(message);
            return null;
        }

        @SideOnly(Side.CLIENT)
        private static void show(Signals message) {
            net.minecraft.client.Minecraft.getMinecraft().addScheduledTask(
                    () -> unboundtech.client.pda.PdaData.put(message));
        }
    }
}
