package unboundtech.common.crafting;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.util.NonNullList;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.registries.IForgeRegistryEntry;
import unboundtech.common.items.ItemNanoThaumChestplate;

/**
 * Флаг на нагруднике Нано-Таума. Нагрудник с флагом рядом: флаг становится на
 * мачту, прежний возвращается. Один нагрудник в сетке: флаг снимается.
 */
public class RecipeArmorBanner extends IForgeRegistryEntry.Impl<IRecipe> implements IRecipe {

    /** @return номера ячеек нагрудника и флага (-1, если флага нет) или {@code null} */
    private static int[] scan(InventoryCrafting inv) {
        int chest = -1;
        int banner = -1;
        for (int i = 0; i < inv.getSizeInventory(); i++) {
            ItemStack stack = inv.getStackInSlot(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (chest < 0 && stack.getItem() instanceof ItemNanoThaumChestplate) {
                chest = i;
            } else if (banner < 0 && ItemNanoThaumChestplate.isBanner(stack)) {
                banner = i;
            } else {
                return null;
            }
        }
        boolean works = chest >= 0 && (banner >= 0
                || !ItemNanoThaumChestplate.banner(inv.getStackInSlot(chest)).isEmpty());
        return works ? new int[]{chest, banner} : null;
    }

    @Override
    public boolean matches(InventoryCrafting inv, World world) {
        return !RecipeVisEdge.isTemplate(inv) && scan(inv) != null;
    }

    @Override
    public ItemStack getCraftingResult(InventoryCrafting inv) {
        int[] found = scan(inv);
        if (found == null) {
            return ItemStack.EMPTY;
        }
        ItemStack result = inv.getStackInSlot(found[0]).copy();
        result.setCount(1);
        ItemNanoThaumChestplate.setBanner(result,
                found[1] < 0 ? ItemStack.EMPTY : inv.getStackInSlot(found[1]));
        return result;
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(InventoryCrafting inv) {
        NonNullList<ItemStack> left = ForgeHooks.defaultRecipeGetRemainingItems(inv);
        int[] found = scan(inv);
        if (found != null) {
            left.set(found[0], ItemNanoThaumChestplate.banner(inv.getStackInSlot(found[0])));
        }
        return left;
    }

    @Override
    public boolean canFit(int width, int height) {
        return width * height >= 1;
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
