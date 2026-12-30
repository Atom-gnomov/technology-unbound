package unboundtech.common.tiles;

import ic2.api.energy.prefab.BasicSink;
import javax.annotation.Nullable;
import net.minecraft.entity.player.EntityPlayer;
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
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigItems;
import unboundtech.common.gui.AspectIds;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.common.gui.MachineSlots;

/**
 * Фиал-станция (`05_objects/phial_station.md`): переливает эссенцию из труб в
 * фиалы и обратно, 200 EU и две секунды за фиал. Запас
 * внутри ровно на один фиал, поэтому хранилищем станция не служит.
 */
public class TilePhialStation extends TileEssentiaStock implements ITickable, IMachineButtons {

    public static final int CAPACITY = 2_000;
    public static final int TIER = 1;
    public static final int EU_PER_PHIAL = 200;
    /** Две секунды на фиал в обе стороны. */
    public static final int CYCLE_TICKS = 40;

    public static final int SLOT_IN = 0;
    public static final int SLOT_OUT = 1;

    /** Мета фиала в ТК. */
    private static final int EMPTY = 0;
    private static final int FILLED = 1;

    private static final int NO_PHIAL = 1;
    private static final int NO_ESSENTIA = 2;
    private static final int OUTPUT_FULL = 3;
    private static final int NO_ENERGY = 4;
    private static final int NO_TAKER = 5;
    private static final int WRONG_PHIAL = 6;
    private static final int REDSTONE = 7;
    private static final int FOREIGN = 8;

    private final BasicSink sink = new BasicSink(this, CAPACITY, TIER);

