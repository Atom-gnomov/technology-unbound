package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ITickable;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.items.ItemStackHandler;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.items.wands.ItemWandCasting;
import unboundtech.common.blocks.BlockMachineBase;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.common.gui.MachineSlots;
import unboundtech.energy.EnergyCanon;

/**
 * Сингулятор (`singulator.md`): жезл заряжается от розетки — воткнул,
 * заплатил электричеством, вышел с полным. Курс {@link EnergyCanon#EU_PER_VIS}
 * (10 000 EU за 1 вис — ОДНА строка канона §3.1 на Сингулятор и иридиевый
 * стержень), скорость 1 вис / 5 тиков, приём EV. Намеренно НЕ дешевле
 * маршрута «Эфирный Двигатель → узел» — Сингулятор покупает время.
 *
 * §4.2: внутри ТК вис хранится в САНТИВИС (getMaxVis = ёмкость × 100);
 * {@code addVis} принимает целые вис и сам умножает на 100 — курс канона
 * задан за 1 вис, дробных остатков не бывает (§10).
 *
 * Режимы (§4.1): авто — доливает самый пустой примал (при равенстве —
 * канонический порядок ТК Aer→Terra→Ignis→Aqua→Ordo→Perditio);
 * выбранный — льёт один примал. Кнопки GUI едут ванильным каналом
 * enchantItem ({@link unboundtech.common.gui.IMachineButtons}).
 */
public class TileSingulator extends TileMachine implements ITickable, IMachineButtons {

    /** §5: буфер 1 000 000 EU, приём EV (2 048 EU/t). */
    public static final double CAPACITY = 1_000_000.0;
    private static final int TIER = 4;
    /** §5: 1 вис за 5 тиков при полном питании. */
    public static final int TICKS_PER_VIS = 5;

