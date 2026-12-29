package unboundtech.common.rift;

import baubles.api.BaublesApi;
import baubles.api.cap.IBaublesItemHandler;
import ic2.api.item.ElectricItem;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;

/** Заряд того, что на игроке и под рукой: броня, бижутерия, панель и вторая рука. */
public final class WornPower {

    private WornPower() {
    }

    private static List<ItemStack> worn(EntityPlayer player) {
        List<ItemStack> found = new ArrayList<>(player.inventory.armorInventory);
        found.addAll(player.inventory.offHandInventory);
        found.addAll(player.inventory.mainInventory.subList(0, InventoryPlayer.getHotbarSize()));
        IBaublesItemHandler baubles = BaublesApi.getBaublesHandler(player);
        for (int slot = 0; baubles != null && slot < baubles.getSlots(); slot++) {
            found.add(baubles.getStackInSlot(slot));
        }
        found.removeIf(stack -> stack.isEmpty() || ElectricItem.manager.getMaxCharge(stack) <= 0);
        return found;
    }

    /** Забирает не больше {@code limit}; возвращает, сколько вышло на деле. */
    public static double drain(EntityPlayer player, double limit) {
        double taken = 0;
        for (ItemStack stack : worn(player)) {
            taken += ElectricItem.manager.discharge(stack, limit - taken,
                    Integer.MAX_VALUE, true, false, false);
            if (taken >= limit) {
                break;
            }
        }
        return taken;
    }

    public static double charge(EntityPlayer player, double limit) {
        double given = 0;
        for (ItemStack stack : worn(player)) {
            given += ElectricItem.manager.charge(stack, limit - given,
                    Integer.MAX_VALUE, true, false);
            if (given >= limit) {
                break;
            }
        }
        return given;
    }
}
