package unboundtech.common.tiles;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.Style;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import thaumcraft.api.TileThaumcraft;
import thaumcraft.api.aspects.Aspect;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.AspectIds;

/**
 * Машина с экраном (ХФ-7).
 *
 * Всё, что видит игрок, лежит в одном снимке целых чисел: сервер собирает его
 * из живых полей, контейнер возит изменения, клиент держит копию. Слова о
 * состоянии строятся из того же снимка, поэтому экран и строка по Shift-ПКМ
 * разойтись не могут. Цены тоже едут в снимке: курсы EU настраиваются на
 * сервере, и клиентский конфиг им не указ.
 */
public abstract class TileMachine extends TileThaumcraft {

    /** Общее начало снимка: запас EU, код состояния, цена одной операции. */
    private static final int F_ENERGY = 0;
    protected static final int F_STATE = 1;
    protected static final int F_PRICE = 2;
    /** Первое собственное поле машины. */
    protected static final int F_OWN = 3;

    /** Код состояния «работает» у всех машин один. */
    public static final int WORKING = 0;

    private static final int VIEW_SIZE = 64;

    /** Машина не мигает: светится ещё столько тиков после последней работы. */
    private static final int WORK_HOLD_TICKS = 100;
    /** Как часто запас эссенции показывается клиентам. */
    private static final int STOCK_SYNC_TICKS = 10;

    /** Клиентская копия снимка. */
    private final int[] view = new int[VIEW_SIZE];

    /** Вещи уезжают внутри снятого блока, и рядом им выпадать не нужно. */
    private boolean packed;

    private int workHold;
    private boolean stockChanged;

    /** Снимок живых полей; только сервер. Порядок после F_OWN задаёт машина. */
    public abstract int[] snapshot();

    public abstract int energyCapacity();

    /** Что машина делает или почему стоит, по снимку. */
    protected abstract ITextComponent describe(int[] fields);

    /** Пишет то, что обязано пережить разборку ключом (буфер EU и флаги). */
    public abstract void writeWrenchNBT(NBTTagCompound tag);

    /** Читает сохранённое при установке блока из «ключевого» дропа. */
    public abstract void readWrenchNBT(NBTTagCompound tag);

    /** Ячейки машины; null, если вещей она не держит. */
    @Nullable
    public ItemStackHandler slots() {
        return null;
    }

    public final void pack() {
        this.packed = true;
    }

    public final void clearSlots() {
        ItemStackHandler slots = this.slots();
        for (int slot = 0; slots != null && slot < slots.getSlots(); slot++) {
            slots.setStackInSlot(slot, net.minecraft.item.ItemStack.EMPTY);
        }
    }

    public final boolean isPacked() {
        return this.packed;
    }

    /** Места ячеек на экране: x и y подряд, по порядку номеров. */
    public int[] slotPlaces() {
        return new int[0];
    }

    /** Сигнал компаратора, 0–15: по ячейкам, как у машин IC2. */
    public int comparatorLevel() {
        ItemStackHandler slots = this.slots();
        return slots == null ? 0 : ItemHandlerHelper.calcRedstoneFromInventory(slots);
    }

    /** Сигнал для запаса: единица уже от первой капли, пятнадцать у полного. */
    protected static int level(int amount, int capacity) {
        return amount <= 0 || capacity <= 0 ? 0 : 1 + 14 * Math.min(amount, capacity) / capacity;
    }

    /** Каждый тик: работала ли машина. Зажигает и гасит блок с задержкой. */
    protected final void showWork(boolean working) {
        if (working) {
            this.workHold = WORK_HOLD_TICKS;
        } else if (this.workHold > 0) {
            this.workHold--;
        }
        BlockMachineBase.setActive(this.world, this.pos, this.workHold > 0);
    }

    /** Запас эссенции изменился: сохранить и показать тем, кто смотрит через очки. */
    protected final void stockChanged() {
        this.markDirty();
        this.stockChanged = true;
    }

    /** Каждый тик сервера: отсылает изменившийся запас, но не чаще двух раз в секунду. */
    protected final void syncStock() {
        if (this.stockChanged && this.world.getTotalWorldTime() % STOCK_SYNC_TICKS == 0) {
            this.stockChanged = false;
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 2);
        }
    }

    /** Заготовка снимка с общими полями. */
    protected static int[] fields(int own, double energy, int state, int price) {
        int[] fields = new int[F_OWN + own];
        fields[F_ENERGY] = (int) energy;
        fields[F_STATE] = state;
        fields[F_PRICE] = price;
        return fields;
    }

    /** Клиент: принять поле снимка. */
    public final void acceptField(int index, int value) {
        if (index >= 0 && index < VIEW_SIZE) {
            this.view[index] = value;
        }
    }

    /** Клиент: собственное поле машины по номеру от нуля. */
    public final int field(int own) {
        return this.view[F_OWN + own];
    }

    public final Aspect aspectField(int own) {
        return AspectIds.byId(this.field(own));
    }

    public final int viewEnergy() {
        return this.view[F_ENERGY];
    }

    public final int viewState() {
        return this.view[F_STATE];
    }

    /** Цена одной операции в EU; 0, если машина платит понемногу или не платит. */
    public final int viewPrice() {
        return this.view[F_PRICE];
    }

    public final ITextComponent status() {
        return this.describe(this.world != null && this.world.isRemote
                ? this.view : this.snapshot());
    }

    /** Строка для Shift-ПКМ: состояние и запас. */
    public final ITextComponent statusLine() {
        return new TextComponentTranslation("unboundtech.status.line", this.status(),
                this.snapshot()[F_ENERGY], this.energyCapacity());
    }

    /** Имя машины в ключах перевода. */
    public final String key() {
        return this.getBlockType().getRegistryName().getPath();
    }

    protected final ITextComponent say(TextFormatting colour, String state, Object... args) {
        return new TextComponentTranslation("unboundtech.status." + this.key() + "." + state, args)
                .setStyle(new Style().setColor(colour));
    }

    /**
     * Модовому тайлу Forge по умолчанию устраивает пересоздание при любой
     * смене состояния блока, а не только самого блока. Машина меняет состояние
     * при каждом включении, и вместе с тайлом пропадали бы заряд и вещи.
     */
    @Override
    public boolean shouldRefresh(World world, BlockPos pos,
                                 IBlockState oldState, IBlockState newState) {
        return oldState.getBlock() != newState.getBlock();
    }
}
