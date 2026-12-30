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
    /** Сколько Техно-духов кормится у машины. */
    private static final int F_SPIRITS = 3;
    /** Первое собственное поле машины. */
    protected static final int F_OWN = 4;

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

    /** Каждый дух забирает десятую часть скорости, пятеро половину (techno_spirit §5). */
    public static final int MAX_SPIRITS = 5;
    /** Дух отмечается чаще; замолчал на столько тиков, значит, улетел. */
    private static final int SPIRIT_FORGET_TICKS = 20;

    /** Кто кормится: номер сущности и тик, когда её видели. */
    private final java.util.Map<Integer, Long> feeders = new java.util.HashMap<>();
    private int stolen;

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

    /** Дух сидит у машины и тянет из неё силу. */
    public final void feed(int spirit) {
        this.feeders.put(spirit, this.world.getTotalWorldTime());
    }

    /** Сколько духов мешает прямо сейчас, не больше {@link #MAX_SPIRITS}. */
    public final int spirits() {
        if (this.feeders.isEmpty()) {
            return 0;
        }
        long now = this.world.getTotalWorldTime();
        this.feeders.values().removeIf(seen -> now - seen > SPIRIT_FORGET_TICKS || seen > now);
        return Math.min(MAX_SPIRITS, this.feeders.size());
    }

    /**
     * Украден ли этот тик: из десяти пропадает по одному на духа. Машина просто
     * пропускает его целиком, поэтому и ток она в этот тик не тратит.
     */
    protected final boolean robbed() {
        this.stolen += this.spirits();
        if (this.stolen < 10) {
            return false;
        }
        this.stolen -= 10;
        return true;
    }

    /** Полный снимок для экрана: поля машины и духи рядом. */
    public final int[] report() {
        int[] fields = this.snapshot();
        fields[F_SPIRITS] = this.spirits();
        return fields;
    }

    public final int energyStored() {
        return this.snapshot()[F_ENERGY];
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
        int[] fields = this.world != null && this.world.isRemote ? this.view : this.report();
        ITextComponent text = this.describe(fields);
        if (fields[F_SPIRITS] > 0) {
            text.appendText(" ").appendSibling(new TextComponentTranslation("unboundtech.status.spirits",
                    fields[F_SPIRITS] * 10).setStyle(new Style().setColor(TextFormatting.LIGHT_PURPLE)));
        }
        return text;
    }

    /** Строка для Shift-ПКМ: состояние и запас. */
    public final ITextComponent statusLine() {
        return new TextComponentTranslation("unboundtech.status.line", this.status(),
                this.energyStored(), this.energyCapacity());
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
