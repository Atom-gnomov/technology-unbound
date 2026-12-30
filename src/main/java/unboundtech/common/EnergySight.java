package unboundtech.common;

import ic2.api.energy.EnergyNet;
import ic2.api.energy.NodeStats;
import ic2.api.energy.tile.IEnergySink;
import ic2.api.energy.tile.IEnergySource;
import ic2.api.energy.tile.IEnergyTile;
import io.netty.buffer.ByteBuf;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import thaumcraft.api.IGoggles;
import unboundtech.common.tiles.TileMachine;

/**
 * Очки откровений и ток (machine_feedback §6.2). Энергосеть IC2 живёт только на
 * сервере, поэтому клиент спрашивает про блок под прицелом, а сервер отвечает.
 */
public final class EnergySight {

    /** Дальше этого очки ток не читают. */
    public static final double REACH = 8.0;

    private static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel("unboundtech_eu");

    private EnergySight() {
    }

    public static void register() {
        NET.registerMessage(OnAsk.class, Ask.class, 0, Side.SERVER);
        NET.registerMessage(OnReading.class, Reading.class, 1, Side.CLIENT);
    }

    /** Клиент: что с током у этого блока? */
    public static void ask(BlockPos pos) {
        NET.sendToServer(new Ask(pos));
    }

    /** Очки или шлем с очками на голове. */
    public static boolean goggles(EntityPlayer player) {
        ItemStack head = player.getItemStackFromSlot(EntityEquipmentSlot.HEAD);
        return head.getItem() instanceof IGoggles
                ? ((IGoggles) head.getItem()).showIngamePopups(head, player)
                : unboundtech.common.crafting.GogglesInside.has(head);
    }

    private static Reading read(World world, BlockPos pos) {
        Reading reading = new Reading();
        reading.pos = pos;
        IEnergyTile node = EnergyNet.instance.getTile(world, pos);
        if (node != null) {
            reading.wired = true;
            reading.takes = node instanceof IEnergySink ? ((IEnergySink) node).getSinkTier() : -1;
            reading.gives = node instanceof IEnergySource ? ((IEnergySource) node).getSourceTier() : -1;
            NodeStats stats = EnergyNet.instance.getNodeStats(node);
            if (stats != null) {
                reading.in = (float) stats.getEnergyIn();
                reading.out = (float) stats.getEnergyOut();
            }
        }
        TileEntity tile = world.getTileEntity(pos);
        if (tile instanceof TileMachine) {
            TileMachine machine = (TileMachine) tile;
            reading.capacity = machine.energyCapacity();
            reading.stored = machine.energyStored();
            reading.spirits = machine.spirits();
        }
        return reading;
    }

    public static final class Ask implements IMessage {
        private BlockPos pos = BlockPos.ORIGIN;

        public Ask() {
        }

        private Ask(BlockPos pos) {
            this.pos = pos;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.pos = BlockPos.fromLong(buf.readLong());
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(this.pos.toLong());
        }
    }

    /** Показания одного блока; у чужих машин запас неизвестен, и вместимость у них 0. */
    public static final class Reading implements IMessage {
        public BlockPos pos = BlockPos.ORIGIN;
        public boolean wired;
        public int takes = -1;
        public int gives = -1;
        public float in;
        public float out;
        public int stored;
        public int capacity;
        public int spirits;

        @Override
        public void fromBytes(ByteBuf buf) {
            this.pos = BlockPos.fromLong(buf.readLong());
            this.wired = buf.readBoolean();
            this.takes = buf.readInt();
            this.gives = buf.readInt();
            this.in = buf.readFloat();
            this.out = buf.readFloat();
            this.stored = buf.readInt();
            this.capacity = buf.readInt();
            this.spirits = buf.readByte();
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeLong(this.pos.toLong());
            buf.writeBoolean(this.wired);
            buf.writeInt(this.takes);
            buf.writeInt(this.gives);
            buf.writeFloat(this.in);
            buf.writeFloat(this.out);
            buf.writeInt(this.stored);
            buf.writeInt(this.capacity);
            buf.writeByte(this.spirits);
        }
    }

    public static final class OnAsk implements IMessageHandler<Ask, IMessage> {
        @Override
        public IMessage onMessage(Ask message, MessageContext context) {
            EntityPlayerMP player = context.getServerHandler().player;
            player.getServerWorld().addScheduledTask(() -> {
                // Позиция пришла от клиента: чужой чанк по ней не поднимаем.
                if (player.getDistanceSqToCenter(message.pos) <= (REACH + 2.0) * (REACH + 2.0)
                        && player.world.isBlockLoaded(message.pos) && goggles(player)) {
                    NET.sendTo(read(player.world, message.pos), player);
                }
            });
            return null;
        }
    }

    public static final class OnReading implements IMessageHandler<Reading, IMessage> {
        @Override
        public IMessage onMessage(Reading message, MessageContext context) {
            unboundtech.client.EnergyGlass.accept(message);
            return null;
        }
    }
}
