package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.aspects.IAspectContainer;
import thaumcraft.api.aspects.IEssentiaTransport;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;
import unboundtech.energy.EnergyCanon;

/**
 * Резонансный Расщепитель (`05_objects/resonant_splitter.md`): составной
 * аспект → ОБА компонента, без потерь и детерминированно. Родная центрифуга
 * ТК из единицы выдаёт один случайный компонент (второй гибнет); мы продаём
 * честность за 1 200 EU и тот же темп в 39 тиков.
 *
 * Входной буфер — один составной аспект, до 8 единиц. Выходной — два слота
 * компонентов, до 8 каждый. Операция не начинается, если ЛЮБОЙ из
 * компонентов некуда класть (§10: иначе второй пришлось бы уничтожить —
 * ровно то, чего этот блок существует не делать).
 *
 * Сырьё идёт снизу, как у центрифуги ТК, а половины уходят через остальные
 * грани. Тяни машина со всех сторон, она держала бы и выходную трубу, и
 * половины из неё не ушли бы никогда.
 *
 * Примордиалы не принимаются вовсе ({@code addEssentia} = 0, своя тяга их
 * не тянет): эквивалент карточного «отдаём обратно», но без цикла
 * принял-вернул. Редстоун глушит, как родную центрифугу.
 */
