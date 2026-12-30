package unboundtech.common.graft;

import java.util.ArrayList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagByte;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.world.World;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;

/**
 * Наполнение, которое ставит метку на саму вещь в центре: матрица ТК умеет это
 * сама, если результат рецепта задан парой «ключ, тег».
 */
public final class RecipeGraft extends InfusionRecipe {

    /** {@code null}: мутация, она берёт любую уже скрещённую вещь. */
    private final Graft graft;

    private RecipeGraft(String research, Object[] output, Graft graft, int instability,
                        AspectList aspects, ItemStack central, ItemStack[] components) {
        super(research, output, instability, aspects, central, components);
        this.graft = graft;
    }

    public static RecipeGraft cross(String research, Graft graft, int instability,
                                    AspectList aspects, ItemStack central, ItemStack... components) {
        return new RecipeGraft(research, new Object[]{Graft.TAG, new NBTTagString(graft.id())}, graft,
                instability, aspects, central, components);
    }

    /** @param shown какую вещь нарисовать в центре страницы */
    public static RecipeGraft mutation(String research, int instability, AspectList aspects,
                                       ItemStack shown, ItemStack... components) {
        return new RecipeGraft(research, new Object[]{Graft.MUTATED, new NBTTagByte((byte) 1)}, null,
                instability, aspects, shown, components);
    }

    @Override
    public boolean matches(ArrayList<ItemStack> input, ItemStack central, World world,
                           EntityPlayer player) {
        if (this.graft == null) {
            return Graft.of(central) != null && !Graft.mutated(central)
                    && super.matches(input, this.getRecipeInput(), world, player);
        }
        return Graft.of(central) == null && super.matches(input, central, world, player);
    }
}
