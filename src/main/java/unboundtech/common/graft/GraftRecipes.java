package unboundtech.common.graft;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigItems;
import unboundtech.CompatIds;
import unboundtech.common.UTItems;
import unboundtech.compat.ModItems;
import unboundtech.research.UTResearch;

/** Рецепты скрещивания: по одному на каждую вещь аддона, которая нашлась в реестре. */
public final class GraftRecipes {

    private GraftRecipes() {
    }

    public static List<RecipeGraft> mets() {
        List<RecipeGraft> made = new ArrayList<>();
        ItemStack plate = new ItemStack(UTItems.quantVoidPlate);
        ItemStack weave = new ItemStack(UTItems.thaumNanoweave);
        ItemStack coil = new ItemStack(UTItems.visCoil);
        ItemStack crystal = new ItemStack(UTItems.visCrystal);

        cross(made, CompatIds.METS, "advanced_iridium_sword", Graft.HOLLOW_EDGE, 9,
                new AspectList().add(Aspect.VOID, 48).add(Aspect.WEAPON, 32)
                        .add(Aspect.HUNGER, 24).add(Aspect.MAGIC, 24),
                plate, shard(5), plate, new ItemStack(ConfigItems.itemResource, 1, 16));
        for (String gun : new String[]{"electric_submachine_gun", "advanced_electric_submachine_gun",
                "tactical_laser_submachine_gun"}) {
            cross(made, CompatIds.METS, gun, Graft.SPARK_BARREL, 6,
                    new AspectList().add(Aspect.ENERGY, 32).add(Aspect.WEAPON, 24).add(Aspect.MAGIC, 24),
                    coil, weave, coil, new ItemStack(UTItems.chargedSpark));
        }
        cross(made, CompatIds.METS, "nano_bow", Graft.STILL_STRING, 6,
                new AspectList().add(Aspect.AIR, 32).add(Aspect.FLIGHT, 24).add(Aspect.MAGIC, 24),
                weave, shard(0), weave, crystal);
        for (String chest : new String[]{"heavy_quantum_chest", "advanced_quantum_chest"}) {
            cross(made, CompatIds.METS, chest, Graft.VOID_LINING, 10,
                    new AspectList().add(Aspect.VOID, 48).add(Aspect.ARMOR, 40).add(Aspect.MAGIC, 40),
                    plate, crystal, plate, weave);
        }
        cross(made, CompatIds.METS, "electric_shield", Graft.FLUX_MIRROR, 6,
                new AspectList().add(Aspect.ARMOR, 32).add(Aspect.ENERGY, 32).add(Aspect.EXCHANGE, 16),
                coil, new ItemStack(UTItems.temperedIngot), coil, crystal);
        return made;
    }

    public static List<RecipeGraft> asp() {
        List<RecipeGraft> made = new ArrayList<>();
        for (String helmet : new String[]{"advancedsolarhelmet", "hybridsolarhelmet",
                "ultimatesolarhelmet"}) {
            cross(made, CompatIds.ASP, helmet, Graft.SUN_STILL, 6,
                    new AspectList().add(Aspect.LIGHT, 32).add(Aspect.MAGIC, 32).add(Aspect.AURA, 16),
                    new ItemStack(UTItems.visCrystal), new ItemStack(UTItems.visCoil),
                    new ItemStack(ConfigItems.itemResource, 1, 1), new ItemStack(UTItems.thaumNanoweave));
        }
        return made;
    }

    /** Мутация одна на всех: в центр годится любая скрещённая вещь, на странице нарисована первая. */
    @SuppressWarnings("unchecked")
    public static RecipeGraft mutation(RecipeGraft first) {
        ItemStack shown = first.getRecipeInput().copy();
        shown.setTagInfo(Graft.TAG, ((net.minecraft.nbt.NBTBase)
                ((Object[]) first.getRecipeOutput())[1]).copy());
        ItemStack flesh = new ItemStack(UTItems.glowingFlesh);
        RecipeGraft recipe = RecipeGraft.mutation(UTResearch.MACHINE_MUTATION, 12,
                new AspectList().add(Aspect.TAINT, 48).add(Aspect.EXCHANGE, 32)
                        .add(Aspect.FLESH, 24).add(Aspect.MAGIC, 24),
                shown, flesh, new ItemStack(ConfigItems.itemResource, 1, 12),
                flesh.copy(), new ItemStack(ConfigItems.itemResource, 1, 11));
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        return recipe;
    }

    @SuppressWarnings("unchecked")
    private static void cross(List<RecipeGraft> made, String mod, String name, Graft graft,
                              int instability, AspectList aspects, ItemStack... parts) {
        ItemStack machine = ModItems.item(mod, name, OreDictionary.WILDCARD_VALUE);
        if (machine.isEmpty()) {
            return;
        }
        for (int i = 0; i < parts.length; i++) {
            parts[i] = parts[i].copy();
        }
        RecipeGraft recipe = RecipeGraft.cross(UTResearch.CROSSED_MACHINES, graft, instability, aspects,
                machine, parts);
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        made.add(recipe);
    }

    private static ItemStack shard(int meta) {
        return new ItemStack(ConfigItems.itemShard, 1, meta);
    }
}