public class TileResonantSplitter extends TileMachine
        implements ITickable, IEssentiaTransport, IAspectContainer {

    /** §5: буфер 20 000 EU, вход LV. */
    public static final double CAPACITY = 20_000.0;
    public static final int TIER = 1;

    /** §5: темп родной центрифуги. */
    public static final int CYCLE_TICKS = 39;
    /** §5: буферы по 8 единиц. */
    public static final int BUFFER = 8;

    private static final int SUCTION = 128;
    private static final EnumFacing INPUT = EnumFacing.DOWN;
    private static final int ACTIVE_HOLD_TICKS = 100;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private Aspect input;
    private int inputAmount;
    private Aspect outA;
    private int outAmountA;
    private Aspect outB;
    private int outAmountB;

    private int progress;
    private boolean active;
    private int activeHold;
    private int counter;

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        this.counter++;
        if (this.counter % 20 == 0) {
            this.pullEssentia();
        }
        this.syncStock();

        boolean worked = false;
        if (!this.world.isBlockPowered(this.pos) && this.canOperate()) {
            // Прогресс идёт только при живом питании: кончилось посреди
            // цикла — замирает, входная единица не теряется (§10).
            if (this.sink.canUseEnergy(EnergyCanon.EU_PER_SPLIT)) {
                this.progress++;
                worked = true;
                if (this.progress >= CYCLE_TICKS) {
                    this.progress = 0;
                    this.split();
                }
            }
        } else {
            this.progress = 0;
        }

        if (worked) {
            this.activeHold = ACTIVE_HOLD_TICKS;
        } else if (this.activeHold > 0) {
            this.activeHold--;
        }
        this.setActive(this.activeHold > 0);
    }

    /** Есть что расщеплять и куда класть оба компонента. */
    private boolean canOperate() {
        if (this.input == null || this.inputAmount < 1) {
            return false;
        }
        Aspect[] parts = this.input.getComponents();
        if (parts == null || parts.length != 2) {
            return false;   // §10: чужой мод может завести странный аспект
        }
        return fits(this.outA, this.outAmountA, parts)
                && fits(this.outB, this.outAmountB, parts);
    }

    /**
     * Выходов два, и компонентов два: посторонний аспект в любом из выходов
     * оставляет без места один из компонентов.
     */
    private static boolean fits(Aspect held, int amount, Aspect[] parts) {
        return held == null
                || amount < BUFFER && (held == parts[0] || held == parts[1]);
    }

    /** Одна операция: 1 составной → по единице ОБОИХ компонентов. */
    private void split() {
        Aspect[] parts = this.input.getComponents();
        this.sink.useEnergy(EnergyCanon.EU_PER_SPLIT);
        this.inputAmount--;
        if (this.inputAmount <= 0) {
            this.input = null;
        }
        for (Aspect part : parts) {
            this.stash(part);
        }
        // Два расходящихся потока цвета компонентов (§8): по событию на
        // сторону. Параметр идёт по сети байтом, поэтому везёт номер аспекта.
        this.world.addBlockEvent(this.pos, this.getBlockType(), EVENT_SPLIT_LEFT,
                AspectIds.of(parts[0]));
        this.world.addBlockEvent(this.pos, this.getBlockType(), EVENT_SPLIT_RIGHT,
                AspectIds.of(parts[1]));
        this.stockChanged();
    }

    private void stash(Aspect part) {
        if (this.outA == part || (this.outA == null && this.outB != part)) {
            this.outA = part;
            this.outAmountA++;
        } else {
            this.outB = part;
            this.outAmountB++;
        }
    }

    /** Тянет составной аспект снизу, как центрифуга ТК. */
    private void pullEssentia() {
        if (this.inputAmount >= BUFFER) {
            return;
        }
        IEssentiaTransport from = EssentiaFlow.neighbour(this.world, this.pos, INPUT);
        EnumFacing remote = INPUT.getOpposite();
        if (from == null || !EssentiaFlow.overpowers(this.getSuctionAmount(INPUT), from, remote)) {
            return;
        }
        for (Aspect aspect : EssentiaFlow.offered(from, remote)) {
            if (this.acceptsInput(aspect) && from.takeEssentia(aspect, 1, remote) > 0) {
                this.input = aspect;
                this.inputAmount++;
                this.markDirty();
                return;
            }
        }
    }

    /** Только составной с ровно двумя компонентами, один вид за раз. */
    private boolean acceptsInput(Aspect aspect) {
        if (aspect == null || aspect.isPrimal()) {
            return false;
        }
        Aspect[] parts = aspect.getComponents();
        if (parts == null || parts.length != 2) {
            return false;
        }
        return this.input == null || this.input == aspect;
    }

    /** ПКМ фиалом (§9): отдаёт 8 единиц компонента, которого больше. */
    public Aspect richestOutput() {
        if (this.outAmountA >= this.outAmountB && this.outA != null) {
            return this.outA;
        }
        return this.outB;
    }

    private void setActive(boolean value) {
        if (this.active == value) {
            return;
        }
        this.active = value;
        BlockMachineBase.setActive(this.world, this.pos, value);
    }

    // ================= частицы =================

    private static final int EVENT_SPLIT_LEFT = 3;
    private static final int EVENT_SPLIT_RIGHT = 4;

    @Override
    public boolean receiveClientEvent(int id, int param) {
        if (this.world == null || !this.world.isRemote) {
            return id == EVENT_SPLIT_LEFT || id == EVENT_SPLIT_RIGHT;
        }
        Aspect part = AspectIds.byId(param);
        if (part != null && (id == EVENT_SPLIT_LEFT || id == EVENT_SPLIT_RIGHT)) {
            int colour = part.getColor();
            float dx = id == EVENT_SPLIT_RIGHT ? 0.9F : -0.9F;
            for (int i = 0; i < 2; i++) {
                thaumcraft.common.Thaumcraft.proxy.sparkle(
                        this.pos.getX() + 0.5F + dx * (0.4F + 0.3F * i),
                        this.pos.getY() + 1.05F + 0.1F * i,
                        this.pos.getZ() + 0.5F,
                        colour);
            }
            return true;
        }
        return super.receiveClientEvent(id, param);
    }

    // ================= IEssentiaTransport =================

    @Override
    public boolean isConnectable(EnumFacing face) {
        return face != null;
    }

    @Override
    public boolean canInputFrom(EnumFacing face) {
        return face == INPUT;
    }

    @Override
    public boolean canOutputTo(EnumFacing face) {
        return face != null && face != INPUT;
    }

    @Override
    public void setSuction(Aspect aspect, int amount) {
    }

    @Override
    public Aspect getSuctionType(EnumFacing face) {
        // null = «любой» (фильтрует acceptsInput/addEssentia)
        return face == INPUT ? this.input : null;
    }

    @Override
    public int getSuctionAmount(EnumFacing face) {
        return face == INPUT && this.inputAmount < BUFFER
                && !this.world.isBlockPowered(this.pos) ? SUCTION : 0;
    }

    @Override
    public int takeEssentia(Aspect aspect, int amount, EnumFacing face) {
        if (aspect == null || amount <= 0 || face == INPUT) {
            return 0;
        }
        if (aspect == this.outA && this.outAmountA > 0) {
            this.outAmountA--;
            if (this.outAmountA <= 0) {
                this.outA = null;
            }
            this.stockChanged();
            return 1;
        }
        if (aspect == this.outB && this.outAmountB > 0) {
            this.outAmountB--;
            if (this.outAmountB <= 0) {
                this.outB = null;
            }
            this.stockChanged();
            return 1;
        }
        return 0;
    }

    @Override
    public int addEssentia(Aspect aspect, int amount, EnumFacing face) {
        // Без грани кладут фиалами; голем кладёт с той грани, на которую ему указали.
        if (!this.acceptsInput(aspect) || amount <= 0 || face != null && face != INPUT) {
            return 0;
        }
        int accepted = Math.min(amount, BUFFER - this.inputAmount);
        if (accepted <= 0) {
            return 0;
        }
        this.input = aspect;
        this.inputAmount += accepted;
        this.markDirty();
        return accepted;
    }

    /** Наружу показываем выход: трубы забирают компоненты, не сырьё. */
    @Override
    public Aspect getEssentiaType(EnumFacing face) {
        Aspect richest = this.richestOutput();
        return face == INPUT || richest == null ? null : EssentiaFlow.offer(this.world, this.pos,
                face, this.getAspects(), new Aspect[]{richest});
    }

    @Override
    public int getEssentiaAmount(EnumFacing face) {
        return this.containerContains(this.getEssentiaType(face));
    }

    @Override
    public int getMinimumSuction() {
        return 0;
    }

    @Override
    public boolean renderExtendedTube() {
        return false;
    }

    // ================= IAspectContainer (голем у выхода, §10) =================

    @Override
    public AspectList getAspects() {
        AspectList list = new AspectList();
        if (this.outA != null && this.outAmountA > 0) {
            list.add(this.outA, this.outAmountA);
        }
        if (this.outB != null && this.outAmountB > 0) {
            list.add(this.outB, this.outAmountB);
        }
        return list;
    }

    @Override
    public void setAspects(AspectList aspects) {
        // Контейнер выходной, извне не заполняется.
    }

    @Override
    public boolean doesContainerAccept(Aspect aspect) {
        return this.acceptsInput(aspect);
    }

    @Override
    public int addToContainer(Aspect aspect, int amount) {
        int accepted = this.addEssentia(aspect, amount, null);
        return amount - accepted;   // контракт контейнера: возвращает ОСТАТОК
    }

    @Override
    public boolean takeFromContainer(Aspect aspect, int amount) {
        if (!this.doesContainerContainAmount(aspect, amount)) {
            return false;
        }
        for (int taken = 0; taken < amount; taken++) {
            this.takeEssentia(aspect, 1, null);
        }
        return true;
    }

    @Override
    public boolean takeFromContainer(AspectList list) {
        if (!this.doesContainerContain(list)) {
            return false;
        }
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null) {
                this.takeFromContainer(aspect, list.getAmount(aspect));
            }
        }
        return true;
    }

    @Override
    public boolean doesContainerContainAmount(Aspect aspect, int amount) {
        return this.containerContains(aspect) >= amount;
    }

    @Override
    public boolean doesContainerContain(AspectList list) {
        for (Aspect aspect : list.getAspects()) {
            if (aspect != null && !this.doesContainerContainAmount(aspect, list.getAmount(aspect))) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int containerContains(Aspect aspect) {
        if (aspect == null) {
            return 0;
        }
        if (aspect == this.outA) {
            return this.outAmountA;
        }
        if (aspect == this.outB) {
            return this.outAmountB;
        }
        return 0;
    }

    // ================= экран =================

    /** Собственные поля: пары «номер аспекта, количество» и прогресс цикла. */
    public static final int OWN_INPUT = 0;
    public static final int OWN_OUTPUT = 2;
    public static final int OWN_PROGRESS = 6;

    private static final int REDSTONE = 1;
    private static final int NO_INPUT = 2;
    private static final int OUTPUT_FULL = 3;
    private static final int OUTPUT_FOREIGN = 4;
    private static final int SAVING = 5;

    private int state() {
        if (this.world.isBlockPowered(this.pos)) {
            return REDSTONE;
        }
        if (this.input == null || this.inputAmount < 1) {
            return NO_INPUT;
        }
        if (!this.canOperate()) {
            return this.outAmountA >= BUFFER || this.outAmountB >= BUFFER
                    ? OUTPUT_FULL : OUTPUT_FOREIGN;
        }
        return this.sink.canUseEnergy(EnergyCanon.EU_PER_SPLIT) ? WORKING : SAVING;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(7, this.sink.getEnergyStored(), this.state(), EnergyCanon.EU_PER_SPLIT);
        f[F_OWN + OWN_INPUT] = AspectIds.of(this.input);
        f[F_OWN + OWN_INPUT + 1] = this.inputAmount;
        f[F_OWN + OWN_OUTPUT] = AspectIds.of(this.outA);
        f[F_OWN + OWN_OUTPUT + 1] = this.outAmountA;
        f[F_OWN + OWN_OUTPUT + 2] = AspectIds.of(this.outB);
        f[F_OWN + OWN_OUTPUT + 3] = this.outAmountB;
        f[F_OWN + OWN_PROGRESS] = this.progress;
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        switch (f[F_STATE]) {
            case REDSTONE: return this.say(TextFormatting.RED, "redstone");
            case NO_INPUT: return this.say(TextFormatting.AQUA, "no_input");
            case OUTPUT_FULL: return this.say(TextFormatting.RED, "output_full");
            case OUTPUT_FOREIGN: return this.say(TextFormatting.RED, "output_foreign");
            case SAVING: return this.say(TextFormatting.YELLOW, "saving", f[2]);
            default: return this.say(TextFormatting.GREEN, "working");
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

    private void writeState(NBTTagCompound tag) {
        tag.setString("UTIn", this.input == null ? "" : this.input.getTag());
        tag.setInteger("UTInAmt", this.inputAmount);
        tag.setString("UTOutA", this.outA == null ? "" : this.outA.getTag());
        tag.setInteger("UTOutAmtA", this.outAmountA);
        tag.setString("UTOutB", this.outB == null ? "" : this.outB.getTag());
        tag.setInteger("UTOutAmtB", this.outAmountB);
        tag.setInteger("UTProgress", this.progress);
    }

    private void readState(NBTTagCompound tag) {
        this.input = aspectOf(tag.getString("UTIn"));
        this.inputAmount = this.input == null ? 0 : tag.getInteger("UTInAmt");
        this.outA = aspectOf(tag.getString("UTOutA"));
        this.outAmountA = this.outA == null ? 0 : tag.getInteger("UTOutAmtA");
        this.outB = aspectOf(tag.getString("UTOutB"));
        this.outAmountB = this.outB == null ? 0 : tag.getInteger("UTOutAmtB");
        this.progress = tag.getInteger("UTProgress");
    }

    private static Aspect aspectOf(String key) {
        return key.isEmpty() ? null : Aspect.getAspect(key);
    }

    public double getEnergyStored() {
        return this.sink.getEnergyStored();
    }

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        this.readState(tag);
        this.active = tag.getBoolean("UTActive");
        this.activeHold = tag.getInteger("UTActiveHold");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        this.writeState(tag);
        tag.setBoolean("UTActive", this.active);
        tag.setInteger("UTActiveHold", this.activeHold);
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
