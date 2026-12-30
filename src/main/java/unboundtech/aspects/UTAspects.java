package unboundtech.aspects;

import net.minecraft.block.Block;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.ShapedArcaneRecipe;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.ItemResource;
import unboundtech.UTLog;
import unboundtech.common.UTBlocks;
import unboundtech.common.UTItems;
import unboundtech.common.UTRecipes;
import unboundtech.common.UTRecipesT3;
import unboundtech.compat.ic2.IC2Handles;

/**
 * Регистрация аспектов НАШИХ объектов.
 *
 * Канон {@code docs/design/04_systems/aspect_economy.md} §5 требует применять
 * формулу к нашим предметам «обязательно, все без исключения». Без явной
 * регистрации Таумкрафт вывел бы аспекты сам
 * ({@code ThaumcraftCraftingManager.generateTags} разбирает арканные,
 * тигельные и инфузионные рецепты) — но по СВОИМ правилам, а не по нашей
 * формуле, и числа карточек оказались бы фикцией.
 *
 * Вызывается из postInit ПОСЛЕ {@link UTRecipes} (нужны сами рецепты) и
 * ПОСЛЕ аспектов IC2 (нужны аспекты компонентов).
 */
public final class UTAspects {

    private UTAspects() {
    }

    /** `template_bench.md` §7: лист подсказывает, о каком материале он. */
    public static void registerTemplates() {
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.templateBench), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.METAL, 6).add(thaumcraft.api.aspects.Aspect.MIND, 4)
                .add(thaumcraft.api.aspects.Aspect.TREE, 3).add(thaumcraft.api.aspects.Aspect.ORDER, 2));
        thaumcraft.api.aspects.Aspect[] subjects = {thaumcraft.api.aspects.Aspect.EXCHANGE,
                thaumcraft.api.aspects.Aspect.MAGIC, thaumcraft.api.aspects.Aspect.ENERGY,
                thaumcraft.api.aspects.Aspect.VOID};
        for (int kind = 0; kind < subjects.length; kind++) {
            ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.transmutationSheet, 1, kind), new AspectList()
                    .add(thaumcraft.api.aspects.Aspect.MIND, 3).add(thaumcraft.api.aspects.Aspect.TREE, 2)
                    .add(subjects[kind], 1));
        }
    }

    public static void register() {
        int registered = 0;
        registered += registerTemperedTier();
        registered += fromArcane(UTBlocks.aethericEngine, UTRecipes.aethericEngine,
                AspectFormula.Process.MACHINE_ASSEMBLY, "aetheric_engine");
        registered += fromArcane(UTBlocks.phialStation, unboundtech.common.UTRecipesT2.phialStation,
                AspectFormula.Process.MACHINE_ASSEMBLY, "phial_station");
        registered += fromArcane(UTBlocks.essentiaBurner, unboundtech.common.UTRecipesT2.essentiaBurner,
                AspectFormula.Process.MACHINE_ASSEMBLY, "essentia_burner");
        thaumcraft.api.aspects.Aspect[] primals = {thaumcraft.api.aspects.Aspect.AIR,
                thaumcraft.api.aspects.Aspect.FIRE, thaumcraft.api.aspects.Aspect.WATER,
                thaumcraft.api.aspects.Aspect.EARTH, thaumcraft.api.aspects.Aspect.ORDER,
                thaumcraft.api.aspects.Aspect.ENTROPY};
        for (int kind = 0; kind < primals.length; kind++) {   // пыли с осколка две, поэтому аспекта в ней половина
            ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.crystalDust, 1, kind),
                    new AspectList().add(primals[kind], 1));
            ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.syntheticShard, 1, kind),
                    new AspectList().add(primals[kind], 1).add(thaumcraft.api.aspects.Aspect.CRYSTAL, 1));
            registered += 2;
        }
        registered += fromArcane(UTBlocks.fluxCondenser, UTRecipesT3.fluxCondenser,
                AspectFormula.Process.MACHINE_ASSEMBLY, "flux_condenser");
        registered += fromArcane(UTBlocks.resonantSplitter, UTRecipesT3.resonantSplitter,
                AspectFormula.Process.MACHINE_ASSEMBLY, "resonant_splitter");
        // Оверклокер — предмет с арканного верстака: подпись верстака (§7
        // карточки), а не «сборки механизма».
        registered += fromArcaneItem(UTItems.thaumicOverclocker,
                UTRecipesT3.thaumicOverclocker,
                AspectFormula.Process.ARCANE_BENCH, "thaumic_overclocker");

        // Флюкс-Заряд делается не из предметов, а из эссенции — формула по
        // рецепту неприменима, поэтому её шаги проведены руками:
        // Σ = Praecantatio 4 (вход сгущения) → ×0.6 = 2 (округление к
        // ближайшему) → порог max(1; 15%) проходит → подпись машины
        // Machina +3 зажата сильнейшим материальным аспектом (§2.4а) → 2.
        ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.fluxCharge),
                new AspectList().add(thaumcraft.api.aspects.Aspect.MAGIC, 2)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 2));
        registered++;
        ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.glowingFlesh),   // `radiation.md`: рецепта нет
                new AspectList().add(thaumcraft.api.aspects.Aspect.FLESH, 4)
                        .add(thaumcraft.api.aspects.Aspect.POISON, 3)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 3)
                        .add(thaumcraft.api.aspects.Aspect.LIGHT, 2));
        registered++;
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.ashenDirt), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.EARTH, 2)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.scorchedStone), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.EARTH, 3)
                .add(thaumcraft.api.aspects.Aspect.FIRE, 2)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.ashLayer), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2)
                .add(thaumcraft.api.aspects.Aspect.FIRE, 1));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.slagBlock), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.METAL, 2)
                .add(thaumcraft.api.aspects.Aspect.EARTH, 2)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 1));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.radCrust), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.POISON, 4)
                .add(thaumcraft.api.aspects.Aspect.ENERGY, 3)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2)
                .add(thaumcraft.api.aspects.Aspect.LIGHT, 1));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.deadGrass), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.PLANT, 1)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.radBloom), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.PLANT, 3)
                .add(thaumcraft.api.aspects.Aspect.POISON, 3)
                .add(thaumcraft.api.aspects.Aspect.LIGHT, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.tendrilVine), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.PLANT, 2)
                .add(thaumcraft.api.aspects.Aspect.POISON, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.bloatcap), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.PLANT, 3)
                .add(thaumcraft.api.aspects.Aspect.POISON, 4)
                .add(thaumcraft.api.aspects.Aspect.AIR, 1));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.deadTrunk), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.TREE, 3)
                .add(thaumcraft.api.aspects.Aspect.ENTROPY, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.sporeSac), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.PLANT, 2).add(thaumcraft.api.aspects.Aspect.POISON, 4).add(thaumcraft.api.aspects.Aspect.AIR, 1));
        // Сумма частей по той же формуле: алюментум и светящаяся плоть.
        ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.dirtyAlumentum), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.FIRE, 6).add(thaumcraft.api.aspects.Aspect.ENERGY, 5)
                .add(thaumcraft.api.aspects.Aspect.POISON, 3).add(thaumcraft.api.aspects.Aspect.ENTROPY, 2));
        ThaumcraftApi.registerObjectTag(new ItemStack(UTItems.focusDecay), new AspectList()
                .add(thaumcraft.api.aspects.Aspect.POISON, 9).add(thaumcraft.api.aspects.Aspect.ENTROPY, 8)
                .add(thaumcraft.api.aspects.Aspect.MAGIC, 7).add(thaumcraft.api.aspects.Aspect.ENERGY, 4));
        registered += 13;
        UTLog.info("Object aspects derived by formula: {}", registered);
    }

    /**
     * Тир T2. Состав берётся из тех же рецептов, что зарегистрированы в игре
     * ({@code tempered_thaumium_tools.md} §7, {@code ..._armor.md} §7).
     *
     * Эталонный путь материала — А, доменная печь: предмет один, значит и
     * список аспектов у него один (`tempered_thaumium.md` §7).
     *
     * У брони и инструментов подписи нет — верстак обычный. Аспекты
     * назначения (Tutamen у брони, Perfodio у кирки, Telum у меча) ТК
     * дописывает САМ по классу предмета и его характеристикам; руками их
     * писать нельзя, вышло бы вдвое (§2.6).
     */
    private static int registerTemperedTier() {
        ItemStack ingot = new ItemStack(UTItems.temperedIngot);
        ItemStack thaumium = new ItemStack(ConfigItems.itemResource, 1,
                ItemResource.META_THAUMIUM_INGOT);
        int count = 0;

        count += fromComponents(UTItems.temperedIngot, AspectFormula.Process.SMELTING,
                "tempered_thaumium_ingot", thaumium);

        count += fromComponents(UTItems.temperedHelmet, "tempered_helmet", stack(ingot, 5));
        count += fromComponents(UTItems.temperedChestplate, "tempered_chestplate",
                stack(ingot, 8));
        count += fromComponents(UTItems.temperedLeggings, "tempered_leggings", stack(ingot, 7));
        count += fromComponents(UTItems.temperedBoots, "tempered_boots", stack(ingot, 4));

        count += fromComponents(UTItems.temperedPickaxe, "tempered_pickaxe",
                stack(ingot, 3), sticks(2));
        count += fromComponents(UTItems.temperedAxe, "tempered_axe",
                stack(ingot, 3), sticks(2));
        count += fromComponents(UTItems.temperedSword, "tempered_sword",
                stack(ingot, 2), sticks(1));
        count += fromComponents(UTItems.temperedShovel, "tempered_shovel",
                stack(ingot, 1), sticks(2));
        count += fromComponents(UTItems.temperedHoe, "tempered_hoe",
                stack(ingot, 2), sticks(2));

        // Чернильница: аспекты компонентов чужие (ТК и IC2), точный итог
        // печатается в лог — карточка держит лишь ожидаемый профиль.
        ItemStack battery = IC2Handles.item("re_battery", null);
        if (!battery.isEmpty() && ConfigItems.itemInkwell != null) {
            count += fromComponents(UTItems.electricScribingTools, "electric_scribing_tools",
                    new ItemStack(ConfigItems.itemInkwell), ingot.copy(), battery);
        }
        return count;
    }

    private static ItemStack stack(ItemStack base, int size) {
        ItemStack copy = base.copy();
        copy.setCount(size);
        return copy;
    }

    private static ItemStack sticks(int size) {
        return new ItemStack(net.minecraft.init.Items.STICK, size);
    }

    /** Обычный верстак — подписи процесса нет. */
    private static int fromComponents(Item item, String label, ItemStack... components) {
        return fromComponents(item, AspectFormula.Process.PLAIN_BENCH, label, components);
    }

    private static int fromComponents(Item item, AspectFormula.Process process,
                                      String label, ItemStack... components) {
        if (item == null) {
            UTLog.warn("Aspects for {} skipped: item is not registered", label);
            return 0;
        }
        AspectList aspects = AspectFormula.derive(
                java.util.Arrays.asList(components), process, label);
        if (aspects == null || aspects.size() == 0) {
            return 0;
        }
        ThaumcraftApi.registerObjectTag(new ItemStack(item), aspects);
        return 1;
    }

    /** То же, что {@link #fromArcane}, но для предмета. */
    private static int fromArcaneItem(Item item, ShapedArcaneRecipe recipe,
                                      AspectFormula.Process process, String label) {
        if (item == null) {
            UTLog.warn("Aspects for {} skipped: item is not registered", label);
            return 0;
        }
        AspectList aspects = AspectFormula.deriveFromArcane(recipe, process, label);
        if (aspects == null || aspects.size() == 0) {
            return 0;
        }
        ThaumcraftApi.registerObjectTag(new ItemStack(item), aspects);
        return 1;
    }

    /**
     * Считает аспекты по арканному рецепту объекта и регистрирует их.
     *
     * @return 1, если аспекты зарегистрированы, иначе 0
     */
    private static int fromArcane(Block block, ShapedArcaneRecipe recipe,
                                  AspectFormula.Process process, String label) {
        if (block == null) {
            UTLog.warn("Aspects for {} skipped: block is not registered", label);
            return 0;
        }
        AspectList aspects = AspectFormula.deriveFromArcane(recipe, process, label);
        if (aspects == null || aspects.size() == 0) {
            // Рецепт не встал (нет предмета чужого мода) — блок всё равно
            // недостижим, назначать ему аспекты не за что.
            return 0;
        }
        ThaumcraftApi.registerObjectTag(new ItemStack(block), aspects);
        return 1;
    }
}
