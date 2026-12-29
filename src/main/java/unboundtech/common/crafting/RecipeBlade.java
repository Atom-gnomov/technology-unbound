package unboundtech.common.crafting;

import java.util.ArrayList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;

/** Клинок из ихориевого меча: режим и весь NBT остаются прежними. */
public final class RecipeBlade extends InfusionRecipe {

    public RecipeBlade(String research, ItemStack output, int instability, AspectList aspects,
                       ItemStack central, ItemStack[] components) {
        super(research, output, instability, aspects, central, components);
    }

    /** Меч годится в любом режиме, а режим у него в мете. */
    @Override
    public boolean matches(ArrayList<ItemStack> input, ItemStack central, World world,
                           EntityPlayer player) {
        if (central.getItem() != this.getRecipeInput().getItem()) {
            return false;
        }
        ItemStack any = central.copy();
        any.setItemDamage(this.getRecipeInput().getMetadata());
        return super.matches(input, any, world, player);
    }

    @Override
    public Object getRecipeOutput(ItemStack input) {
        ItemStack output = ((ItemStack) this.recipeOutput).copy();
        if (input != null && !input.isEmpty()) {
            output.setItemDamage(input.getMetadata());
            if (input.hasTagCompound()) {
                output.setTagCompound(input.getTagCompound().copy());
            }
        }
        return output;
    }
}
