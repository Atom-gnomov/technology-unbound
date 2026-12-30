package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.InventoryHelper;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.UTItems;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.entities.EntityFluxBullet;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.common.gui.MachineSlots;
import unboundtech.common.items.ItemCartridgeBelt;

/**
 * Патронная Линия (`cartridge_line.md`): боеприпас ПАЧКАМИ — «чтобы
 * перед каждым боем не варить тонны вещей». Чисто электрическая машина
 * (решение владельца: вис снят, симметрия закона 1 живёт в материалах):
 * цикл 100 тиков, 8 гильз и 8 сырья в 12 патронов, 4 000 EU (равномерно 40 EU/т прогресса —
 * пропало питание, цикл замирает и ничего не теряется). MV, буфер 40k.
 *
 * Тип патрона определяет СЫРЬЁ, не настройка (§4.1): алюментум →
 * зажигательные, нитор → осветительные, фиал → вис, Флюкс-Заряд →
 * флюкс, железный самородок → обычные.
 *
 * Верстак собирает один к одному и даром; ради полуторного выхода Линию и
 * ставят (решение владельца, 2026-12-27).
 *
 * Режим ленты (§4.1): 60 гильз и 60 единиц сырья на ленту за 750 тиков;
 * последние четыре патрона занимают половину цикла. Искровой ленте хватает
 * пяти Заряженных Искр, по одной на двенадцать патронов. Входы съедаются по
 * ходу: прервали ленту, и потраченное не возвращается (§10).
 */
public class TileCartridgeLine extends TileMachine implements ITickable, IMachineButtons {

    public static final double CAPACITY = 40_000.0;
    public static final int TIER = 2;

    /** §5: 100 тиков цикл, 4 000 EU → 40 EU за тик прогресса. */
    public static final int CYCLE_TICKS = 100;
    public static final int PER_CYCLE = 8;
    /** Сколько патронов выходит из {@link #PER_CYCLE} гильз. */
    public static final int ROUNDS_PER_CYCLE = 12;
    public static final int EU_PER_TICK = 40;
    /** §4.1: лента = 60 патронов одного типа. */
    public static final int BELT_SIZE = ItemCartridgeBelt.SIZE;
    /** На сколько патронов ленты хватает одной Заряженной Искры. */
    public static final int ROUNDS_PER_SPARK = 12;

