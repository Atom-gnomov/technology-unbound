package unboundtech.common.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.items.SlotItemHandler;
import unboundtech.common.tiles.TileMachine;

/**
 * Контейнер экрана машины (ХФ-7): возит снимок {@link TileMachine} на клиент
 * через sendWindowProperty (первую посылку целиком, дальше изменения) и держит
 * ячейки, если они у машины есть.
 */
public class ContainerMachine extends Container {

    /** Инвентарь игрока на экране с ячейками. */
    public static final int PLAYER_X = 11;
    public static final int PLAYER_Y = 107;
    public static final int HOTBAR_Y = 165;

    private final TileMachine tile;
    private final int machineSlots;
    private int[] last;

    public ContainerMachine(TileMachine tile, EntityPlayer player) {
        this.tile = tile;
        ItemStackHandler slots = tile.slots();
        this.machineSlots = slots == null ? 0 : slots.getSlots();
        if (slots == null) {
            return;
        }
        int[] places = tile.slotPlaces();
        for (int i = 0; i < this.machineSlots; i++) {
            this.addSlotToContainer(new MachineSlot(slots, i, places[2 * i], places[2 * i + 1]));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlotToContainer(new Slot(player.inventory, 9 + col + row * 9,
                        PLAYER_X + col * 18, PLAYER_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            this.addSlotToContainer(new Slot(player.inventory, col, PLAYER_X + col * 18, HOTBAR_Y));
        }
    }

    /**
     * Ячейка машины. {@link SlotItemHandler} ради проверки на миг опустошает
     * хранилище, а о стопке, изменённой на месте, ему не сообщает. Здесь
     * наоборот: проверка ничего не трогает, а о каждом изменении машина знает.
     */
    private static final class MachineSlot extends SlotItemHandler {

        MachineSlot(IItemHandler slots, int index, int x, int y) {
            super(slots, index, x, y);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            return !stack.isEmpty()
                    && this.getItemHandler().isItemValid(this.getSlotIndex(), stack);
        }

        @Override
        public int getItemStackLimit(ItemStack stack) {
            return Math.min(this.getSlotStackLimit(), stack.getMaxStackSize());
        }

        @Override
        public void onSlotChanged() {
            ((ItemStackHandler) this.getItemHandler())
                    .setStackInSlot(this.getSlotIndex(), this.getStack());
        }
    }

    public TileMachine getTile() {
        return this.tile;
    }

    /**
     * Слотов нет — ванильный slotClick на пустом списке кидает
     * IndexOutOfBoundsException от враждебного пакета (ревью #17):
     * клики по слотам глушим, наружный клик (-999) остаётся ванили.
     */
    @Override
    public ItemStack slotClick(int slotId, int dragType,
                               net.minecraft.inventory.ClickType type,
                               EntityPlayer player) {
        // В-2 ревью #24: ваниль не проверяет границы — глушим и клики
        // мимо списка слотов (у безслотовых это любые slotId >= 0)
        if (slotId >= 0 && slotId >= this.inventorySlots.size()) {
            return ItemStack.EMPTY;
        }
        return super.slotClick(slotId, dragType, type, player);
    }

    /**
     * Кнопки экранов машин без своего пакета: клиент шлёт ванильный
     * CPacketEnchantItem, тайл-{@link IMachineButtons} валидирует id.
     */
    @Override
    public boolean enchantItem(EntityPlayer player, int id) {
        return this.tile instanceof IMachineButtons
                && ((IMachineButtons) this.tile).onButton(player, id);
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        // до ЦЕНТРА блока: BlockPos.add(0.5,...) флорит в no-op (ревью №6)
        return !this.tile.isInvalid()
                && player.getDistanceSq(this.tile.getPos().getX() + 0.5,
                        this.tile.getPos().getY() + 0.5,
                        this.tile.getPos().getZ() + 0.5) <= 64.0;
    }

    // Первую посылку целиком делает ванильный super.addListener ->
    // detectAndSendChanges: путь last == null шлёт всё (ревью №4).

    /**
     * ⚠️ SPacketWindowProperty возит value КАК SHORT (ревью №1): буфер
     * двигателя 40 000 EU в него не влезает. Каждое поле едет парой
     * свойств — 2i младшие 16 бит, 2i+1 старшие; клиент склеивает.
     */
    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int[] fields = this.tile.snapshot();
        if (this.last == null || this.last.length != fields.length) {
            this.last = new int[fields.length];
            java.util.Arrays.fill(this.last, Integer.MIN_VALUE);
        }
        for (int i = 0; i < fields.length; i++) {
            if (fields[i] != this.last[i]) {
                for (IContainerListener listener : this.listeners) {
                    listener.sendWindowProperty(this, 2 * i,
                            fields[i] & 0xFFFF);
                    listener.sendWindowProperty(this, 2 * i + 1,
                            fields[i] >>> 16);
                }
                this.last[i] = fields[i];
            }
        }
    }

    /** Клиентский кэш половинок для склейки (индексы полей, не свойств). */
    private int[] loHalves = new int[0];
    private int[] hiHalves = new int[0];

    @Override
    @SideOnly(Side.CLIENT)
    public void updateProgressBar(int id, int data) {
        int field = id / 2;
        if (field >= this.loHalves.length) {
            this.loHalves = java.util.Arrays.copyOf(this.loHalves, field + 1);
            this.hiHalves = java.util.Arrays.copyOf(this.hiHalves, field + 1);
        }
        if ((id & 1) == 0) {
            this.loHalves[field] = data & 0xFFFF;
        } else {
            this.hiHalves[field] = data & 0xFFFF;
        }
        this.tile.acceptField(field,
                (this.hiHalves[field] << 16) | this.loHalves[field]);
    }

    /** Shift-клик: из машины в инвентарь, из инвентаря в первую подходящую ячейку. */
    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = index < 0 || index >= this.inventorySlots.size()
                ? null : this.inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getStack();
        ItemStack before = stack.copy();
        if (index < this.machineSlots) {
            this.mergeItemStack(stack, this.machineSlots, this.inventorySlots.size(), true);
        } else {
            for (int i = 0; i < this.machineSlots && !stack.isEmpty(); i++) {
                if (this.inventorySlots.get(i).isItemValid(stack)) {
                    this.mergeItemStack(stack, i, i + 1, false);
                }
            }
        }
        if (stack.getCount() == before.getCount()) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.putStack(ItemStack.EMPTY);
        } else {
            slot.onSlotChanged();
        }
        slot.onTake(player, stack);
        return before;
    }
}
