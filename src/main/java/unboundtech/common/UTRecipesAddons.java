package unboundtech.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;
import thaumcraft.common.config.ConfigItems;
import unboundtech.CompatIds;
import unboundtech.UTLog;
import unboundtech.common.crafting.RecipeMachinegun;
import unboundtech.common.crafting.RecipeUpgradeInfusion;
import unboundtech.compat.ModItems;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.research.UTResearch;

/**
 * Вторые рецепты с деталями METS и ASP ({@code docs/design/addon_variants.md}).
 * Обычный рецепт остаётся. Деталь аддона совершеннее, поэтому наполнение с ней
 * спокойнее, а вещь получается та же самая.
 */
public final class UTRecipesAddons {

    private UTRecipesAddons() {
    }

    /** Вызывать после исследований T3: страницы дописываются к готовым записям. */
    public static void registerMets() {
        ItemStack circuit = mets("super_circuit");
        ItemStack niobium = mets("niobium_titanium_plate");
        ItemStack titanium = mets("titanium_plate");
        ItemStack tempered = new ItemStack(UTItems.temperedIngot);
        ItemStack weave = new ItemStack(UTItems.thaumNanoweave);

        publish(UTResearch.FLUX_MACHINEGUN, "mets", variant(UTRecipesT3.fluxMachinegun, 7, null,
                weave, niobium, weave, niobium,
                IC2Handles.item("crafting", "advanced_circuit"), circuit));
        publish(UTResearch.MECHANIST_MORTAR, "mets", variant(UTRecipesT3.mechanistMortar, 7, null,
                tempered, titanium, tempered, titanium));
        publish(UTResearch.DISINTEGRATOR, "mets", variant(UTRecipesT3.disintegrator, 7, null,
                UTRecipesInfusion.anyCharge(IC2Handles.item("lapotron_crystal")),
                UTRecipesInfusion.anyCharge(mets("super_lapotron_crystal"))));

        publish(UTResearch.QUANT_VOID_PLATE, "mets", variant(UTRecipesT3.quantVoidPlate, 6, null,
                new ItemStack(ConfigItems.itemResource, 1, 16), mets("neutron_plate")));

        InfusionRecipe[] suit = UTRecipesT3.nanoThaum;
        if (suit != null) {
            InfusionRecipe[] living = new InfusionRecipe[suit.length];
            for (int i = 0; i < suit.length; i++) {
                living[i] = variant(suit[i], 4, null,
                        weave, mets("nano_living_metal"), weave, mets("nano_living_metal"));
            }
            publish(UTResearch.NANO_THAUM_ARMOR, "mets", living);
        }
    }

    public static void registerAsp() {
        ItemStack sunnarium = asp(0);
        publish(UTResearch.VOID_IRIDIUM, "asp", variant(UTRecipesT3.voidIridium, 6, asp(10)));
        publish(UTResearch.FOCUS_CHARGE, "asp", variant(UTRecipesT3.focusCharge, 1, null,
                new ItemStack(ConfigItems.itemShard, 1, 1), sunnarium));
        publish(UTResearch.PROTECTIVE_BAUBLES, "asp", variant(UTRecipesT3.resonanceAmulet, 3, null,
                new ItemStack(ConfigItems.itemShard, 1, 4), sunnarium));
        publish(UTResearch.IRIDIUM_WAND_ROD, "asp", variant(UTRecipesT3.iridiumWandRod, 6, null,
                new ItemStack(UTItems.thaumNanoweave), asp(9)));
        publish(UTResearch.ASPECT_SYNTHESIZER, "asp", variant(UTRecipesT3.aspectSynthesizer, 8, null,
                IC2Handles.item("te", "mfsu"), asp(13)));
    }

    private static ItemStack mets(String name) {
        return ModItems.item(CompatIds.METS, name);
    }

    /** Меты {@code CraftingTypes}, см. {@code ASPAspects}. */
    private static ItemStack asp(int meta) {
        return ModItems.item(CompatIds.ASP, "crafting", meta);
    }

    /**
     * Тот же рецепт с другими деталями.
     *
     * @param centre новая вещь в центре или {@code null}, если она прежняя
     * @param swaps  пары «что убрать, что положить»; пара меняет один пьедестал
     * @return {@code null}, если нет исходного рецепта или какой-то из вещей
     */
    static InfusionRecipe variant(InfusionRecipe base, int instability, ItemStack centre,
                                  ItemStack... swaps) {
        if (base == null || centre != null && centre.isEmpty()) {
            return null;
        }
        ItemStack[] parts = base.getComponents().clone();
        for (int i = 0; i < swaps.length; i += 2) {
            if (swaps[i + 1].isEmpty() || !swap(parts, swaps[i], swaps[i + 1])) {
                UTLog.warn("Addon variant of {} skipped: {} -> {} does not fit",
                        base.getResearch(), swaps[i], swaps[i + 1]);
                return null;
            }
        }
        ItemStack output = (ItemStack) base.getRecipeOutput();
        ItemStack input = centre == null ? base.getRecipeInput() : centre;
        if (base instanceof RecipeMachinegun) {
            return new RecipeMachinegun(base.getResearch(), output, instability, base.getAspects(),
                    input, parts);
        }
        if (base instanceof RecipeUpgradeInfusion) {
            return new RecipeUpgradeInfusion(base.getResearch(), output, instability,
                    base.getAspects(), input, parts);
        }
        return new InfusionRecipe(base.getResearch(), output, instability, base.getAspects(),
                input, parts);
    }

    private static boolean swap(ItemStack[] parts, ItemStack from, ItemStack to) {
        for (int i = 0; i < parts.length; i++) {
            if (ItemStack.areItemsEqual(parts[i], from)) {
                parts[i] = to.copy();
                return true;
            }
        }
        return false;
    }

    /** Рецепты в список порта, в запись страница текста и страница рецепта на каждый. */
    @SuppressWarnings("unchecked")
    private static void publish(String key, String addon, InfusionRecipe... recipes) {
        List<ResearchPage> added = new ArrayList<>();
        for (InfusionRecipe recipe : recipes) {
            if (recipe != null) {
                ThaumcraftApi.getCraftingRecipes().add(recipe);
                added.add(new ResearchPage(recipe));
            }
        }
        ResearchItem entry = ResearchCategories.getResearch(key);
        if (added.isEmpty() || entry == null) {
            return;
        }
        List<ResearchPage> pages = new ArrayList<>(java.util.Arrays.asList(entry.getPages()));
        pages.add(new ResearchPage("unboundtech.research_page." + key + "." + addon));
        pages.addAll(added);
        entry.setPages(pages.toArray(new ResearchPage[0]));
        UTLog.info("Addon variant ({}) of {}: {} recipe(s)", addon, key, added.size());
    }
}
