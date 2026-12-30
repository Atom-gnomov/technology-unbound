package unboundtech.common.rift;

import ic2.api.event.LaserEvent;
import io.netty.buffer.ByteBuf;
import java.util.Collection;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.block.BlockPistonBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.world.BlockEvent;
import net.minecraftforge.event.world.ExplosionEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.ByteBufUtils;
import net.minecraftforge.fml.common.network.NetworkRegistry;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;
import net.minecraftforge.fml.common.network.simpleimpl.SimpleNetworkWrapper;
import net.minecraftforge.fml.relauncher.Side;
import unboundtech.config.UTConfig;

/**
 * Пока хозяин Разлома не побеждён, блоки Разлома не ломаются
 * (`docs/design/rift_seal.md`). Запечатано только то, что стоит по чертежу:
 * факел, могилу или камень, упавший с потолка, игрок уберёт как обычно.
 *
 * <p>Своя кладка отвечает на вопрос о твёрдости сама: так её не берут ни
 * Переносная дыра, ни широкая копка, которые о поломке не сообщают. Чужие блоки
 * (сундуки, полки, машины) держатся на событиях.
 */
public final class RiftSeal {

    /** За сколько блоков до Разлома клиент получает его чертёж. */
    private static final int NEAR = 24;
    private static final int PERIOD = 20;

    private static final SimpleNetworkWrapper NET =
            NetworkRegistry.INSTANCE.newSimpleChannel("unboundtech_seal");

    /** Какой Разлом клиент игрока уже знает; {@code null} значит, что рядом ничего нет. */
    private final Map<EntityPlayer, Rift> told = new WeakHashMap<>();

    /** Клиент: запечатанный Разлом рядом и его измерение. */
    @Nullable
    private static volatile Rift near;
    private static volatile int nearWorld;

    public static void register() {
        NET.registerMessage(OnSeal.class, Seal.class, 0, Side.CLIENT);
    }

    /** Держит ли этот блок непобеждённый хозяин. */
    public static boolean holds(World world, BlockPos pos, IBlockState state) {
        if (!UTConfig.riftSealed || world == null) {   // иные моды спрашивают твёрдость без мира
            return false;
        }
        for (Rift rift : around(world)) {
            if (!rift.cleared && rift.touches(pos.getX(), pos.getZ(), pos.getX(), pos.getZ())
                    && RiftBuilder.stands(rift, pos, state)) {
                return true;
            }
        }
        return false;
    }

    private static Collection<Rift> around(World world) {
        if (!world.isRemote) {
            return RiftMap.of(world).all();
        }
        Rift rift = near;
        return rift == null || nearWorld != world.provider.getDimension()
                ? Collections.<Rift>emptyList() : Collections.singletonList(rift);
    }

    private static boolean holds(World world, BlockPos pos) {
        return holds(world, pos, world.getBlockState(pos));
    }

    // ================= кто пробует сломать =================

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onBreak(BlockEvent.BreakEvent event) {
        if (!event.getPlayer().isCreative() && holds(event.getWorld(), event.getPos(), event.getState())) {
            event.setCanceled(true);
        }
    }

    /** Без этого клиент рисовал бы трещины на том, что не сломается. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDig(PlayerEvent.BreakSpeed event) {
        if (event.getPos().getY() >= 0
                && holds(event.getEntityPlayer().world, event.getPos(), event.getState())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void onHit(PlayerInteractEvent.LeftClickBlock event) {
        EntityPlayer player = event.getEntityPlayer();
        if (!event.getWorld().isRemote && !player.isCreative() && holds(event.getWorld(), event.getPos())) {
            player.sendStatusMessage(new TextComponentTranslation("unboundtech.message.rift.sealed"), true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onExplosion(ExplosionEvent.Detonate event) {
        World world = event.getWorld();
        event.getAffectedBlocks().removeIf(pos -> holds(world, pos));
    }

    /** Взрывы IC2 списка блоков не дают, поэтому гасим целиком всё, что до Разлома достаёт. */
    @SubscribeEvent
    public void onDynamite(ic2.api.event.ExplosionEvent event) {
        World world = event.getWorld();
        if (world.isRemote || !UTConfig.riftSealed) {
            return;
        }
        for (Rift rift : RiftMap.of(world).all()) {
            if (!rift.cleared && rift.within(event.pos.x, event.pos.y, event.pos.z, Math.max(event.power, 1.0))) {
                event.setCanceled(true);
                return;
            }
        }
    }

