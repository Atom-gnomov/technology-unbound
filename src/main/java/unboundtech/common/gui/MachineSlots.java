package unboundtech.common.gui;

import net.minecraft.item.ItemStack;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;

/**
 * Ячейки машины. {@link ItemStackHandler} проверку {@code isItemValid} при
 * вставке не зовёт, и воронка клала бы что угодно, поэтому она вшита сюда.
 */
public abstract class MachineSlots extends ItemStackHandler {

    protected MachineSlots(int size) {
        super(size);
    }

    @Override
    public abstract boolean isItemValid(int slot, ItemStack stack);

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return this.isItemValid(slot, stack) ? super.insertItem(slot, stack, simulate) : stack;
    }

    /**
     * Вид для труб и воронок.
     *
     * @param output ячейка, из которой можно забирать; -1, если таких нет
     */
    public IItemHandler forPipes(int output) {
        return new IItemHandler() {
            @Override
            public int getSlots() {
                return MachineSlots.this.getSlots();
            }

            @Override
            public ItemStack getStackInSlot(int slot) {
                return MachineSlots.this.getStackInSlot(slot);
            }

            @Override
            public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
                return MachineSlots.this.insertItem(slot, stack, simulate);
            }

            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return slot == output
                        ? MachineSlots.this.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
            }

            @Override
            public int getSlotLimit(int slot) {
                return MachineSlots.this.getSlotLimit(slot);
            }
        };
    }
}