    private final MachineSlots inventory = new MachineSlots(2) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return slot == SLOT_IN && stack.getItem() == ConfigItems.itemEssence
                    && (stack.getMetadata() == EMPTY || aspectIn(stack) != null);
        }

        @Override
        protected void onContentsChanged(int slot) {
            TilePhialStation.this.markDirty();
        }
    };
    private final IItemHandler pipes = this.inventory.forPipes(SLOT_OUT);

    /** false: из труб в фиалы, true: из фиалов в трубы. */
    private boolean draining;
    /** Единственный аспект, который можно разливать; null, если любой. */
    private Aspect filter;
    private int progress;

    /** Что налито в фиал, если он налит доверху. */
    @Nullable
    public static Aspect aspectIn(ItemStack phial) {
        if (phial.getItem() != ConfigItems.itemEssence || phial.getMetadata() != FILLED) {
            return null;
        }
        AspectList list = ConfigItems.itemEssence.getAspects(phial);
        Aspect[] kinds = list == null ? new Aspect[0] : list.getAspects();
        return kinds.length == 1 && kinds[0] != null && list.getAmount(kinds[0]) == BUFFER ? kinds[0] : null;
    }

    private static ItemStack filled(Aspect aspect) {
        ItemStack phial = new ItemStack(ConfigItems.itemEssence, 1, FILLED);
        ConfigItems.itemEssence.setAspects(phial, new AspectList().add(aspect, BUFFER));
        return phial;
    }

    @Override
    public void update() {
        this.sink.update();
        if (this.world == null || this.world.isRemote || this.robbed()) {
            return;
        }
        this.draw(CYCLE_TICKS / BUFFER);
        this.syncStock();
        boolean works = this.state() == WORKING;
        if (this.draining) {
            this.progress = works && this.amount == 0 ? this.progress + 1 : 0;
            if (this.progress >= CYCLE_TICKS) {
                this.progress = 0;
                this.pour();
            }
        } else if (works && this.amount >= BUFFER) {
            this.fill();
        }
        this.showWork(works);
    }

    private void fill() {
        ItemStack phial = filled(this.held);
        this.sink.useEnergy(EU_PER_PHIAL);
        this.inventory.extractItem(SLOT_IN, 1, false);
        this.put(phial);
        this.spend(BUFFER);
    }

    private void pour() {
        ItemStack phial = this.inventory.extractItem(SLOT_IN, 1, false);
        this.sink.useEnergy(EU_PER_PHIAL);
        this.held = aspectIn(phial);
        this.amount = BUFFER;
        this.put(new ItemStack(ConfigItems.itemEssence, 1, EMPTY));
        this.stockChanged();
    }

    private void put(ItemStack phial) {
        ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
        if (out.isEmpty()) {
            this.inventory.setStackInSlot(SLOT_OUT, phial);
        } else {
            out.grow(1);
        }
    }

    private boolean fits(ItemStack phial) {
        ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
        return out.isEmpty() || out.getCount() < out.getMaxStackSize()
                && ItemStack.areItemsEqual(out, phial) && ItemStack.areItemStackTagsEqual(out, phial);
    }

    private int state() {
        if (this.world.isBlockPowered(this.pos)) {
            return REDSTONE;
        }
        ItemStack in = this.inventory.getStackInSlot(SLOT_IN);
        if (this.draining) {
            if (this.amount > 0) {
                return NO_TAKER;   // следующий фиал ждёт, пока трубы заберут этот
            }
            if (in.isEmpty()) {
                return NO_PHIAL;
            }
            if (aspectIn(in) == null) {
                return WRONG_PHIAL;
            }
            if (!this.fits(new ItemStack(ConfigItems.itemEssence, 1, EMPTY))) {
                return OUTPUT_FULL;
            }
        } else {
            if (this.foreign()) {
                return FOREIGN;
            }
            if (in.isEmpty()) {
                return NO_PHIAL;
            }
            if (in.getMetadata() != EMPTY) {
                return WRONG_PHIAL;
            }
            if (this.held == null) {
                return NO_ESSENTIA;
            }
            if (!this.fits(filled(this.held))) {
                return OUTPUT_FULL;
            }
            if (this.amount < BUFFER && !this.flowing()) {
                return NO_ESSENTIA;   // набрала меньше пузырька, а труба пуста
            }
        }
        return this.sink.canUseEnergy(EU_PER_PHIAL) ? WORKING : NO_ENERGY;
    }

    /** В запасе остаток аспекта, который разливать уже не просят. */
    private boolean foreign() {
        return !this.draining && this.filter != null && this.held != null && this.held != this.filter;
    }

    @Override
    protected boolean taking() {
        ItemStack in = this.inventory.getStackInSlot(SLOT_IN);
        return !this.draining && !this.foreign() && this.amount < BUFFER && !in.isEmpty()
                && in.getMetadata() == EMPTY && !this.world.isBlockPowered(this.pos);
    }

    /** Лишний остаток станция отдаёт обратно в трубы и при розливе. */
    @Override
    protected boolean giving() {
        return this.amount > 0 && (this.draining || this.foreign());
    }

    @Override
    protected int worth(Aspect aspect) {
        return this.filter == null || this.filter == aspect ? 1 : 0;
    }

    /** ПКМ полным фиалом: разливать только этот аспект. Тем же ещё раз: любой. */
    @Nullable
    public Aspect setFilter(@Nullable Aspect aspect) {
        this.filter = aspect == this.filter ? null : aspect;
        this.askAgain();
        this.markDirty();
        return this.filter;
    }

    /** Ключ и кнопки. Запас остаётся: его дольют или отдадут. */
    public int toggleMode() {
        this.draining = !this.draining;
        this.progress = 0;
        this.markDirty();
        return this.draining ? 1 : 0;
    }

    /** Кнопки экрана: 0 розлив, 1 слив, 2 снять выбор аспекта. */
    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id == 2) {
            this.setFilter(this.filter);
            return true;
        }
        if (id < 0 || id > 2) {
            return false;
        }
        if (this.draining != (id == 1)) {
            this.toggleMode();
        }
        return true;
    }

    // ================= трубы для вещей =================

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                || super.hasCapability(capability, facing);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY
                ? CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(this.pipes)
                : super.getCapability(capability, facing);
    }

    // ================= экран =================

    public static final int OWN_HELD = 0;
    public static final int OWN_AMOUNT = 1;
    public static final int OWN_FILTER = 2;
    public static final int OWN_MODE = 3;
    public static final int OWN_PROGRESS = 4;

    @Override
    public ItemStackHandler slots() {
        return this.inventory;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{30, 36, 106, 36};
    }

    @Override
    public int[] snapshot() {
        int[] f = fields(5, this.sink.getEnergyStored(), this.state(), EU_PER_PHIAL);
        f[F_OWN + OWN_HELD] = AspectIds.of(this.held);
        f[F_OWN + OWN_AMOUNT] = this.amount;
        f[F_OWN + OWN_FILTER] = AspectIds.of(this.filter);
        f[F_OWN + OWN_MODE] = this.draining ? 1 : 0;
        f[F_OWN + OWN_PROGRESS] = this.draining ? this.progress : this.amount * CYCLE_TICKS / BUFFER;
        return f;
    }

    @Override
    public int energyCapacity() {
        return CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] f) {
        boolean drain = f[F_OWN + OWN_MODE] != 0;
        switch (f[F_STATE]) {
            case NO_PHIAL: return this.say(TextFormatting.AQUA, drain ? "no_full" : "no_empty");
            case NO_ESSENTIA: return this.say(TextFormatting.AQUA, "no_essentia");
            case OUTPUT_FULL: return this.say(TextFormatting.RED, "output_full");
            case NO_ENERGY: return this.say(TextFormatting.YELLOW, "no_energy", EU_PER_PHIAL);
            case NO_TAKER: return this.say(TextFormatting.AQUA, "no_taker");
            case WRONG_PHIAL: return this.say(TextFormatting.RED, drain ? "need_full" : "need_empty");
            case REDSTONE: return this.say(TextFormatting.RED, "redstone");
            case FOREIGN: return this.say(TextFormatting.RED, "foreign");
            default: return this.say(TextFormatting.GREEN, drain ? "pouring" : "filling");
        }
    }

    // ================= NBT =================

    @Override
    public void readCustomNBT(NBTTagCompound tag) {
        super.readCustomNBT(tag);
        if (tag.hasKey("UTInv")) {   // у дропа из-под ключа вещей нет
            this.inventory.deserializeNBT(tag.getCompoundTag("UTInv"));
        }
    }

    @Override
    public void writeCustomNBT(NBTTagCompound tag) {
        super.writeCustomNBT(tag);
        tag.setTag("UTInv", this.inventory.serializeNBT());
    }

    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
        this.sink.writeToNBT(tag);
        this.writeState(tag);
        tag.setBoolean("UTDrain", this.draining);
        tag.setString("UTFilter", this.filter == null ? "" : this.filter.getTag());
        tag.setInteger("UTProgress", this.progress);
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
        this.sink.readFromNBT(tag);
        this.readState(tag);
        this.draining = tag.getBoolean("UTDrain");
        this.filter = aspectOf(tag.getString("UTFilter"));
        this.progress = tag.getInteger("UTProgress");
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
