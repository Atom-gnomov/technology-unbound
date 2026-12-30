package unboundtech.compat.asp;

import ic2.api.recipe.IMachineRecipeManager;
import ic2.api.recipe.IRecipeInput;
import ic2.api.recipe.MachineRecipe;
import ic2.api.recipe.Recipes;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import unboundtech.UTLog;

/**
 * Молекулярный Преобразователь ASP. Самого ASP в зависимостях сборки нет,
 * поэтому его список рецептов достаём рефлексией, а читаем через API IC2,
 * от которого он унаследован. ASP не нашёлся или переменился: WARN, и листов нет.
 */
public final class Transformer {

    private static final String MANAGER = "com.chocohead.advsolar.IMolecularTransformerRecipeManager";

    private Transformer() {
    }

    private static Object manager() throws ReflectiveOperationException {
        return Class.forName(MANAGER).getField("RECIPES").get(null);
    }

    /** Всё, что преобразователь уже умеет делать. */
    public static List<ItemStack> products() {
        List<ItemStack> made = new ArrayList<>();
        try {
            for (MachineRecipe<?, ?> recipe : ((IMachineRecipeManager<?, ?, ?>) manager()).getRecipes()) {
                if (recipe.getOutput() instanceof ItemStack) {
                    made.add((ItemStack) recipe.getOutput());
                }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            UTLog.warn("Molecular Transformer recipes not readable: {}", e.toString());
        }
        return made;
    }

    /** Один вход, один выход, цена в EU: другого преобразователь не понимает. */
    public static boolean add(ItemStack input, int eu, ItemStack output) {
        try {
            Method add = Class.forName(MANAGER).getMethod("addRecipe", IRecipeInput.class, int.class,
                    ItemStack.class, boolean.class);
            return (Boolean) add.invoke(manager(), Recipes.inputFactory.forStack(input), eu, output, false);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            UTLog.warn("Molecular Transformer recipe for {} not added: {}", output, e.toString());
            return false;
        }
    }

    public static boolean same(ItemStack made, ItemStack stack) {
        return OreDictionary.itemMatches(made, stack, false);
    }
}
