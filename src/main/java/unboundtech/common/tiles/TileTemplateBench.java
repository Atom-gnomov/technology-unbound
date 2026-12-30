package unboundtech.common.tiles;

import javax.annotation.Nullable;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.SoundCategory;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextFormatting;
import net.minecraftforge.items.ItemStackHandler;
import unboundtech.common.Transmutation;
import unboundtech.common.gui.IMachineButtons;
import unboundtech.common.gui.MachineSlots;
import unboundtech.common.items.ItemElectricScribingTools;

/**
 * Стол Шаблонов ({@code template_bench.md}): образец, бумага и двадцать очков
 * заряда дают лист, который понимает преобразователь ASP. Сам стол тока не
 * берёт, вместо буфера он показывает заряд вставленной чернильницы.
 */
public class TileTemplateBench extends TileMachine implements ITickable, IMachineButtons {

    /** Очки чернильницы за лист, тысяча EU. */
    public static final int INK_POINTS = 20;
    public static final int WRITE_TICKS = 40;

    public static final int SLOT_PAPER = 0;
    public static final int SLOT_INK = 1;
    public static final int SLOT_SAMPLE = 2;
    public static final int SLOT_OUT = 3;

    public static final int OWN_PROGRESS = 0;
    /** Номер листа плюс один; ноль, если писать нечего. */
    public static final int OWN_KIND = 1;

    private static final int NO_SAMPLE = 1;
    private static final int NO_PAPER = 2;
    private static final int NO_INK = 3;
    private static final int NO_CHARGE = 4;
    private static final int OUTPUT_FULL = 5;
    private static final int UNKNOWN = 6;
    private static final int ICHOR = 7;
    private static final int TREASURE = 8;
    private static final int CRYSTAL = 9;
    private static final int KNOWN = 10;

    private final MachineSlots inventory = new MachineSlots(4) {
        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            boolean paper = stack.getItem() == Items.PAPER;
            boolean ink = stack.getItem() instanceof ItemElectricScribingTools;
            return slot == SLOT_PAPER ? paper : slot == SLOT_INK ? ink : slot == SLOT_SAMPLE && !paper && !ink;
        }

        /** Образец нужен один, хоть стопку принесите. */
        @Override
        public int getSlotLimit(int slot) {
            return slot == SLOT_SAMPLE ? 1 : super.getSlotLimit(slot);
        }

