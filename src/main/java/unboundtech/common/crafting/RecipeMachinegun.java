package unboundtech.common.crafting;

import java.util.ArrayList;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import thaumcraft.api.aspects.AspectList;
import unboundtech.common.items.Bayonet;

/** Пулемёт из аркебузы. Со штыком не берётся: меч в центре алтаря пропал бы вместе с ней. */
public final class RecipeMachinegun extends RecipeUpgradeInfusion {

    public RecipeMachinegun(String research, ItemStack output, int instability, AspectList aspects,
                            ItemStack central, ItemStack[] components) {
        super(research, output, instability, aspects, central, components);
    }

    @Override
    public boolean matches(ArrayList<ItemStack> input, ItemStack central, World world,
                           EntityPlayer player) {
        return !Bayonet.isFixed(central) && super.matches(input, central, world, player);
    }
}
