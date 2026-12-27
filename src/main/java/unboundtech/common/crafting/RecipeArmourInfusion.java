package unboundtech.common.crafting;

import ic2.api.item.ElectricItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;

/** Наполнение, которое переносит на новую броню зачарования, руническое усиление, имя и заряд прежней. */
public final class RecipeArmourInfusion extends InfusionRecipe {

    /** Последний ключ: уровень рунического усиления ТК ({@code InfusionRunicAugmentRecipe}). */
    private static final String[] KEPT = {"ench", "display", "RS.HARDEN"};

    public RecipeArmourInfusion(String research, ItemStack output, int instability, AspectList aspects,
                           ItemStack central, ItemStack[] components) {
        super(research, output, instability, aspects, central, components);
    }

    @Override
    public Object getRecipeOutput(ItemStack input) {
        ItemStack output = ((ItemStack) this.recipeOutput).copy();
        if (input == null || input.isEmpty() || !input.hasTagCompound()) {
            return output;
        }
        NBTTagCompound from = input.getTagCompound();
        for (String key : KEPT) {
            if (from.hasKey(key)) {
                output.setTagInfo(key, from.getTag(key).copy());
            }
        }
        double charge = ElectricItem.manager.getCharge(input);
        if (charge > 0.0) {
            ElectricItem.manager.charge(output, charge, Integer.MAX_VALUE, true, false);
        }
        return output;
    }
}