    /** Огонь сжёг бы полки, а о сгоревшем блоке игра никому не сообщает. */
    @SubscribeEvent
    public void onFire(BlockEvent.NeighborNotifyEvent event) {
        if (event.getState().getBlock() == Blocks.FIRE && !event.getWorld().isRemote
                && sealed(event.getWorld(), event.getPos())) {
            event.getWorld().setBlockToAir(event.getPos());
        }
    }

    /** Поршень сдвинул бы полку с её места, а на новом она уже не под печатью. */
    @SubscribeEvent
    public void onPlace(BlockEvent.PlaceEvent event) {
        if (event.getPlacedBlock().getBlock() instanceof BlockPistonBase && !event.getPlayer().isCreative()
                && sealed(event.getWorld(), event.getPos())) {
            event.setCanceled(true);
            event.getPlayer().sendStatusMessage(
                    new TextComponentTranslation("unboundtech.message.rift.sealed"), true);
        }
    }

    private static boolean sealed(World world, BlockPos pos) {
        if (UTConfig.riftSealed) {
            for (Rift rift : around(world)) {
                if (!rift.cleared && rift.inside(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)) {
                    return true;
                }
            }
        }
        return false;
    }

    @SubscribeEvent
    public void onLaser(LaserEvent.LaserHitsBlockEvent event) {
        EntityLivingBase owner = event.owner;
        if (!(owner instanceof EntityPlayer && ((EntityPlayer) owner).isCreative())
                && holds(event.getWorld(), event.pos)) {
            event.setCanceled(true);
        }
    }

    // ================= клиенту =================

    @SubscribeEvent
    public void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || event.player.world.isRemote
                || event.player.ticksExisted % PERIOD != 0 || !(event.player instanceof EntityPlayerMP)) {
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) event.player;
        if (player.connection == null) {
            return;
        }
        Rift rift = UTConfig.riftSealed ? beside(player) : null;
        if (!this.told.containsKey(player) || this.told.get(player) != rift) {
            this.told.put(player, rift);
            NET.sendTo(new Seal(rift, player.dimension), player);
        }
    }

    @Nullable
    private static Rift beside(EntityPlayer player) {
        int x = (int) Math.floor(player.posX);
        int z = (int) Math.floor(player.posZ);
        for (Rift rift : RiftMap.of(player.world).all()) {
            if (!rift.cleared && rift.touches(x - NEAR, z - NEAR, x + NEAR, z + NEAR)) {
                return rift;
            }
        }
        return null;
    }

    public static final class Seal implements IMessage {
        @Nullable
        private NBTTagCompound rift;
        private int world;

        public Seal() {
        }

        private Seal(@Nullable Rift rift, int world) {
            this.rift = rift == null ? null : rift.write();
            this.world = world;
        }

        @Override
        public void fromBytes(ByteBuf buf) {
            this.world = buf.readInt();
            this.rift = buf.readBoolean() ? ByteBufUtils.readTag(buf) : null;
        }

        @Override
        public void toBytes(ByteBuf buf) {
            buf.writeInt(this.world);
            buf.writeBoolean(this.rift != null);
            if (this.rift != null) {
                ByteBufUtils.writeTag(buf, this.rift);
            }
        }
    }

    public static final class OnSeal implements IMessageHandler<Seal, IMessage> {
        @Override
        public IMessage onMessage(Seal message, MessageContext context) {
            nearWorld = message.world;
            near = message.rift == null ? null : Rift.read(message.rift);
            return null;
        }
    }
}