    public static final int SLOT_CASING = 0;
    public static final int SLOT_RAW = 1;
    public static final int SLOT_OUT = 2;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private final MachineSlots inventory = new MachineSlots(3) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            if (slot == SLOT_CASING) {
                return stack.getItem() == UTItems.casing;
            }
            return slot == SLOT_RAW && rawType(stack) >= 0;   // выход — только наружу
        }

        @Override
        protected void onContentsChanged(int slot) {
            TileCartridgeLine.this.markDirty();
        }
    };

    private final IItemHandler pipes = this.inventory.forPipes(SLOT_OUT);

    /** false — патроны, true — лента (ключ, §9). */
    private boolean beltMode;
    private int progress;
    /** Набрано патронов в собираемую ленту (0..60). */
    private int beltFilled;
    /** Тип собираемой ленты ({@link EntityFluxBullet}), -1 — не начата. */
    private int beltType = -1;

    /** Тип патрона по сырью (§4.1); -1 — не сырьё. */
    public static int rawType(ItemStack stack) {
        if (stack.isEmpty()) {
            return -1;
        }
        Item item = stack.getItem();
        if (item == net.minecraft.init.Items.IRON_NUGGET) {
            return EntityFluxBullet.TYPE_BALL;
        }
        if (item == UTItems.fluxCharge) {
            return EntityFluxBullet.TYPE_FLUX;
        }
        if (item == UTItems.chargedSpark) {
            return EntityFluxBullet.TYPE_SPARK;
        }
        if (item == ConfigItems.itemResource) {
            if (stack.getMetadata() == 0) {
                return EntityFluxBullet.TYPE_INCENDIARY;
            }
            if (stack.getMetadata() == 1) {
                return EntityFluxBullet.TYPE_ILLUMINATING;
            }
            return -1;
        }
        if (item == ConfigItems.itemEssence && stack.getMetadata() == 1) {
            return EntityFluxBullet.TYPE_VIS;
        }
        return -1;
    }

    // ================= тик =================

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        this.showWork(this.assemble());
    }

    /** Один тик сборки; false — станок стоит. */
    private boolean assemble() {
        // К-2 скептика: готовая лента при забитом выходе ждёт здесь —
        // иначе batchSize()=0 клинил машину навсегда
        if (this.beltMode && this.beltFilled >= BELT_SIZE && this.beltType >= 0) {
            ItemStack ready = this.inventory.getStackInSlot(SLOT_OUT);
            if (ready.isEmpty()) {
                this.inventory.setStackInSlot(SLOT_OUT, ItemCartridgeBelt.of(this.beltType));
                this.beltFilled = 0;
                this.beltType = -1;
                this.markDirty();
            } else {
                return false;
            }
        }
        if (this.state() != WORKING) {
            return false;   // цикл замирает, начатое не пропадает
        }
        this.sink.useEnergy(EU_PER_TICK);
        if (++this.progress >= cycleTicks(this.batchSize())) {
            this.progress = 0;
            this.finishCycle();
        }
        return true;
    }

    private static final int NO_CASINGS = 1;
    private static final int NO_RAW = 2;
    private static final int OUTPUT_FULL = 3;
    private static final int OTHER_BELT = 4;
    private static final int NO_ENERGY = 5;

    /** Готова ли Линия к циклу, а если нет, то чего ей не хватает. */
    private int state() {
        int batch = this.batchSize();
        ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
        if (batch <= 0) {
            return OUTPUT_FULL;   // готовой ленте некуда выйти
        }
        ItemStack casings = this.inventory.getStackInSlot(SLOT_CASING);
        ItemStack raw = this.inventory.getStackInSlot(SLOT_RAW);
        int type = this.cycleType(raw);
        if (casings.getItem() != UTItems.casing || casings.getCount() < batch) {
            return NO_CASINGS;
        }
        if (type < 0 || raw.getCount() < this.rawNeeded(type, batch)) {
            return NO_RAW;
        }
        if (this.beltMode) {
            // вид ленты задаёт первый цикл
            if (this.beltType >= 0 && this.beltType != type) {
                return OTHER_BELT;
            }
        } else if (!out.isEmpty() && (out.getItem() != UTItems.cartridgeFor(type)
                || out.getCount() + ROUNDS_PER_CYCLE > out.getMaxStackSize())) {
            return OUTPUT_FULL;
        }
        return this.sink.canUseEnergy(EU_PER_TICK) ? WORKING : NO_ENERGY;
    }

    /** Сколько патронов делает текущий цикл (хвост ленты короче). */
    private int batchSize() {
        if (!this.beltMode) {
            return PER_CYCLE;
        }
        return Math.min(PER_CYCLE, BELT_SIZE - this.beltFilled);
    }

    /** Хвост ленты вдвое короче обычной партии и занимает половину времени. */
    public static int cycleTicks(int batch) {
        return batch <= 0 ? CYCLE_TICKS : CYCLE_TICKS * batch / PER_CYCLE;
    }

    /** Что собираем. Последним патронам начатой ленты искра уже не нужна, что бы ни лежало в ячейке. */
    private int cycleType(ItemStack raw) {
        return this.beltMode && this.beltType == EntityFluxBullet.TYPE_SPARK
                && this.rawNeeded(this.beltType, this.batchSize()) == 0
                ? this.beltType : rawType(raw);
    }

    private int rawNeeded(int type, int batch) {
        return this.beltMode && type == EntityFluxBullet.TYPE_SPARK
                ? sparksFor(this.beltFilled, batch) : batch;
    }

    /** Искра нужна, когда начинается новая дюжина патронов. */
    static int sparksFor(int filled, int batch) {
        int round = ROUNDS_PER_SPARK - 1;
        return (filled + batch + round) / ROUNDS_PER_SPARK - (filled + round) / ROUNDS_PER_SPARK;
    }

    private void finishCycle() {
        int batch = this.batchSize();
        ItemStack raw = this.inventory.getStackInSlot(SLOT_RAW);
        int type = this.cycleType(raw);
        if (type < 0 || batch <= 0) {
            return;
        }
        this.inventory.getStackInSlot(SLOT_CASING).shrink(batch);
        raw.shrink(this.rawNeeded(type, batch));
        if (this.beltMode) {
            this.beltType = type;
            this.beltFilled += batch;
            if (this.beltFilled >= BELT_SIZE) {
                ItemStack belt = ItemCartridgeBelt.of(this.beltType);
                ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
                if (out.isEmpty()) {
                    this.inventory.setStackInSlot(SLOT_OUT, belt);
                } else {
                    // выход забит — лента ждёт в станке (не теряется)
                    this.beltFilled = BELT_SIZE;
                    return;
                }
                this.beltFilled = 0;
                this.beltType = -1;
            }
        } else {
            ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
            if (out.isEmpty()) {
                this.inventory.setStackInSlot(SLOT_OUT,
                        new ItemStack(UTItems.cartridgeFor(type), ROUNDS_PER_CYCLE));
            } else {
                out.grow(ROUNDS_PER_CYCLE);
            }
        }
        this.markDirty();
    }

    /** Готовая лента, которой некуда было выйти; ни смена режима, ни слом её не губят. */
    public ItemStack takeReadyBelt() {
        if (this.beltFilled < BELT_SIZE || this.beltType < 0) {
            return ItemStack.EMPTY;
        }
        ItemStack belt = ItemCartridgeBelt.of(this.beltType);
        this.beltFilled = 0;
        this.beltType = -1;
        return belt;
    }

    /** Ключ (§9): смена режима; прерывание ленты сбрасывает прогресс. Возвращает новый режим. */
    public int toggleMode() {
        ItemStack belt = this.takeReadyBelt();
        if (this.inventory.getStackInSlot(SLOT_OUT).isEmpty()) {
            this.inventory.setStackInSlot(SLOT_OUT, belt);
        } else if (this.world != null && !this.world.isRemote) {
            InventoryHelper.spawnItemStack(this.world, this.pos.getX(), this.pos.getY() + 1,
                    this.pos.getZ(), belt);
        }
        this.beltMode = !this.beltMode;
        this.progress = 0;
        // §10: НЕЗАВЕРШЁННЫЙ прогресс ленты сбрасывается, потраченное
        // не возвращается
        this.beltFilled = 0;
        this.beltType = -1;
        this.markDirty();
        return this.beltMode ? 1 : 0;
    }

    // ================= капабилити предмето-труб =================

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                    .cast(this.pipes);
        }
        return super.getCapability(capability, facing);
    }

    // ================= экран =================

    /** Собственные поля: прогресс цикла, набрано в ленту, режим, размер партии, сырьё на неё. */
    public static final int OWN_PROGRESS = 0;
    public static final int OWN_BELT = 1;
    public static final int OWN_MODE = 2;
    public static final int OWN_BATCH = 3;
    public static final int OWN_RAW = 4;

    @Override
    public ItemStackHandler slots() {
        return this.inventory;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{34, 24, 34, 48, 108, 36};
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(5, this.sink.getEnergyStored(), this.state(), 0);
        f[F_OWN + OWN_PROGRESS] = this.progress;
        f[F_OWN + OWN_BELT] = this.beltFilled;
        f[F_OWN + OWN_MODE] = this.beltMode ? 1 : 0;
        f[F_OWN + OWN_BATCH] = this.batchSize();
        int type = this.beltType >= 0 ? this.beltType : rawType(this.inventory.getStackInSlot(SLOT_RAW));
        f[F_OWN + OWN_RAW] = Math.max(1, this.rawNeeded(type, this.batchSize()));
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        int batch = f[F_OWN + OWN_BATCH];
        switch (f[F_STATE]) {
            case NO_CASINGS: return this.say(TextFormatting.AQUA, "no_casings", batch);
            case NO_RAW: return this.say(TextFormatting.AQUA, "no_raw", f[F_OWN + OWN_RAW]);
            case OUTPUT_FULL: return this.say(TextFormatting.RED, "output_full");
            case OTHER_BELT: return this.say(TextFormatting.RED, "other_belt");
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_TICK);
            default: return f[F_OWN + OWN_MODE] == 0 ? this.say(TextFormatting.GREEN, "working")
                    : this.say(TextFormatting.GREEN, "working_belt",
                            f[F_OWN + OWN_BELT], BELT_SIZE);
        }
    }

    /** Кнопки экрана: 0 — патроны, 1 — лента. */
    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id < 0 || id > 1) {
            return false;
        }
        if (this.beltMode != (id == 1)) {
            this.toggleMode();
        }
        return true;
    }

    // ================= NBT =================

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        if (tag.hasKey("UTInv")) {   // у дропа из-под ключа вещей нет
            this.inventory.deserializeNBT(tag.getCompoundTag("UTInv"));
        }
        this.beltMode = tag.getBoolean("UTBeltMode");
        this.progress = tag.getInteger("UTProgress");
        this.beltFilled = tag.getInteger("UTBeltFilled");
        this.beltType = tag.hasKey("UTBeltType")
                ? tag.getInteger("UTBeltType") : -1;
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        tag.setTag("UTInv", this.inventory.serializeNBT());
        this.writeState(tag);
    }

    private void writeState(NBTTagCompound tag) {
        tag.setBoolean("UTBeltMode", this.beltMode);
        tag.setInteger("UTProgress", this.progress);
        tag.setInteger("UTBeltFilled", this.beltFilled);
        tag.setInteger("UTBeltType", this.beltType);
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        // Shift-ПКМ ключом: разборка с СОХРАНЕНИЕМ буферов (§9). Вещи из
        // слотов выпадают рядом (BlockMachineBase.breakBlock).
        this.sink.writeToNBT(tag);
        this.writeState(tag);
        if (this.beltFilled >= BELT_SIZE) {   // готовая лента выпадает сама (breakBlock)
            tag.setInteger("UTBeltFilled", 0);
            tag.setInteger("UTBeltType", -1);
        }
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.readCustomNBT(tag);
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