    /** Канонический порядок прималов ТК (§4.1). */
    public static final Aspect[] PRIMALS = {
            Aspect.AIR, Aspect.EARTH, Aspect.FIRE,
            Aspect.WATER, Aspect.ORDER, Aspect.ENTROPY,
    };

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    /** Вилка на один жезл. */
    private final MachineSlots fork = new MachineSlots(1) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return stack.getItem() instanceof ItemWandCasting;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            TileSingulator.this.sessionVis = 0;
            TileSingulator.this.counter = 0;
            TileSingulator.this.syncTile();
        }
    };
    /** 0 — авто; 1..6 — примал из {@link #PRIMALS} (индекс−1). */
    private int mode;
    private int counter;
    private boolean active;
    /** Сколько вис долито за «сессию» (с последней вставки жезла, §9). */
    private int sessionVis;

    // ================= тик =================

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote) {
            return;
        }
        if (!this.hasWand()) {
            this.setActive(false);
            return;
        }
        if (++this.counter < TICKS_PER_VIS) {
            return;
        }
        this.counter = 0;
        Aspect target = this.chooseAspect();
        if (target == null) {
            this.setActive(false);
            return;
        }
        ItemWandCasting item = (ItemWandCasting) this.getWand().getItem();
        int pour = this.pour(target);
        double cost = cost(pour);
        if (!this.sink.canUseEnergy(cost)) {
            this.setActive(false);
            return;
        }
        item.addRealVis(this.getWand(), target, pour, true);
        this.sink.useEnergy(cost);
        this.sessionVis += pour;
        this.setActive(true);
        this.markDirty();
    }

    /**
     * Сколько сантивисов влить за раз: места может быть меньше целого виса,
     * и платить надо ровно за влитое.
     */
    private int pour(Aspect target) {
        ItemWandCasting item = (ItemWandCasting) this.getWand().getItem();
        return Math.min(100, item.getMaxVis(this.getWand()) - item.getVis(this.getWand(), target));
    }

    private static double cost(int centivis) {
        return EnergyCanon.EU_PER_VIS * centivis / 100.0;
    }

    /** Авто: самый пустой незаполненный примал; выбранный: только он. */
    private Aspect chooseAspect() {
        ItemWandCasting item = (ItemWandCasting) this.getWand().getItem();
        int max = item.getMaxVis(this.getWand());
        if (this.mode >= 1 && this.mode <= 6) {
            Aspect chosen = PRIMALS[this.mode - 1];
            return item.getVis(this.getWand(), chosen) < max ? chosen : null;
        }
        Aspect best = null;
        int bestVis = Integer.MAX_VALUE;
        for (Aspect primal : PRIMALS) {
            int vis = item.getVis(this.getWand(), primal);
            if (vis < max && vis < bestVis) {
                best = primal;
                bestVis = vis;
            }
        }
        return best;
    }

    private void setActive(boolean value) {
        if (this.active == value) {
            return;
        }
        this.active = value;
        BlockMachineBase.setActive(this.world, this.pos, value);
    }

    // ================= жезл =================

    @Override
    public ItemStackHandler slots() {
        return this.fork;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{34, 24};
    }

    public ItemStack getWand() {
        return this.fork.getStackInSlot(0);
    }

    public boolean hasWand() {
        return this.fork.isItemValid(0, this.getWand());
    }

    /** ПКМ жезлом (§9): вставить; занятая вилка не принимает. */
    public boolean insertWand(ItemStack held) {
        if (!this.getWand().isEmpty() || !this.fork.isItemValid(0, held)) {
            return false;
        }
        this.fork.setStackInSlot(0, held.splitStack(1));
        return true;
    }

    /** Shift-ПКМ пустой рукой (§9): забрать. */
    public void extractWand(EntityPlayer player) {
        ItemStack wand = this.getWand();
        this.fork.setStackInSlot(0, ItemStack.EMPTY);
        if (!player.inventory.addItemStackToInventory(wand)) {
            player.dropItem(wand, false);
        }
    }

    /** Пуш NBT тайла клиентам — жезл в вилке видит TESR. */
    private void syncTile() {
        if (this.world == null || this.world.isRemote) {
            return;
        }
        this.markDirty();
        net.minecraft.block.state.IBlockState state = this.world.getBlockState(this.pos);
        this.world.notifyBlockUpdate(this.pos, state, state, 3);
    }

    // ================= кнопки GUI (канал enchantItem) =================

    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id < 0 || id > 6) {
            return false;
        }
        this.mode = id;
        this.markDirty();
        return true;
    }

    // ================= экран =================

    /** Собственные поля: режим, долито (сантивис), потолок жезла и шесть запасов. */
    public static final int OWN_MODE = 0;
    public static final int OWN_POURED = 1;
    public static final int OWN_MAX = 2;
    public static final int OWN_VIS = 3;

    private static final int NO_WAND = 1;
    private static final int WAND_FULL = 2;
    private static final int SAVING = 3;

    private int state() {
        if (!this.hasWand()) {
            return NO_WAND;
        }
        Aspect target = this.chooseAspect();
        if (target == null) {
            return WAND_FULL;
        }
        return this.sink.canUseEnergy(cost(this.pour(target))) ? WORKING : SAVING;
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(OWN_VIS + PRIMALS.length, this.sink.getEnergyStored(), this.state(),
                EnergyCanon.EU_PER_VIS);
        f[F_OWN + OWN_MODE] = this.mode;
        f[F_OWN + OWN_POURED] = this.sessionVis;
        if (this.hasWand()) {
            ItemWandCasting item = (ItemWandCasting) this.getWand().getItem();
            f[F_OWN + OWN_MAX] = item.getMaxVis(this.getWand());
            for (int i = 0; i < PRIMALS.length; i++) {
                f[F_OWN + OWN_VIS + i] = item.getVis(this.getWand(), PRIMALS[i]);
            }
        }
        return f;
    }

    @Override
    public int energyCapacity() {
        return (int) CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        int mode = f[F_OWN + OWN_MODE];
        switch (f[F_STATE]) {
            case NO_WAND: return this.say(TextFormatting.AQUA, "no_wand");
            case WAND_FULL: return mode == 0 ? this.say(TextFormatting.AQUA, "wand_full")
                    : this.say(TextFormatting.AQUA, "aspect_full", PRIMALS[mode - 1].getName());
            case SAVING: return this.say(TextFormatting.YELLOW, "saving", f[F_PRICE]);
            default: return this.say(TextFormatting.GREEN, "working",
                    f[F_OWN + OWN_POURED] / 100);
        }
    }

    // ================= ключ =================

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        tag.setInteger("UTMode", this.mode);
        // жезл в ключ НЕ прячется (§9): при разборке выпадает отдельно
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.mode = tag.getInteger("UTMode");
    }

    // ================= NBT =================
    // База порта зовёт custom-методы из ОБОИХ путей — диска и
    // update-пакета (вердикт скептика: getUpdatePacket возит только
    // writeCustomNBT; свои read/writeToNBT ломали доставку жезла TESR).

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        this.sink.readFromNBT(tag);
        // Пустой тег даёт пустую ячейку. Это загрузка, а не вставка: счёт долитого ниже.
        this.fork.setStackInSlot(0, new ItemStack(tag.getCompoundTag("UTWand")));
        this.mode = tag.getInteger("UTMode");
        this.sessionVis = tag.getInteger("UTSession");
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        this.sink.writeToNBT(tag);
        if (!this.getWand().isEmpty()) {
            tag.setTag("UTWand", this.getWand().writeToNBT(new NBTTagCompound()));
        }
        tag.setInteger("UTMode", this.mode);
        tag.setInteger("UTSession", this.sessionVis);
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
