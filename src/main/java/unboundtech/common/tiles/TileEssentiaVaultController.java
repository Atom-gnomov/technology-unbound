package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import java.util.Arrays;
import java.util.Comparator;
import net.minecraft.block.Block;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.blocks.BlockVaultCasing;
import unboundtech.common.blocks.BlockVaultGolemPort;
import unboundtech.common.gui.AspectIds;

/**
 * Контроллер Эссентиального Накопителя (`05_objects/essentia_vault.md`):
 * библиотека «многого понемногу» на конце шины — 27 плит, внутри тишина,
 * разгороженная на полки.
 *
 * Структура 3×3×3 (§4.1): 25 корпусов + контроллер в центре одной грани
 * (лицом наружу) + РОВНО один голем-порт на любой грани. Пределы §5:
 * 3 840 суммарно, но не более 960 одного аспекта. Питание — 1 EU/t за каждый
 * хранимый индекс (вид аспекта) плюс 20 EU за единицу на входе и выходе.
 * Без энергии встаёт целиком — «библиотека гаснет, стоит выдернуть
 * провод». Порядок выдачи — алфавитный (§4.3).
 */
public class TileEssentiaVaultController extends TileMachine
        implements ITickable, IAspectContainer, IEssentiaTransport {

    /** §5. */
    public static final double CAPACITY = 20_000.0;
    public static final int TIER = 1;
    public static final int TOTAL_CAP = 3_840;
    public static final int PER_ASPECT_CAP = 960;
    private static final int IN_PIPES = 64;
    public static final int EU_PER_UNIT = 20;
    private static final int STRUCTURE_CHECK_TICKS = 20;
    private static final int FILL_TICKS = 5;
    /**
     * Сильнее банки без ярлыка (32), слабее банки с ярлыком (64). И через
     * трубу, и по шине тяга одна: иначе узел у порта гонял бы запас по кругу.
     */
    public static final int SUCTION = 48;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private AspectList aspects = new AspectList();
    private boolean formed;
    private boolean powered;
    private BlockPos port;
    private int counter;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.counter++;
        if (this.counter % STRUCTURE_CHECK_TICKS == 0) {
            this.checkStructure();
        }
        // §5: 1 EU/t на каждый хранимый индекс. Не хватает — гаснет целиком.
        int upkeep = this.formed ? this.aspects.size() : 0;
        this.powered = upkeep == 0 || this.sink.canUseEnergy(upkeep);
        if (this.powered && upkeep > 0) {
            this.sink.useEnergy(upkeep);
        }
        if (this.counter % FILL_TICKS == 0 && this.operational()) {
            this.fillFrom(this.pos);
            if (this.port != null) {
                this.fillFrom(this.port);
            }
        }
        this.showWork(this.operational());
        this.syncStock();
    }

    /** Тянет по единице из каждой трубы у контроллера или порта, как Резервуар ТК. */
    private void fillFrom(BlockPos at) {
        for (EnumFacing side : EnumFacing.VALUES) {
            IEssentiaTransport from = EssentiaFlow.neighbour(this.world, at, side);
            EnumFacing remote = side.getOpposite();
            if (from == null || !EssentiaFlow.overpowers(this.getSuctionAmount(side), from, remote)) {
                continue;
            }
            for (Aspect aspect : EssentiaFlow.offered(from, remote)) {
                if (this.busHasRoom(aspect) && from.takeEssentia(aspect, 1, remote) > 0) {
                    this.busInsert(aspect);
                    break;
                }
            }
        }
    }

    /** Принимает и отдаёт только собранный и запитанный накопитель. */
    public boolean operational() {
        return this.formed && this.powered;
    }

    public boolean isFormed() {
        return this.formed;
    }

    /**
     * §4.1: куб 3×3×3 за спиной контроллера — 25 корпусов + ровно один
     * голем-порт; сам контроллер — центр ближней грани.
     */
    private void checkStructure() {
        EnumFacing facing = EnumFacing.NORTH;
        net.minecraft.block.state.IBlockState state = this.world.getBlockState(this.pos);
        if (state.getBlock() instanceof BlockMachineBase) {
            facing = state.getValue(BlockMachineBase.FACING);
        }
        BlockPos center = this.pos.offset(facing.getOpposite());
        // Часть куба в выгруженном чанке — судить рано, остаётся как было.
        if (!this.world.isAreaLoaded(center.add(-1, -1, -1), center.add(1, 1, 1))) {
            return;
        }
        this.port = null;
        int ports = 0;
        boolean ok = true;
        for (int dx = -1; dx <= 1 && ok; dx++) {
            for (int dy = -1; dy <= 1 && ok; dy++) {
                for (int dz = -1; dz <= 1 && ok; dz++) {
                    BlockPos at = center.add(dx, dy, dz);
                    if (at.equals(this.pos)) {
                        continue;
                    }
                    Block block = this.world.getBlockState(at).getBlock();
                    if (block instanceof BlockVaultGolemPort) {
                        ports++;
                        this.port = at;
                    } else if (!(block instanceof BlockVaultCasing)) {
                        ok = false;
                    }
                }
            }
        }
        boolean now = ok && ports == 1;
        if (now != this.formed) {
            this.formed = now;
            this.markDirty();
        }
    }

    public int tagAmount() {
        int total = 0;
        for (Aspect tag : this.aspects.getAspects()) {
            total += this.aspects.getAmount(tag);
        }
        return total;
    }

    /** Аспекты по алфавиту тегов (§4.3). */
    public Aspect[] sortedAspects() {
        // пустой AspectList ТК4 отдаёт {null}, а не пустой массив
        if (this.aspects.size() == 0) {
            return new Aspect[0];
        }
        Aspect[] list = this.aspects.getAspects();
        Arrays.sort(list, Comparator.comparing(Aspect::getTag));
        return list;
    }

    public Aspect firstAspect(int atLeast) {
        for (Aspect aspect : this.sortedAspects()) {
            if (this.aspects.getAmount(aspect) >= atLeast) {
                return aspect;
            }
        }
        return null;
    }

    // ================= шина =================

    /** §10: пробка по одному аспекту не вешает остальные. */
    public boolean busHasRoom(Aspect aspect) {
        return this.operational()
                && this.tagAmount() < TOTAL_CAP
                && this.aspects.getAmount(aspect) < PER_ASPECT_CAP
                && this.sink.canUseEnergy(EU_PER_UNIT);
    }

    /** Осталось место только для того, что уже едет по трубам: иначе оно их заперло бы. */
    boolean isNearlyFull(Aspect aspect) {
        return this.aspects.getAmount(aspect) >= PER_ASPECT_CAP - IN_PIPES
                || this.tagAmount() >= TOTAL_CAP - IN_PIPES;
    }

    /** Хватит ли тока на выдачу стольких единиц. */
    boolean canGive(int amount) {
        return this.operational() && this.sink.canUseEnergy(EU_PER_UNIT * amount);
    }

    /** Узел кладёт единицу; накопитель платит за приём (§5). */
    public boolean busInsert(Aspect aspect) {
        if (!this.busHasRoom(aspect)) {
            return false;
        }
        this.sink.useEnergy(EU_PER_UNIT);
        this.aspects.add(aspect, 1);
        this.stockChanged();
        return true;
    }

    // ================= IEssentiaTransport =================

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
        return this.operational() && this.tagAmount() < TOTAL_CAP ? SUCTION : 0;
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (!this.operational() || aspect == null || amount <= 0) {
            return 0;
        }
        int taken = Math.min(amount, this.aspects.getAmount(aspect));
        while (taken > 0 && !this.sink.canUseEnergy(EU_PER_UNIT * taken)) {
            taken--;   // §5: 20 EU за единицу и на выходе
        }
        if (taken <= 0) {
            return 0;
        }
        this.sink.useEnergy(EU_PER_UNIT * taken);
        this.aspects.remove(aspect, taken);
        this.stockChanged();
        return taken;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (!this.operational() || aspect == null || amount <= 0) {
            return 0;
        }
        int room = Math.min(TOTAL_CAP - this.tagAmount(),
                PER_ASPECT_CAP - this.aspects.getAmount(aspect));
        int accepted = Math.min(amount, Math.max(0, room));
        while (accepted > 0 && !this.sink.canUseEnergy(EU_PER_UNIT * accepted)) {
            accepted--;
        }
        if (accepted <= 0) {
            return 0;
        }
        this.sink.useEnergy(EU_PER_UNIT * accepted);
        this.aspects.add(aspect, accepted);
        this.stockChanged();
        return accepted;
    }

    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        return this.offerAt(this.pos, face);
    }

    /** Что увидит труба у контроллера или у порта. */
    Aspect offerAt(BlockPos at, EnumFacing face) {
        return EssentiaFlow.offer(this.world, at, face, this.aspects, this.sortedAspects());
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        // Без тока отдать нечего, и просить об этом запасе никто не должен.
        return this.canGive(1) ? this.containerContains(this.getEssentiaType(face)) : 0;
    }

    @Override
    public int getMinimumSuction() {
        return SUCTION;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= IAspectContainer (голем — §4.2) =================

    @Override
    public AspectList getAspects() {
        return this.aspects;
    }

    @Override
    public void setAspects(AspectList list) {
        this.aspects = list == null ? new AspectList() : list.copy();
        this.stockChanged();
    }

    @Override
    public boolean doesContainerAccept(Aspect aspect) {
        return this.busHasRoom(aspect);
    }

    @Override
    public int addToContainer(Aspect aspect, int amount) {
        int accepted = this.addEssentia(aspect, amount, null);
        return amount - accepted;   // контракт: возвращает ОСТАТОК
    }

    @Override
    public boolean takeFromContainer(Aspect aspect, int amount) {
        if (aspect == null || amount <= 0
                || this.aspects.getAmount(aspect) < amount
                || !this.operational()
                || !this.sink.canUseEnergy(EU_PER_UNIT * amount)) {
            return false;
        }
        this.sink.useEnergy(EU_PER_UNIT * amount);
        this.aspects.remove(aspect, amount);
        this.stockChanged();
        return true;
    }

    @Override
    public boolean takeFromContainer(AspectList list) {
        if (!this.doesContainerContain(list)) {
            return false;
        }
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null
                    && !this.takeFromContainer(aspect, list.getAmount(aspect))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public boolean doesContainerContainAmount(Aspect aspect, int amount) {
        return this.aspects.getAmount(aspect) >= amount;
    }

    @Override
    public boolean doesContainerContain(AspectList list) {
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null
                    && !this.doesContainerContainAmount(aspect, list.getAmount(aspect))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int containerContains(Aspect aspect) {
        return this.aspects.getAmount(aspect);
    }

    // ================= экран =================

    /** Сколько аспектов помещается в сетку экрана. */
    public static final int SHOWN = 15;

    /** Собственные поля: сумма, число видов (оно же расход EU/t) и пары «номер, количество». */
    public static final int OWN_TOTAL = 0;
    public static final int OWN_KINDS = 1;
    public static final int OWN_ASPECTS = 2;

    public static final int NOT_BUILT = 1;
    private static final int DARK = 2;
    private static final int NO_ENERGY = 3;
    private static final int FULL = 4;

    private int state() {
        if (!this.formed) {
            return NOT_BUILT;
        }
        if (!this.powered) {
            return DARK;
        }
        if (!this.sink.canUseEnergy(EU_PER_UNIT)) {
            return NO_ENERGY;
        }
        return this.tagAmount() >= TOTAL_CAP ? FULL : WORKING;
    }

    /** Аспекты по убыванию запаса. */
    private Aspect[] topByAmount() {
        Aspect[] sorted = this.sortedAspects().clone();
        java.util.Arrays.sort(sorted, (a, b) ->
                Integer.compare(this.aspects.getAmount(b),
                        this.aspects.getAmount(a)));
        return sorted;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(OWN_ASPECTS + 2 * SHOWN, this.sink.getEnergyStored(), this.state(), 0);
        Aspect[] held = this.topByAmount();
        f[F_OWN + OWN_TOTAL] = this.tagAmount();
        f[F_OWN + OWN_KINDS] = held.length;
        for (int i = 0; i < SHOWN && i < held.length; i++) {
            f[F_OWN + OWN_ASPECTS + 2 * i] = AspectIds.of(held[i]);
            f[F_OWN + OWN_ASPECTS + 2 * i + 1] = this.aspects.getAmount(held[i]);
        }
        return f;
    }

    @Override
    public int comparatorLevel() {
        return level(this.tagAmount(), TOTAL_CAP);
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case NOT_BUILT: return this.say(TextFormatting.RED, "not_built");
            case DARK: return this.say(TextFormatting.RED, "dark", f[F_OWN + OWN_KINDS]);
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_UNIT);
            case FULL: return this.say(TextFormatting.RED, "full");
            default: return f[F_OWN + OWN_KINDS] == 0 ? this.say(TextFormatting.AQUA, "empty")
                    : this.say(TextFormatting.GREEN, "working", f[F_OWN + OWN_KINDS]);
        }
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        // §9: разборка контроллера ключом сохраняет ВСЁ содержимое.
        this.sink.writeToNBT(tag);
        this.aspects.writeToNBT(tag);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.aspects.readFromNBT(tag);
    }

    // ================= NBT =================

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.aspects.readFromNBT(tag);
        this.formed = tag.getBoolean("UTFormed");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.aspects.writeToNBT(tag);
        tag.setBoolean("UTFormed", this.formed);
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
