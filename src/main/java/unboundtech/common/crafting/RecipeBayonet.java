package unboundtech.common.crafting;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.registries.IForgeRegistryEntry;
import unboundtech.common.items.Bayonet;
import unboundtech.common.items.ItemFluxArquebus;

/**
 * Штык (`bayonet_arquebus.md` §4.1). Аркебуза и меч дают аркебузу со штыком,
 * она же и ключ IC2 дают аркебузу, а меч остаётся в сетке на её месте.
 */
public class RecipeBayonet extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {

    /** Аркебуза и ровно один предмет к ней, либо null. */
    private static ItemStack[] pair(InventoryCrafting inv) {
        ItemStack gun = ItemStack.EMPTY;
        ItemStack other = ItemStack.EMPTY;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (gun.isEmpty() && stack.getItem() instanceof ItemFluxArquebus) {
                gun = stack;
            } else if (other.isEmpty()) {
                other = stack;
            } else {
                return null;
            }
        }
        return gun.isEmpty() || other.isEmpty() ? null : new ItemStack[]{gun, other};
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        return !RecipeVisEdge.isTemplate(inv) && !this.getCraftingResult(inv).isEmpty();
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        ItemStack[] pair = pair(inv);
        if (pair == null) {
            return ItemStack.EMPTY;
        }
        if (Bayonet.isFixed(pair[0])) {
            return RecipeVisEdge.isWrench(pair[1]) ? Bayonet.detach(pair[0]) : ItemStack.EMPTY;
        }
        return Bayonet.accepts(pair[1]) ? Bayonet.fix(pair[0], pair[1]) : ItemStack.EMPTY;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
        NonNullList<ItemStack> left = NonNullList.withSize(inv.getSizeInventory(), ItemStack.EMPTY);
        ItemStack[] pair = pair(inv);
        if (pair == null || !Bayonet.isFixed(pair[0])) {
            return left;   // меч уже внутри аркебузы, возвращать нечего
        }
        for (int i = 0; i < left.size(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack == pair[0]) {
                left.set(i, Bayonet.blade(stack));
            } else if (stack == pair[1]) {
                ItemStack wrench = stack.copy();
                wrench.setCount(1);
                left.set(i, wrench);
            } else {
                left.set(i, ForgeHooks.getContainerItem(stack));
            }
        }
        return left;
    }

    @Override
    public boolean canFit(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public ItemStack getRecipeOutput() {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean isDynamic() {
        return true;
    }
}