        @Override
        protected void onContentsChanged(int slot) {
            TileTemplateBench.this.changed();
        }
    };

    /** Тиков до готового листа; ноль, если никто не пишет. */
    private int writing;

    private void changed() {
        this.markDirty();
        if (this.world != null && !this.world.isRemote) {
            IBlockState state = this.world.getBlockState(this.pos);
            this.world.notifyBlockUpdate(this.pos, state, state, 2);   // образец и бумагу видно на доске
        }
    }

    @Override
    public void update() {
        if (this.world.isRemote) {
            return;
        }
        this.showWork(this.writing > 0);
        if (this.writing == 0 || this.robbed()) {
            return;
        }
        int kind = this.judge();
        if (this.state(kind) != WORKING) {
            this.writing = 0;
        } else if (--this.writing == 0) {
            this.finish(Transmutation.values()[kind]);
        }
    }

    private void finish(Transmutation kind) {
        ItemStack ink = this.inventory.getStackInSlot(SLOT_INK);
        ink.setItemDamage(ink.getItemDamage() + INK_POINTS);
        this.inventory.extractItem(SLOT_PAPER, 1, false);
        ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
        if (out.isEmpty()) {
            this.inventory.setStackInSlot(SLOT_OUT, kind.sheet());
        } else {
            out.grow(1);
        }
        this.changed();
    }

    private int judge() {
        ItemStack sample = this.inventory.getStackInSlot(SLOT_SAMPLE);
        return sample.isEmpty() ? Transmutation.UNKNOWN : Transmutation.judge(sample);
    }

    private int state(int kind) {
        if (this.inventory.getStackInSlot(SLOT_SAMPLE).isEmpty()) {
            return NO_SAMPLE;
        }
        switch (kind) {
            case Transmutation.UNKNOWN: return UNKNOWN;
            case Transmutation.ICHOR: return ICHOR;
            case Transmutation.TREASURE: return TREASURE;
            case Transmutation.CRYSTAL: return CRYSTAL;
            case Transmutation.KNOWN: return KNOWN;
            default: break;
        }
        ItemStack ink = this.inventory.getStackInSlot(SLOT_INK);
        ItemStack out = this.inventory.getStackInSlot(SLOT_OUT);
        if (this.inventory.getStackInSlot(SLOT_PAPER).isEmpty()) {
            return NO_PAPER;
        }
        if (ink.isEmpty()) {
            return NO_INK;
        }
        if (ink.getMaxDamage() - ink.getItemDamage() < INK_POINTS) {
            return NO_CHARGE;
        }
        return out.isEmpty() || out.getMetadata() == kind && out.getCount() < out.getMaxStackSize()
                ? WORKING : OUTPUT_FULL;
    }

    /** Кнопка «Записать». */
    @Override
    public boolean onButton(EntityPlayer player, int id) {
        if (id != 0 || this.writing > 0 || this.state(this.judge()) != WORKING) {
            return false;
        }
        this.writing = WRITE_TICKS;
        this.world.playSound(null, this.pos, thaumcraft.common.lib.TCSounds.WRITE, SoundCategory.BLOCKS, 0.6F, 1.0F);
        return true;
    }

    /** Чернильница из руки ложится в держатель, если он пуст. */
    public boolean placeInk(EntityPlayer player, net.minecraft.util.EnumHand hand) {
        ItemStack held = player.getHeldItem(hand);
        if (!this.inventory.isItemValid(SLOT_INK, held) || !this.inventory.getStackInSlot(SLOT_INK).isEmpty()) {
            return false;
        }
        player.setHeldItem(hand, this.inventory.insertItem(SLOT_INK, held, false));
        return true;
    }

    /** Что лежит на доске: для отрисовки. */
    public ItemStack sample() {
        return this.inventory.getStackInSlot(SLOT_SAMPLE);
    }

    // ================= экран =================

    @Override
    public int[] snapshot() {
        ItemStack ink = this.inventory.getStackInSlot(SLOT_INK);
        double charge = ink.isEmpty() ? 0 : ic2.api.item.ElectricItem.manager.getCharge(ink);
        int kind = this.judge();
        int[] fields = fields(2, charge, this.state(kind),
                (int) (INK_POINTS * ItemElectricScribingTools.EU_PER_POINT));
        fields[F_OWN + OWN_PROGRESS] = this.writing == 0 ? 0 : WRITE_TICKS - this.writing;
        fields[F_OWN + OWN_KIND] = Math.max(0, kind + 1);
        return fields;
    }

    @Override
    public int energyCapacity() {
        return (int) ItemElectricScribingTools.CAPACITY;
    }

    @Override
    protected ITextComponent describe(int[] fields) {
        switch (fields[F_STATE]) {
            case NO_SAMPLE: return this.say(TextFormatting.GRAY, "no_sample");
            case NO_PAPER: return this.say(TextFormatting.GRAY, "no_paper");
            case NO_INK: return this.say(TextFormatting.GRAY, "no_ink");
            case NO_CHARGE: return this.say(TextFormatting.RED, "no_charge");
            case OUTPUT_FULL: return this.say(TextFormatting.YELLOW, "output_full");
            case UNKNOWN: return this.say(TextFormatting.RED, "unknown");
            case ICHOR: return this.say(TextFormatting.RED, "ichor");
            case TREASURE: return this.say(TextFormatting.RED, "treasure");
            case CRYSTAL: return this.say(TextFormatting.RED, "crystal");
            case KNOWN: return this.say(TextFormatting.RED, "known");
            default: return this.say(TextFormatting.GREEN,
                    fields[F_OWN + OWN_PROGRESS] > 0 ? "writing" : "ready");
        }
    }

    @Nullable
    @Override
    public ItemStackHandler slots() {
        return this.inventory;
    }

    @Override
    public int[] slotPlaces() {
        return new int[]{34, 24, 34, 48, 62, 36, 144, 36};
    }

    // ================= сохранение =================

    /** Ключ снимает стол пустым: вещи из него выпадают рядом. */
    @Override
    public void writeWrenchNBT(NBTTagCompound tag) {
    }

    @Override
    public void readWrenchNBT(NBTTagCompound tag) {
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        tag.setTag("Items", this.inventory.serializeNBT());
        tag.setInteger("Writing", this.writing);
        return super.writeToNBT(tag);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        this.inventory.deserializeNBT(tag.getCompoundTag("Items"));
        this.writing = tag.getInteger("Writing");
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return this.writeToNBT(new NBTTagCompound());
    }

    @Override
    public SPacketUpdateTileEntity getUpdatePacket() {
        return new SPacketUpdateTileEntity(this.pos, 0, this.getUpdateTag());
    }

    @Override
    public void onDataPacket(NetworkManager net, SPacketUpdateTileEntity packet) {
        this.readFromNBT(packet.getNbtCompound());
    }
}
