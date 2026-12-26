package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.ThaumcraftApiHelper;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.IEssentiaTransport;
import unboundtech.common.blocks.BlockEssentiaConduit;
import unboundtech.common.gui.AspectIds;

/**
 * Шинный Узел (`05_objects/bus_node.md`): держит по глотку каждого смысла
 * и отправляет их по одной нити, не давая перепутаться, — за плату током.
 *
 * Устройство (§4):
 *  - до 5 сторон под трубы, один канал на трубу, буфер 8 единиц на канал;
 *  - направление читается по ТЯГЕ соседей, как у труб ТК (правильный
 *    прецедент §4.1): рядом источник — тянем, рядом потребитель — отдаём;
 *  - линия — кабели ({@link BlockEssentiaConduit}); пропускная способность
 *    линии = минимальный тир кабеля на пути; каналов меньше, чем труб —
 *    лишние стороны не обслуживаются (🔴 в статусе);
 *  - перекачка — 20 EU за доставленную единицу, платит отправитель;
 *  - порядок обслуживания строго алфавитный по тегу аспекта (§4.2).
 */
public class TileBusNode extends TileMachine
        implements ITickable, IEssentiaTransport {

    /** §5: буфер 4 000 EU, вход LV. */
    public static final double CAPACITY = 4_000.0;
    private static final int TIER = 1;
    /** §5: 20 EU за перекачанную единицу. */
    public static final int EU_PER_UNIT = 20;
    /** §5: буфер 8 единиц на канал. */
    public static final int CHANNEL_BUFFER = 8;
    /** §4: обслуживание раз в 10 тиков. */
    public static final int SERVICE_TICKS = 10;
    /** §5: до 5 сторон под трубы. */
    public static final int MAX_PIPE_SIDES = 5;

    private static final int SUCTION = 128;
    private static final int NETWORK_REFRESH_TICKS = 100;
    private static final int NETWORK_LIMIT = 512;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    /** Поканальные буферы: индекс — сторона света. */
    private final Aspect[] bufAspect = new Aspect[6];
    private final int[] bufAmount = new int[6];

    private int counter;
    private int pipeCount;
    private int lineChannels;
    private List<BlockPos> endpoints = new ArrayList<>();
    private int networkAge = NETWORK_REFRESH_TICKS;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.counter++;
        this.networkAge++;
        if (this.counter % SERVICE_TICKS != 0) {
            return;
        }
        if (this.networkAge >= NETWORK_REFRESH_TICKS) {
            this.refreshNetwork();
        }
        EnumFacing[] served = this.servedSides();
        for (EnumFacing side : served) {
            this.pullFrom(side);
        }
        for (EnumFacing side : served) {
            this.deliverFrom(side);
        }
    }

    /**
     * Стороны с трубами, по алфавиту имён сторон — детерминизм §4.2;
     * обслуживаются первые {@code lineChannels} (и не больше пяти).
     */
    private EnumFacing[] servedSides() {
        List<EnumFacing> pipes = new ArrayList<>();
        for (EnumFacing side : EnumFacing.VALUES) {
            if (this.isPipe(side)) {
                pipes.add(side);
            }
        }
        pipes.sort(java.util.Comparator.comparing(EnumFacing::getName));
        this.pipeCount = pipes.size();
        int cap = Math.min(MAX_PIPE_SIDES, this.lineChannels);
        if (pipes.size() > cap) {
            pipes = pipes.subList(0, Math.max(0, cap));
        }
        return pipes.toArray(new EnumFacing[0]);
    }

    /** Труба — сосед-транспорт, не принадлежащий самой шине. */
    private boolean isPipe(EnumFacing side) {
        BlockPos at = this.pos.offset(side);
        if (BlockEssentiaConduit.joins(this.world, at)) {
            return false;
        }
        TileEntity te = this.world.getTileEntity(at);
        return te instanceof IEssentiaTransport;
    }

    /** ВХОД: забираем из трубы в буфер стороны — если шине это нужно. */
    private void pullFrom(EnumFacing side) {
        if (this.bufAmount[side.getIndex()] >= CHANNEL_BUFFER) {
            return;
        }
        TileEntity te = ThaumcraftApiHelper.getConnectableTile(this.world,
                this.pos.getX(), this.pos.getY(), this.pos.getZ(), side);
        if (!(te instanceof IEssentiaTransport)) {
            return;
        }
        IEssentiaTransport transport = (IEssentiaTransport) te;
        EnumFacing remote = side.getOpposite();
        if (!transport.canOutputTo(remote) || transport.getEssentiaAmount(remote) <= 0) {
            return;
        }
        Aspect offered = transport.getEssentiaType(remote);
        if (offered == null) {
            return;
        }
        int idx = side.getIndex();
        if (this.bufAspect[idx] != null && this.bufAspect[idx] != offered
                && this.bufAmount[idx] > 0) {
            return;   // канал занят другим аспектом
        }
        if (this.getSuctionAmount(side) <= transport.getSuctionAmount(remote)
                || this.getSuctionAmount(side) < transport.getMinimumSuction()) {
            return;
        }
        // Тянем только то, что шине есть куда девать — иначе узел
        // превращается в пылесос без выхлопа.
        if (!this.hasDemand(offered, side)) {
            return;
        }
        int taken = transport.takeEssentia(offered, 1, remote);
        if (taken > 0) {
            this.bufAspect[idx] = offered;
            this.bufAmount[idx] += taken;
            this.markDirty();
        }
    }

    /** ВЫХОД: буфер стороны → потребитель (локальный или через линию). */
    private void deliverFrom(EnumFacing side) {
        int idx = side.getIndex();
        Aspect aspect = this.bufAspect[idx];
        if (aspect == null || this.bufAmount[idx] <= 0) {
            return;
        }
        if (!this.sink.canUseEnergy(EU_PER_UNIT)) {
            return;   // §4: нет EU — перекачка встаёт, буферы сохраняются
        }
        if (this.pushLocal(aspect, side) || this.pushRemote(aspect)) {
            this.sink.useEnergy(EU_PER_UNIT);
            this.bufAmount[idx]--;
            if (this.bufAmount[idx] <= 0) {
                this.bufAspect[idx] = null;
            }
            this.markDirty();
        }
    }

    /** Потребитель на другой стороне ЭТОГО узла. */
    private boolean pushLocal(Aspect aspect, EnumFacing except) {
        for (EnumFacing side : EnumFacing.VALUES) {
            if (side == except || !this.isPipe(side)) {
                continue;
            }
            if (this.pushInto(aspect, side)) {
                return true;
            }
        }
        return false;
    }

    /** Потребитель на дальнем конце линии: чужой узел или накопитель. */
    private boolean pushRemote(Aspect aspect) {
        for (BlockPos at : this.endpoints) {
            TileEntity te = this.world.getTileEntity(at);
            if (te instanceof TileEssentiaVaultController) {
                if (((TileEssentiaVaultController) te).busInsert(aspect)) {
                    return true;
                }
            } else if (te instanceof TileBusNode && te != this) {
                if (((TileBusNode) te).acceptFromLine(aspect)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Линия просит пристроить единицу: отдаём своей трубе с тягой. */
    boolean acceptFromLine(Aspect aspect) {
        for (EnumFacing side : this.servedSides()) {
            if (this.pushInto(aspect, side)) {
                return true;
            }
        }
        return false;
    }

    private boolean pushInto(Aspect aspect, EnumFacing side) {
        TileEntity te = ThaumcraftApiHelper.getConnectableTile(this.world,
                this.pos.getX(), this.pos.getY(), this.pos.getZ(), side);
        if (!(te instanceof IEssentiaTransport)) {
            return false;
        }
        IEssentiaTransport transport = (IEssentiaTransport) te;
        EnumFacing remote = side.getOpposite();
        if (!transport.canInputFrom(remote)
                || transport.getSuctionAmount(remote) <= 0) {
            return false;   // направление решает тяга соседа (§4.1)
        }
        Aspect wanted = transport.getSuctionType(remote);
        if (wanted != null && wanted != aspect) {
            return false;
        }
        return transport.addEssentia(aspect, 1, remote) > 0;
    }

    /** Есть ли на шине спрос на аспект (не считая стороны-источника). */
    private boolean hasDemand(Aspect aspect, EnumFacing origin) {
        for (EnumFacing side : EnumFacing.VALUES) {
            if (side != origin && this.isPipe(side)) {
                TileEntity te = this.world.getTileEntity(this.pos.offset(side));
                if (te instanceof IEssentiaTransport) {
                    IEssentiaTransport t = (IEssentiaTransport) te;
                    EnumFacing remote = side.getOpposite();
                    Aspect wanted = t.getSuctionType(remote);
                    if (t.canInputFrom(remote) && t.getSuctionAmount(remote) > 0
                            && (wanted == null || wanted == aspect)) {
                        return true;
                    }
                }
            }
        }
        for (BlockPos at : this.endpoints) {
            TileEntity te = this.world.getTileEntity(at);
            if (te instanceof TileEssentiaVaultController) {
                if (((TileEssentiaVaultController) te).busHasRoom(aspect)) {
                    return true;
                }
            } else if (te instanceof TileBusNode && te != this) {
                if (((TileBusNode) te).wantsFromLine(aspect)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Тянет ли какая-то из наших труб этот аспект. */
    boolean wantsFromLine(Aspect aspect) {
        for (EnumFacing side : this.servedSides()) {
            TileEntity te = this.world.getTileEntity(this.pos.offset(side));
            if (te instanceof IEssentiaTransport) {
                IEssentiaTransport t = (IEssentiaTransport) te;
                EnumFacing remote = side.getOpposite();
                Aspect wanted = t.getSuctionType(remote);
                if (t.canInputFrom(remote) && t.getSuctionAmount(remote) > 0
                        && (wanted == null || wanted == aspect)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Обход линии: BFS по кабелям от узла; конечные точки — чужие узлы и
     * контроллеры накопителей, пропускная способность — минимальный тир
     * кабеля на линии (§4 кабеля).
     */
    private void refreshNetwork() {
        this.networkAge = 0;
        this.endpoints = new ArrayList<>();
        this.lineChannels = 0;
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        int minChannels = Integer.MAX_VALUE;
        for (EnumFacing side : EnumFacing.VALUES) {
            BlockPos at = this.pos.offset(side);
            if (this.world.getBlockState(at).getBlock() instanceof BlockEssentiaConduit) {
                queue.add(at);
            }
        }
        while (!queue.isEmpty() && seen.size() < NETWORK_LIMIT) {
            BlockPos at = queue.poll();
            if (!seen.add(at)) {
                continue;
            }
            net.minecraft.block.Block block = this.world.getBlockState(at).getBlock();
            if (block instanceof BlockEssentiaConduit) {
                minChannels = Math.min(minChannels,
                        ((BlockEssentiaConduit) block).channels);
                for (EnumFacing side : EnumFacing.VALUES) {
                    BlockPos next = at.offset(side);
                    if (!seen.contains(next)
                            && BlockEssentiaConduit.joins(this.world, next)) {
                        queue.add(next);
                    }
                }
            } else if (!at.equals(this.pos)) {
                TileEntity te = this.world.getTileEntity(at);
                if (te instanceof TileBusNode
                        || te instanceof TileEssentiaVaultController) {
                    this.endpoints.add(at);
                }
            }
        }
        this.lineChannels = minChannels == Integer.MAX_VALUE ? 0 : minChannels;
    }

    /** Сосед-кабель поставлен/сломан — линию надо перечитать. */
    public void invalidateNetwork() {
        this.networkAge = NETWORK_REFRESH_TICKS;
    }

    // ================= IEssentiaTransport: сторона труб =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != null;
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return true;
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return true;
    }

    @Override
    public void setSuction(Aspect aspect, int amount) {
    }

    @Override
    public Aspect getSuctionType(EnumFacing face) {
        return null;
    }

    @Override
    public int getSuctionAmount(EnumFacing face) {
        return face != null && this.bufAmount[face.getIndex()] < CHANNEL_BUFFER
                ? SUCTION : 0;
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (face == null) {
            return 0;
        }
        int idx = face.getIndex();
        if (this.bufAspect[idx] != aspect || this.bufAmount[idx] <= 0) {
            return 0;
        }
        int taken = Math.min(amount, this.bufAmount[idx]);
        this.bufAmount[idx] -= taken;
        if (this.bufAmount[idx] <= 0) {
            this.bufAspect[idx] = null;
        }
        this.markDirty();
        return taken;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (face == null || aspect == null || amount <= 0) {
            return 0;
        }
        int idx = face.getIndex();
        if (this.bufAspect[idx] != null && this.bufAspect[idx] != aspect
                && this.bufAmount[idx] > 0) {
            return 0;
        }
        int accepted = Math.min(amount, CHANNEL_BUFFER - this.bufAmount[idx]);
        if (accepted <= 0) {
            return 0;
        }
        this.bufAspect[idx] = aspect;
        this.bufAmount[idx] += accepted;
        this.markDirty();
        return accepted;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return face == null ? null : this.bufAspect[face.getIndex()];
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        return face == null ? 0 : this.bufAmount[face.getIndex()];
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= экран =================

    /** Собственные поля: трубы, каналы, концы линии и тройки «вид, номер, запас» по сторонам. */
    public static final int OWN_PIPES = 0;
    public static final int OWN_CHANNELS = 1;
    public static final int OWN_ENDS = 2;
    public static final int OWN_SIDES = 3;

    /** Что стоит с этой стороны узла. */
    public static final int SIDE_EMPTY = 0;
    public static final int SIDE_PIPE = 1;
    public static final int SIDE_IDLE_PIPE = 2;
    public static final int SIDE_CABLE = 3;

    private static final int NO_CABLE = 1;
    private static final int NO_PIPES = 2;
    private static final int FEW_CHANNELS = 3;
    private static final int NO_ENDS = 4;
    private static final int NO_ENERGY = 5;

    /** Сколько труб узел обслужит на этой линии. */
    private int channels() {
        return Math.min(MAX_PIPE_SIDES, this.lineChannels);
    }

    private int state() {
        if (this.lineChannels <= 0) {
            return NO_CABLE;
        }
        if (this.pipeCount <= 0) {
            return NO_PIPES;
        }
        if (!this.sink.canUseEnergy(EU_PER_UNIT)) {
            return NO_ENERGY;
        }
        if (this.endpoints.isEmpty()) {
            return NO_ENDS;
        }
        return this.pipeCount > this.channels() ? FEW_CHANNELS : WORKING;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(OWN_SIDES + 18, this.sink.getEnergyStored(), this.state(), 0);
        f[F_OWN + OWN_PIPES] = this.pipeCount;
        f[F_OWN + OWN_CHANNELS] = this.channels();
        f[F_OWN + OWN_ENDS] = this.endpoints.size();
        List<EnumFacing> served = java.util.Arrays.asList(this.servedSides());
        for (EnumFacing side : EnumFacing.VALUES) {
            int at = F_OWN + OWN_SIDES + 3 * side.getIndex();
            f[at] = BlockEssentiaConduit.joins(this.world, this.pos.offset(side)) ? SIDE_CABLE
                    : !this.isPipe(side) ? SIDE_EMPTY
                    : served.contains(side) ? SIDE_PIPE : SIDE_IDLE_PIPE;
            f[at + 1] = AspectIds.of(this.bufAspect[side.getIndex()]);
            f[at + 2] = this.bufAmount[side.getIndex()];
        }
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NO_CABLE: return this.say(TextFormatting.RED, "no_cable");
            case NO_PIPES: return this.say(TextFormatting.AQUA, "no_pipes");
            case FEW_CHANNELS: return this.say(TextFormatting.RED, "few_channels",
                    f[F_OWN + OWN_PIPES], f[F_OWN + OWN_CHANNELS]);
            case NO_ENDS: return this.say(TextFormatting.RED, "no_ends");
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_UNIT);
            default: return this.say(TextFormatting.GREEN, "working",
                    f[F_OWN + OWN_PIPES], f[F_OWN + OWN_ENDS]);
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        this.writeState(tag);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.readState(tag);
    }

    // ================= NBT =================

    private void writeState(NBTTagCompound tag) {
        for (int i = 0; i < 6; i++) {
            tag.setString("UTBufA" + i,
                    this.bufAspect[i] == null ? "" : this.bufAspect[i].getTag());
            tag.setInteger("UTBufN" + i, this.bufAmount[i]);
        }
    }

    private void readState(NBTTagCompound tag) {
        for (int i = 0; i < 6; i++) {
            String key = tag.getString("UTBufA" + i);
            this.bufAspect[i] = key.isEmpty() ? null : Aspect.getAspect(key);
            this.bufAmount[i] = this.bufAspect[i] == null ? 0
                    : tag.getInteger("UTBufN" + i);
        }
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.readState(tag);
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.writeState(tag);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        this.sink.onLoad();
    }

    @Override
    public void invalidate() {
        this.sink.invalidate();
        super.invalidate();
    }

    @Override
    public void onChunkUnload() {
        this.sink.onChunkUnload();
        super.onChunkUnload();
    }
}
