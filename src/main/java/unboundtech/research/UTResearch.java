package unboundtech.research;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.api.research.ResearchPage;
import unboundtech.UTLog;
import unboundtech.UnboundTech;
import unboundtech.compat.ic2.IC2Handles;

/**
 * Вкладка «Индустриальная Магия» (категория UNBOUNDTECH) и исследования фазы 1.
 * Дерево: docs/integration/rt_1_ic2.md + правки v3-аудита (репо порта).
 *
 * Механика открытия: THAUM_IC2_INTRO — скрытое исследование с item-триггерами
 * на машины IC2. Успешный скан машины выдаёт «зацепку» @THAUM_IC2_INTRO —
 * запись проявляется в Таумономиконе, дальше игрок исследует её обычным
 * способом. Нюансы движка порта (проверено по ResearchManager/ScanManager):
 *  - скан вообще не проходит, пока игрок не открыл родительские аспекты
 *    составных аспектов предмета (validScan) — свежий игрок сначала
 *    посканирует простые вещи, это ожидаемая прогрессия ТК;
 *  - за один скан выдаётся ОДНА случайная зацепка из всех подходящих
 *    скрытых исследований, а цель скана расходуется — если генератор
 *    (у него есть Ignis) отдал зацепку чужому исследованию, вкладку
 *    откроет скан любой другой машины (сравнение item-триггеров идёт
 *    с ignoreDamage, так что подходит любой блок-механизм te);
 *  - аспект-триггер Machina НЕ ставим по умолчанию: он срабатывал бы от
 *    ванильных поршней/воронок. Он включается только как аварийный фолбэк,
 *    если ни один item-триггер не разрешился (сменились имена в IC2).
 *
 * Ланг: имена/описания — жёсткие префиксы порта tc.research_name.KEY /
 * tc.research_text.KEY / tc.research_category.KEY; тексты страниц — наши
 * ключи unboundtech.research_page.* (страница переводит ключ как есть).
 */
public final class UTResearch {

    public static final String CATEGORY = "UNBOUNDTECH";

    public static final String INTRO = "THAUM_IC2_INTRO";
    public static final String LORE_EU_AND_VIS = "LORE_EU_AND_VIS";
    public static final String LORE_ELAN_VITAL = "LORE_ELAN_VITAL";
    public static final String ORE_MACERATION = "THAUM_ORE_MACERATION";
    public static final String ALUMENTUM_FUEL = "ALUMENTUM_FUEL";
    /** Нитор-тепло: порт ≥1.2.8.1 отдаёт 20 HU/t машинам IC2 (rt_1: NITOR_HEAT). */
    public static final String NITOR_HEAT = "NITOR_HEAT";
    /** Тир T2: материал моста и всё, что из него (`03_progression.md` §3). */
    public static final String TEMPERED_THAUMIUM = "TEMPERED_THAUMIUM";
    /** Промежуточные материалы (`docs/design/materials.md`). */
    public static final String THAUM_CARBON_MESH = "THAUM_CARBON_MESH";
    public static final String VIS_CRYSTAL = "VIS_CRYSTAL";
    public static final String VIS_COIL = "VIS_COIL";
    /** Скрещивание вещей METS и ASP: записи есть, только если есть что скрещивать. */
    public static final String CROSSED_MACHINES = "CROSSED_MACHINES";
    public static final String MACHINE_MUTATION = "MACHINE_MUTATION";
    public static final String THAUM_NANOWEAVE = "THAUM_NANOWEAVE";
    public static final String QUANT_VOID_PLATE = "QUANT_VOID_PLATE";
    public static final String ICHOR_QUANT_CLOTH = "ICHOR_QUANT_CLOTH";
    public static final String TEMPERED_ARMOR = "TEMPERED_ARMOR";
    public static final String TEMPERED_TOOLS = "TEMPERED_TOOLS";
    public static final String SYNTHETIC_SHARDS = "SYNTHETIC_SHARDS";
    public static final String PHIAL_STATION = "PHIAL_STATION";
    public static final String ESSENTIA_BURNER = "ESSENTIA_BURNER";
    public static final String ELECTRIC_SCRIBING = "ELECTRIC_SCRIBING";
    /** Фаза 3а: конвертеры (спека phase3_converters_spec.md §3). */
    /** Ключ прежнего Таум-Генератора: он изучен у всех, кто дошёл до двигателя. */
    public static final String AETHERIC_ENGINE = "VIS_TO_EU_GENERATOR";
    public static final String LORE_RESONANCE_LIMITS = "LORE_RESONANCE_LIMITS";
    /** Сводка курсов и темпов — справочник игрока, все числа в одном месте. */
    public static final String THAUMODYNAMIC_TABLES = "THAUMODYNAMIC_TABLES";
    /** Тир T3: конец флюксовой цепочки (`flux_condenser.md`). */
    public static final String FLUX_CONDENSER = "FLUX_CONDENSER";
    /** Тир T3: скорость за эссенцию (`thaumic_overclocker.md`). */
    public static final String THAUMIC_OVERCLOCKER = "THAUMIC_OVERCLOCKER";
    /** Тир T3: расщепление без потерь (`resonant_splitter.md`). */
    public static final String RESONANT_SPLITTER = "RESONANT_SPLITTER";

    /** Индукционный Тигель — T3, алхимическая ветка. */
    public static final String INDUCTION_CRUCIBLE = "INDUCTION_CRUCIBLE";

    /** Флюкс-Револьвер: вход в оружейную ветку, с гильзой и патронами T3. */
    public static final String FLUX_REVOLVER = "FLUX_REVOLVER";

    /** Флюкс-Аркебуза: T4-ствол, открывает вис- и флюкс-патроны. */
    public static final String FLUX_ARQUEBUS = "FLUX_ARQUEBUS";
    public static final String BAYONET_ARQUEBUS = "BAYONET_ARQUEBUS";

    /** Флюкс-Пулемёт, ленты и искровой патрон (T5). */
    public static final String FLUX_MACHINEGUN = "FLUX_MACHINEGUN";

    /** Мортира Механистов: вершина оружейной ветки (T5). */
    public static final String MECHANIST_MORTAR = "MECHANIST_MORTAR";

    /** Техномаг: лорная запись об изгнаннике двух школ (§3.1). */
    public static final String TECHNOMANCER = "TECHNOMANCER";

    /** Техно-духи: лорная запись о реакции мира (T3, вилка T2 — §2.2). */
    public static final String TECHNO_SPIRITS = "TECHNO_SPIRITS";
    /** КПК Механистов: карта с Разломами. */
    public static final String MECHANIST_PDA = "MECHANIST_PDA";

    /** Разлом Механистов: записывается сам, когда в него войдёшь. */
    public static final String DUNGEON_MECHANIST_RIFT = "DUNGEON_MECHANIST_RIFT";
    /** Запись из архивной ячейки за ареной. */
    public static final String VOICE_IN_STATIC = "VOICE_IN_STATIC";
    /** Флюкс-Колосс: открывается первым убийством. */
    public static final String BOSS_FLUX_COLOSSUS = "BOSS_FLUX_COLOSSUS";

    /** Фокус Заряда: жезл как переносная розетка. */
    public static final String FOCUS_CHARGE = "FOCUS_CHARGE";
    /** Радиация (`docs/design/radiation.md`): записи открывает {@link unboundtech.common.radiation.RadLore}. */
    public static final String LORE_RAD_STORM = "LORE_RAD_STORM";
    public static final String LORE_RAD_FAUNA = "LORE_RAD_FAUNA";
    public static final String LORE_RAD_TENTACLE = "LORE_RAD_TENTACLE";
    public static final String LORE_ROTTING_WASTES = "LORE_ROTTING_WASTES";
    public static final String DIRTY_ALUMENTUM = "DIRTY_ALUMENTUM";
    public static final String FOCUS_DECAY = "FOCUS_DECAY";
    /** «Что, если?»: расчёт бомбы Механистов, лежит во вкладке древних знаний порта. */
    public static final String UNTHINKABLE = "UNTHINKABLE";
    /** Продолжение «Что, если?»: откуда взялись Гниющие Пустоши. */
    public static final String OUTER_MIND = "OUTER_MIND";
    public static final String WALL_WATCH = "WALL_WATCH";
    public static final String WALL_INVENTORY = "WALL_INVENTORY";
    public static final String WALL_ATTEMPTS = "WALL_ATTEMPTS";
    public static final String SRP_ARRIVAL = "SRP_ARRIVAL";
    public static final String SRP_ADAPTATION = "SRP_ADAPTATION";
    public static final String SRP_SIGNAL = "SRP_SIGNAL";

    /** Пустотный Иридий: гейт вкладки «Синтез» (T4). */
    public static final String VOID_IRIDIUM = "VOID_IRIDIUM";

    /** Иридиевый наконечник жезла (T4; стержень — T5, отдельно). */
    public static final String IRIDIUM_WAND_CAP = "CAP_iridium";

    /** Иридиевый стержень жезла (T5): Сердце Колосса. */
    public static final String IRIDIUM_WAND_ROD = "ROD_iridium";

    /** Вещи с Сердцем Колосса (T5). */
    public static final String DISINTEGRATOR = "DISINTEGRATOR";
    public static final String ASPECT_SYNTHESIZER = "ASPECT_SYNTHESIZER";
    public static final String ICHOR_IRIDIUM_BLADE = "ICHOR_IRIDIUM_BLADE";

    /** Сингулятор: жезл от розетки (T4). */
    public static final String SINGULATOR = "SINGULATOR";

    /** Патронная Линия: боеприпас пачками (T4). */
    public static final String CARTRIDGE_PRESS = "CARTRIDGE_PRESS";

    /** Вис-Кромка: отложенный урон на чужих энергоклинках (T4). */
    public static final String VIS_EDGE = "VIS_EDGE";

    /** Защитная бижутерия: рунный щит за электричество (T4). */
    public static final String PROTECTIVE_BAUBLES = "PROTECTIVE_BAUBLES";

    /** Нано-Таум: броня из обеих школ (T4). */
    public static final String NANO_THAUM_ARMOR = "NANO_THAUM_ARMOR";

    /** Квантовые пути: выносливость и могущество (T5). */
    public static final String QUANT_VOID_ARMOR = "QUANT_VOID_ARMOR";
    public static final String QUANT_ICHOR_ARMOR = "QUANT_ICHOR_ARMOR";

    /** Кольца Схемы: атрибуты игрока за 2 EU/t на кольцо. */
    public static final String SCHEMA_RINGS = "SCHEMA_RINGS";

    /** Шина эссенции: узел и кабели одной записью (кабель — расходник). */
    public static final String ESSENTIA_BUS = "ESSENTIA_BUS";

    /** Эссентиальный Накопитель — вершина логистической ветки T3. */
    public static final String ESSENTIA_VAULT = "ESSENTIA_VAULT";
    /** Модуль asp: солнечная алхимия (саннариум в тигле). */
    public static final String SOLAR_SUNNARIUM = "SOLAR_SUNNARIUM";
    public static final String GOGGLES_IN_HELMET = "GOGGLES_IN_HELMET";
    public static final String TRANSMUTATION_TEMPLATES = "TRANSMUTATION_TEMPLATES";
    /** Модуль mets: техно-материалы под таумометром. */
    public static final String TECHNO_MATERIALS = "TECHNO_MATERIALS";

    // Раскладка вкладки: в середине введение, на запад история и Разлом, по
    // строке 0 на восток материалы и энергия, сверху оружие, под Закалённым
    // таумием алхимия и шина, под Двигателем броня, на востоке жезлы и вещи
    // с Сердцем Колосса. Две записи в одной клетке порт молча не показывает.

    private UTResearch() {
    }

    public static void register() {
        ResearchCategories.registerCategory(
                CATEGORY,
                new ResourceLocation(UnboundTech.MODID, "textures/misc/tab_unboundtech.png"),
                new ResourceLocation("thaumcraft", "textures/gui/gui_researchback.png"));

        ItemStack generator = IC2Handles.item("te", "generator");
        ItemStack macerator = IC2Handles.item("te", "macerator");

        java.util.List<ItemStack> triggers = new java.util.ArrayList<>();
        for (ItemStack machine : new ItemStack[]{generator, macerator,
                IC2Handles.item("te", "electric_furnace"),
                IC2Handles.item("te", "solar_generator")}) {
            if (!machine.isEmpty()) {
                triggers.add(machine);
            }
        }

        ResearchItem intro = new ResearchItem(
                INTRO, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 6).add(Aspect.ENERGY, 6)
                        .add(Aspect.MAGIC, 3),
                0, 0, 1,
                generator.isEmpty()
                        ? new ItemStack(net.minecraft.init.Items.REDSTONE)
                        : generator)
                .setSpecial()
                .setHidden()
                .setPages(
                        new ResearchPage("unboundtech.research_page.THAUM_IC2_INTRO.1"),
                        new ResearchPage("unboundtech.research_page.THAUM_IC2_INTRO.2"));
        if (!triggers.isEmpty()) {
            intro.setItemTriggers(triggers.toArray(new ItemStack[0]));
        } else {
            UTLog.warn("No IC2 machine items resolved for THAUM_IC2_INTRO triggers; "
                    + "falling back to the broad Machina aspect trigger");
            intro.setAspectTriggers(Aspect.MECHANISM);
        }
        intro.registerResearchItem();

        new ResearchItem(
                LORE_EU_AND_VIS, CATEGORY,
                new AspectList().add(Aspect.ENERGY, 4).add(Aspect.MAGIC, 4),
                -2, -2, 1,
                new ItemStack(net.minecraft.init.Items.BOOK))
                .setRound()
                .setSecondary()
                .setParents(INTRO)
                .setPages(new ResearchPage("unboundtech.research_page.LORE_EU_AND_VIS.1"))
                .registerResearchItem();

        new ResearchItem(
                LORE_ELAN_VITAL, CATEGORY,
                new AspectList().add(Aspect.AURA, 4).add(Aspect.MECHANISM, 4),
                -2, 2, 1,
                new ItemStack(net.minecraft.init.Items.BOOK))
                .setRound()
                .setSecondary()
                .setParents(INTRO)
                .setPages(new ResearchPage("unboundtech.research_page.LORE_ELAN_VITAL.1"))
                .registerResearchItem();

        ResearchItem maceration = new ResearchItem(
                ORE_MACERATION, CATEGORY,
                new AspectList().add(Aspect.ENTROPY, 5).add(Aspect.METAL, 5)
                        .add(Aspect.MECHANISM, 3),
                2, 0, 1,
                macerator.isEmpty()
                        ? new ItemStack(net.minecraft.init.Blocks.IRON_ORE)
                        : macerator)
                .setParents(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.THAUM_ORE_MACERATION.1"),
                        new ResearchPage("unboundtech.research_page.THAUM_ORE_MACERATION.2"));
        maceration.registerResearchItem();

        new ResearchItem(
                SYNTHETIC_SHARDS, CATEGORY,
                new AspectList().add(Aspect.EXCHANGE, 6).add(Aspect.CRYSTAL, 5).add(Aspect.ORDER, 4),
                2, 2, 1,
                new ItemStack(unboundtech.common.UTItems.syntheticShard, 1, 1))
                .setParents(ORE_MACERATION)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.SYNTHETIC_SHARDS.1"),
                        new ResearchPage("unboundtech.research_page.SYNTHETIC_SHARDS.2"),
                        new ResearchPage(unboundtech.common.UTCrafting.SHARDS)))
                .registerResearchItem();

        new ResearchItem(
                ALUMENTUM_FUEL, CATEGORY,
                new AspectList().add(Aspect.FIRE, 5).add(Aspect.ENERGY, 5),
                -1, 3, 1,
                new ItemStack(thaumcraft.common.config.ConfigItems.itemResource, 1,
                        thaumcraft.common.items.ItemResource.META_ALUMENTUM))
                .setParents(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.ALUMENTUM_FUEL.1"),
                        new ResearchPage("unboundtech.research_page.ALUMENTUM_FUEL.2"))
                .registerResearchItem();

        // Поведение живёт в порте ≥1.2.8.1 (TileNitor = IHeatSource, 20 HU/t);
        // запись документирует его игроку. Ветка продолжится нитор-термальным
        // генератором в фазе 3+ (rt_1_ic2.md).
        new ResearchItem(
                NITOR_HEAT, CATEGORY,
                // 18 единиц: T2 по research_design.md §2.2 (3 аспекта, 15–25).
                // Было 12 — ниже нижней границы тира.
                new AspectList().add(Aspect.FIRE, 7).add(Aspect.LIGHT, 6)
                        .add(Aspect.ENERGY, 5),
                1, 3, 1,
                new ItemStack(thaumcraft.common.config.ConfigItems.itemResource, 1,
                        thaumcraft.common.items.ItemResource.META_NITOR))
                .setParents(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.NITOR_HEAT.1"),
                        new ResearchPage("unboundtech.research_page.NITOR_HEAT.2"))
                .registerResearchItem();

        UTLog.info("Research tab {} registered ({} entries)", CATEGORY, 6);
    }

    /**
     * Исследования фазы 3а (конвертеры). Вызывается ПОСЛЕ {@link #register()}
     * и после регистрации рецептов: страницы показывают объекты рецептов
     * напрямую, поэтому карта ConfigResearch.recipes не нужна.
     */
    public static void registerConverters() {
        new ResearchItem(
                AETHERIC_ENGINE, CATEGORY,
                // complexity 3: §2.4 канона отводит тройку конвертерам
                // («всё, что меняет правила игры»). 28 единиц: T3 по §2.2.
                new AspectList().add(Aspect.ENERGY, 10).add(Aspect.MECHANISM, 8)
                        .add(Aspect.AURA, 6).add(Aspect.EXCHANGE, 4),
                8, 0, 3,
                new ItemStack(unboundtech.common.UTBlocks.aethericEngine))
                // Корпус конвертера — закалённый таумий, значит гейт T2
                // стоит перед гейтом T3 (03_progression §3).
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pagesWithRecipe(
                        unboundtech.common.UTRecipes.aethericEngine,
                        new ResearchPage("unboundtech.research_page.AETHERIC_ENGINE.1"),
                        new ResearchPage("unboundtech.research_page.AETHERIC_ENGINE.2"),
                        new ResearchPage("unboundtech.research_page.AETHERIC_ENGINE.3"),
                        new ResearchPage("unboundtech.research_page.AETHERIC_ENGINE.4"),
                        new ResearchPage("unboundtech.research_page.AETHERIC_ENGINE.5")))
                .registerResearchItem();

        // Ключ прежнего второго конвертера: без него стол исследований падает
        // на записке, оставшейся в старом мире. Во вкладке его не видно.
        new ResearchItem("EU_TO_VIS_ENGINE", CATEGORY).registerResearchItem();

        new ResearchItem(
                LORE_RESONANCE_LIMITS, CATEGORY,
                new AspectList().add(Aspect.AURA, 6).add(Aspect.MECHANISM, 4),
                10, -2, 1,
                new ItemStack(net.minecraft.init.Items.BOOK))
                .setRound()
                .setSecondary()
                .setParents(AETHERIC_ENGINE)
                .setPages(new ResearchPage(
                        "unboundtech.research_page.LORE_RESONANCE_LIMITS.1"))
                .registerResearchItem();

        // Справочник: все курсы, темпы и сравнение с обычным топливом IC2
        // в одном месте. Числа выведены из кода (формула генератора IC2:
        // burnTime/4 тиков по 10 EU/t; Стирлинг: 0.5 EU за HU; регенерация
        // узла: 600 тиков, BRIGHT 400, PALE 900, FADING — никогда).
        new ResearchItem(
                THAUMODYNAMIC_TABLES, CATEGORY,
                new AspectList().add(Aspect.ORDER, 5).add(Aspect.MIND, 5)
                        .add(Aspect.ENERGY, 3),
                8, -2, 1,
                new ItemStack(net.minecraft.init.Items.PAPER))
                .setRound()
                .setSecondary()
                .setParents(AETHERIC_ENGINE)
                .setPages(
                        new ResearchPage("unboundtech.research_page.THAUMODYNAMIC_TABLES.1"),
                        new ResearchPage("unboundtech.research_page.THAUMODYNAMIC_TABLES.2"),
                        new ResearchPage("unboundtech.research_page.THAUMODYNAMIC_TABLES.3"),
                        // Дописка T3: курс конденсатора и цена Флюкс-Заряда.
                        new ResearchPage("unboundtech.research_page.THAUMODYNAMIC_TABLES.4"))
                .registerResearchItem();

        UTLog.info("Converter research registered (phase 3a)");
    }

    /**
     * Собирает страницы записи, добавляя страницу рецепта последней и только
     * если он зарегистрирован (без IC2-предмета рецепта нет — пустую страницу
     * показывать нельзя).
     */
    private static ResearchPage[] pagesWithRecipe(
            thaumcraft.api.crafting.ShapedArcaneRecipe recipe, ResearchPage... pages) {
        if (recipe == null) {
            return pages;
        }
        ResearchPage[] all = java.util.Arrays.copyOf(pages, pages.length + 1);
        all[pages.length] = new ResearchPage(recipe);
        return all;
    }

    /**
     * Тир T2 — материал моста и всё, что из него куётся.
     * Вызывается ПОСЛЕ {@link unboundtech.common.UTRecipesT2#register()}:
     * страницы держат сами объекты рецептов.
     *
     * Стоимости — по лестнице `research_design.md` §2.2 (T2: 3 аспекта,
     * 15–25 единиц); complexity 2 — «материалы и простые машины» (§2.4).
     */
    public static void registerTemperedTier() {
        ItemStack ingot = new ItemStack(unboundtech.common.UTItems.temperedIngot);

        // --- Материал: два пути (tempered_thaumium.md §6) ---
        // 24 единицы: Metallum 10 + Ignis 8 + Praecantatio 6.
        ResearchItem material = new ResearchItem(
                TEMPERED_THAUMIUM, CATEGORY,
                new AspectList().add(Aspect.METAL, 10).add(Aspect.FIRE, 8)
                        .add(Aspect.MAGIC, 6),
                4, 0, 2,
                ingot)
                .setParents(ORE_MACERATION)
                .setPages(temperedMaterialPages());
        material.registerResearchItem();

        // --- Броня: 25 единиц, верхняя граница T2 ---
        new ResearchItem(
                TEMPERED_ARMOR, CATEGORY,
                new AspectList().add(Aspect.METAL, 10).add(Aspect.ARMOR, 9)
                        .add(Aspect.MAGIC, 6),
                3, -3, 2,
                new ItemStack(unboundtech.common.UTItems.temperedChestplate))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.TEMPERED_ARMOR.1"),
                        new ResearchPage("unboundtech.research_page.TEMPERED_ARMOR.2"),
                        recipePage(unboundtech.common.UTCrafting.helmet),
                        recipePage(unboundtech.common.UTCrafting.chestplate),
                        recipePage(unboundtech.common.UTCrafting.leggings),
                        recipePage(unboundtech.common.UTCrafting.boots)))
                .registerResearchItem();

        // --- Инструменты: 18 единиц (Instrumentum 8, Metallum 6, Ordo 4) ---
        new ResearchItem(
                TEMPERED_TOOLS, CATEGORY,
                new AspectList().add(Aspect.TOOL, 8).add(Aspect.METAL, 6)
                        .add(Aspect.ORDER, 4),
                2, -2, 2,
                new ItemStack(unboundtech.common.UTItems.temperedPickaxe))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.TEMPERED_TOOLS.1"),
                        new ResearchPage("unboundtech.research_page.TEMPERED_TOOLS.2"),
                        new ResearchPage("unboundtech.research_page.TEMPERED_TOOLS.3"),
                        recipePage(unboundtech.common.UTCrafting.pickaxe),
                        recipePage(unboundtech.common.UTCrafting.axe),
                        recipePage(unboundtech.common.UTCrafting.shovel),
                        recipePage(unboundtech.common.UTCrafting.sword),
                        recipePage(unboundtech.common.UTCrafting.hoe)))
                .registerResearchItem();

        // --- Электрочернильница: 24 единицы (Cognitio 10, Potentia 8, Instrumentum 6) ---
        new ResearchItem(
                ELECTRIC_SCRIBING, CATEGORY,
                new AspectList().add(Aspect.MIND, 10).add(Aspect.ENERGY, 8)
                        .add(Aspect.TOOL, 6),
                4, -4, 2,
                new ItemStack(unboundtech.common.UTItems.electricScribingTools))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ELECTRIC_SCRIBING.1"),
                        new ResearchPage("unboundtech.research_page.ELECTRIC_SCRIBING.2"),
                        recipePage(unboundtech.common.UTCrafting.scribingTools)))
                .registerResearchItem();

        new ResearchItem(
                PHIAL_STATION, CATEGORY,
                new AspectList().add(Aspect.WATER, 10).add(Aspect.MECHANISM, 8).add(Aspect.ORDER, 6),
                4, 6, 2,
                new ItemStack(unboundtech.common.UTBlocks.phialStation))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.PHIAL_STATION.1"),
                        new ResearchPage("unboundtech.research_page.PHIAL_STATION.2"),
                        unboundtech.common.UTRecipesT2.phialStation == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT2.phialStation)))
                .registerResearchItem();

        new ResearchItem(
                ESSENTIA_BURNER, CATEGORY,
                new AspectList().add(Aspect.FIRE, 10).add(Aspect.ENERGY, 8).add(Aspect.MECHANISM, 6),
                2, 6, 2,
                new ItemStack(unboundtech.common.UTBlocks.essentiaBurner))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ESSENTIA_BURNER.1"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_BURNER.2"),
                        unboundtech.common.UTRecipesT2.essentiaBurner == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT2.essentiaBurner)))
                .registerResearchItem();

        UTLog.info("Tier T2 research registered (tempered thaumium and kin)");
    }

    /**
     * Тир T3. Вызывается ПОСЛЕ {@link unboundtech.common.UTRecipesT3#register()}
     * — страницы держат сами объекты рецептов.
     *
     * Дерево — по канону (`03_progression.md` §3): TEMPERED_THAUMIUM →
     * THAUMIC_OVERCLOCKER → FLUX_CONDENSER (перегрев рождает флюкс, его
     * надо куда-то девать). Стоимости — §6 карточек; complexity 3 у обоих —
     * «всё, что меняет правила игры» (§2.4).
     */
    public static void registerT3() {
        // Промежуточные материалы: ткань 32 единицы, кристалл 38 (вилка T3).
        new ResearchItem(
                THAUM_CARBON_MESH, CATEGORY,
                new AspectList().add(Aspect.CLOTH, 10).add(Aspect.MAGIC, 8)
                        .add(Aspect.METAL, 8).add(Aspect.ORDER, 6),
                6, 1, 2,
                new ItemStack(unboundtech.common.UTItems.thaumCarbonMesh))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.THAUM_CARBON_MESH.1"),
                        unboundtech.common.UTRecipesT3.thaumCarbonMesh == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.thaumCarbonMesh),
                        new ResearchPage("unboundtech.research_page.THAUM_CARBON_MESH.2")))
                .registerResearchItem();

        new ResearchItem(
                VIS_CRYSTAL, CATEGORY,
                new AspectList().add(Aspect.CRYSTAL, 12).add(Aspect.ENERGY, 10)
                        .add(Aspect.MAGIC, 10).add(Aspect.ORDER, 6),
                10, 1, 2,
                new ItemStack(unboundtech.common.UTItems.visCrystal))
                .setParents(AETHERIC_ENGINE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.VIS_CRYSTAL.1"),
                        unboundtech.common.UTRecipesT3.visCrystal == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.visCrystal),
                        new ResearchPage("unboundtech.research_page.VIS_CRYSTAL.2")))
                .registerResearchItem();

        // Вис-катушка: 30 единиц (T3).
        new ResearchItem(
                VIS_COIL, CATEGORY,
                new AspectList().add(Aspect.ENERGY, 12).add(Aspect.MAGIC, 10).add(Aspect.METAL, 8),
                9, -1, 2,
                new ItemStack(unboundtech.common.UTItems.visCoil))
                .setParents(AETHERIC_ENGINE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.VIS_COIL.1"),
                        unboundtech.common.UTRecipesT3.visCoil == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.visCoil),
                        new ResearchPage("unboundtech.research_page.VIS_COIL.2")))
                .registerResearchItem();

        // Нановолокно: 44 единицы (T4).
        new ResearchItem(
                THAUM_NANOWEAVE, CATEGORY,
                new AspectList().add(Aspect.CLOTH, 14).add(Aspect.MECHANISM, 12).add(Aspect.MAGIC, 10).add(Aspect.ORDER, 8),
                6, 3, 2,
                new ItemStack(unboundtech.common.UTItems.thaumNanoweave))
                .setParents(THAUM_CARBON_MESH)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.THAUM_NANOWEAVE.1"),
                        unboundtech.common.UTRecipesT3.thaumNanoweave == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.thaumNanoweave),
                        new ResearchPage("unboundtech.research_page.THAUM_NANOWEAVE.2")))
                .registerResearchItem();

        // Оверклокер: Machina 12, Motus 10, Potentia 8, Praecantatio 4 = 34.
        new ResearchItem(
                THAUMIC_OVERCLOCKER, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 12).add(Aspect.MOTION, 10)
                        .add(Aspect.ENERGY, 8).add(Aspect.MAGIC, 4),
                6, -2, 3,
                new ItemStack(unboundtech.common.UTItems.thaumicOverclocker))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.THAUMIC_OVERCLOCKER.1"),
                        new ResearchPage("unboundtech.research_page.THAUMIC_OVERCLOCKER.2"),
                        new ResearchPage("unboundtech.research_page.THAUMIC_OVERCLOCKER.3"),
                        unboundtech.common.UTRecipesT3.thaumicOverclocker == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.thaumicOverclocker)))
                .registerResearchItem();

        new ResearchItem(
                FLUX_CONDENSER, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 12).add(Aspect.ENERGY, 10)
                        .add(Aspect.ENTROPY, 8).add(Aspect.MECHANISM, 4),
                6, -4, 3,
                new ItemStack(unboundtech.common.UTBlocks.fluxCondenser))
                .setParents(THAUMIC_OVERCLOCKER)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FLUX_CONDENSER.1"),
                        new ResearchPage("unboundtech.research_page.FLUX_CONDENSER.2"),
                        new ResearchPage("unboundtech.research_page.FLUX_CONDENSER.3"),
                        // Дописка про второй источник мути — перегрев оверклокера.
                        new ResearchPage("unboundtech.research_page.FLUX_CONDENSER.4"),
                        unboundtech.common.UTRecipesT3.fluxCondenser == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.fluxCondenser)))
                .registerResearchItem();

        // Тигель: Ignis 12, Machina 10, Praecantatio 8, Aqua 4 = 34 (§6).
        new ResearchItem(
                INDUCTION_CRUCIBLE, CATEGORY,
                new AspectList().add(Aspect.FIRE, 12).add(Aspect.MECHANISM, 10)
                        .add(Aspect.MAGIC, 8).add(Aspect.WATER, 4),
                3, 2, 3,
                new ItemStack(unboundtech.common.UTBlocks.inductionCrucible))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.INDUCTION_CRUCIBLE.1"),
                        new ResearchPage("unboundtech.research_page.INDUCTION_CRUCIBLE.2"),
                        new ResearchPage("unboundtech.research_page.INDUCTION_CRUCIBLE.3"),
                        unboundtech.common.UTRecipesT3.inductionCrucible == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.inductionCrucible)))
                .registerResearchItem();

        // Расщепитель: Permutatio 12, Ordo 10, Machina 8, Praecantatio 4 = 34.
        // Родитель — Индукционный Тигель, как велит канон (§2 карточки:
        // «расщепитель забирает у него составные аспекты»); TODO А-7 закрыт.
        new ResearchItem(
                RESONANT_SPLITTER, CATEGORY,
                new AspectList().add(Aspect.EXCHANGE, 12).add(Aspect.ORDER, 10)
                        .add(Aspect.MECHANISM, 8).add(Aspect.MAGIC, 4),
                3, 4, 3,
                new ItemStack(unboundtech.common.UTBlocks.resonantSplitter))
                .setParents(INDUCTION_CRUCIBLE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.RESONANT_SPLITTER.1"),
                        new ResearchPage("unboundtech.research_page.RESONANT_SPLITTER.2"),
                        new ResearchPage("unboundtech.research_page.RESONANT_SPLITTER.3"),
                        unboundtech.common.UTRecipesT3.resonantSplitter == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.resonantSplitter)))
                .registerResearchItem();

        // Револьвер: Telum 12, Ignis 10, Machina 8 = 30; complexity 2 (§6).
        // Эта же запись выдаёт гильзу и оба патрона T3.
        new ResearchItem(
                FLUX_REVOLVER, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 12).add(Aspect.FIRE, 10)
                        .add(Aspect.MECHANISM, 8),
                8, -4, 2,
                new ItemStack(unboundtech.common.UTItems.fluxRevolver))
                .setParents(FLUX_CONDENSER)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FLUX_REVOLVER.1"),
                        new ResearchPage("unboundtech.research_page.FLUX_REVOLVER.2"),
                        new ResearchPage("unboundtech.research_page.FLUX_REVOLVER.3"),
                        unboundtech.common.UTRecipesT3.fluxRevolver == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.fluxRevolver),
                        recipePage(unboundtech.common.UTCrafting.casingRecipe),
                        recipePage(unboundtech.common.UTCrafting.cartridgeBall),
                        recipePage(unboundtech.common.UTCrafting.cartridgeIncendiary),
                        recipePage(unboundtech.common.UTCrafting.cartridgeIlluminating)))
                .registerResearchItem();

        // Аркебуза: Telum 16, Ignis 12, Machina 10, Praecantatio 8 = 46;
        // complexity 3, родитель — револьвер. Выдаёт вис- и флюкс-патроны.
        new ResearchItem(
                FLUX_ARQUEBUS, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 16).add(Aspect.FIRE, 12)
                        .add(Aspect.MECHANISM, 10).add(Aspect.MAGIC, 8),
                10, -4, 3,
                new ItemStack(unboundtech.common.UTItems.fluxArquebus))
                .setParents(FLUX_REVOLVER)
                .setParentsHidden(THAUM_CARBON_MESH)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FLUX_ARQUEBUS.1"),
                        new ResearchPage("unboundtech.research_page.FLUX_ARQUEBUS.2"),
                        new ResearchPage("unboundtech.research_page.FLUX_ARQUEBUS.3"),
                        unboundtech.common.UTRecipesT3.fluxArquebus == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.fluxArquebus),
                        recipePage(unboundtech.common.UTCrafting.cartridgeVis),
                        recipePage(unboundtech.common.UTCrafting.cartridgeFlux)))
                .registerResearchItem();

        // Штык: Telum 14, Instrumentum 10, Machina 10, Praecantatio 6 = 40 (T4).
        // Рецепт на странице — пример с железным мечом, настоящий берёт любой.
        ItemStack gun = new ItemStack(unboundtech.common.UTItems.fluxArquebus);
        ItemStack sword = new ItemStack(net.minecraft.init.Items.IRON_SWORD);
        ItemStack withBayonet = unboundtech.common.items.Bayonet.fix(gun, sword);
        new ResearchItem(
                BAYONET_ARQUEBUS, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 14).add(Aspect.TOOL, 10)
                        .add(Aspect.MECHANISM, 10).add(Aspect.MAGIC, 6),
                9, -6, 2, withBayonet)
                .setParents(FLUX_ARQUEBUS)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.BAYONET_ARQUEBUS.1"),
                        new ResearchPage("unboundtech.research_page.BAYONET_ARQUEBUS.2"),
                        recipePage(new net.minecraft.item.crafting.ShapelessRecipes("", withBayonet,
                                net.minecraft.util.NonNullList.from(
                                        net.minecraft.item.crafting.Ingredient.EMPTY,
                                        net.minecraft.item.crafting.Ingredient.fromStacks(gun),
                                        net.minecraft.item.crafting.Ingredient.fromStacks(sword))))))
                .registerResearchItem();

        // Пулемёт: Telum 18, Machina 16, Ignis 12, Praecantatio 12, Motus 8 = 66 (T5).
        new ResearchItem(
                FLUX_MACHINEGUN, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 18).add(Aspect.MECHANISM, 16)
                        .add(Aspect.FIRE, 12).add(Aspect.MAGIC, 12).add(Aspect.MOTION, 8),
                13, -4, 3,
                unboundtech.common.items.ItemFluxMachinegun.load(
                        new ItemStack(unboundtech.common.UTItems.fluxMachinegun),
                        unboundtech.common.entities.EntityFluxBullet.TYPE_INCENDIARY,
                        unboundtech.common.items.ItemCartridgeBelt.SIZE))
                .setParents(FLUX_ARQUEBUS)
                .setParentsHidden(CARTRIDGE_PRESS, VOID_IRIDIUM, THAUM_NANOWEAVE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FLUX_MACHINEGUN.1"),
                        new ResearchPage("unboundtech.research_page.FLUX_MACHINEGUN.2"),
                        unboundtech.common.UTRecipesT3.fluxMachinegun == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.fluxMachinegun),
                        new ResearchPage("unboundtech.research_page.FLUX_MACHINEGUN.3"),
                        new ResearchPage("unboundtech.research_page.FLUX_MACHINEGUN.4"),
                        recipePage(unboundtech.common.UTCrafting.cartridgeSpark)))
                .registerResearchItem();

        // Мортира: Telum 18, Machina 14, Terra 12, Praecantatio 10 = 54.
        new ResearchItem(
                MECHANIST_MORTAR, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 18).add(Aspect.MECHANISM, 14)
                        .add(Aspect.EARTH, 12).add(Aspect.MAGIC, 10),
                15, -5, 3,
                new ItemStack(unboundtech.common.UTBlocks.mechanistMortar))
                .setParents(FLUX_MACHINEGUN)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.MECHANIST_MORTAR.1"),
                        new ResearchPage("unboundtech.research_page.MECHANIST_MORTAR.2"),
                        new ResearchPage("unboundtech.research_page.MECHANIST_MORTAR.3"),
                        unboundtech.common.UTRecipesT3.mechanistMortar == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.mechanistMortar)))
                .registerResearchItem();

        // Патронная Линия: Machina 14, Telum 12, Praecantatio 12,
        // Fabrico 10 = 48 (T4), родитель — аркебуза.
        new ResearchItem(
                CARTRIDGE_PRESS, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 14).add(Aspect.WEAPON, 12)
                        .add(Aspect.MAGIC, 12).add(Aspect.CRAFT, 10),
                11, -6, 3,
                new ItemStack(unboundtech.common.UTBlocks.cartridgeLine))
                .setParents(FLUX_ARQUEBUS)
                .setParentsHidden(VIS_COIL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.CARTRIDGE_PRESS.1"),
                        new ResearchPage("unboundtech.research_page.CARTRIDGE_PRESS.2"),
                        unboundtech.common.UTRecipesT3.cartridgeLine == null
                                ? null : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.cartridgeLine)))
                .registerResearchItem();

        // Вис-Кромка: Telum 14, Perditio 12, Praecantatio 12, Ignis 8
        // = 46 (T4), родитель — аркебуза.
        new ResearchItem(
                VIS_EDGE, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 14).add(Aspect.ENTROPY, 12)
                        .add(Aspect.MAGIC, 12).add(Aspect.FIRE, 8),
                12, -2, 3,
                new ItemStack(unboundtech.common.UTItems.visEdge))
                .setParents(FLUX_ARQUEBUS)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.VIS_EDGE.1"),
                        new ResearchPage("unboundtech.research_page.VIS_EDGE.2"),
                        unboundtech.common.UTRecipesT3.visEdge == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.visEdge)))
                .registerResearchItem();

        // Защитная бижутерия: Tutamen 16, Praecantatio 12, Potentia 12,
        // Machina 10 = 50 (потолок T4), родитель — Сингулятор.
        new ResearchItem(
                PROTECTIVE_BAUBLES, CATEGORY,
                new AspectList().add(Aspect.ARMOR, 16).add(Aspect.MAGIC, 12)
                        .add(Aspect.ENERGY, 12).add(Aspect.MECHANISM, 10),
                17, 2, 3,
                new ItemStack(unboundtech.common.UTItems.resonanceAmulet))
                .setParents(SINGULATOR)
                .setParentsHidden(VIS_COIL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.PROTECTIVE_BAUBLES.1"),
                        new ResearchPage("unboundtech.research_page.PROTECTIVE_BAUBLES.2"),
                        unboundtech.common.UTRecipesT3.resonanceAmulet == null
                                ? null : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.resonanceAmulet),
                        unboundtech.common.UTRecipesT3.teslaGirdle == null
                                ? null : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.teslaGirdle)))
                .registerResearchItem();

        // ===== T4: порядок В-10 — иридий -> наконечник -> Сингулятор =====

        // Пустотный Иридий: Vacuos 14, Metallum 12, Praecantatio 10,
        // Permutatio 8 = 44 (T4); родители — оба конвертера-материала.
        new ResearchItem(
                VOID_IRIDIUM, CATEGORY,
                new AspectList().add(Aspect.VOID, 14).add(Aspect.METAL, 12)
                        .add(Aspect.MAGIC, 10).add(Aspect.EXCHANGE, 8),
                12, 0, 2,
                new ItemStack(unboundtech.common.UTItems.voidIridium))
                .setParents(AETHERIC_ENGINE)
                .setParentsHidden(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.VOID_IRIDIUM.1"),
                        new ResearchPage("unboundtech.research_page.VOID_IRIDIUM.2"),
                        unboundtech.common.UTRecipesT3.voidIridium == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.voidIridium)))
                .registerResearchItem();

        // Квант-пустотная пластина: 56 единиц (T5).
        new ResearchItem(
                QUANT_VOID_PLATE, CATEGORY,
                new AspectList().add(Aspect.VOID, 18).add(Aspect.METAL, 14).add(Aspect.ENERGY, 12).add(Aspect.ARMOR, 12),
                12, 4, 2,
                new ItemStack(unboundtech.common.UTItems.quantVoidPlate))
                .setParents(VOID_IRIDIUM)
                .setParentsHidden(VIS_CRYSTAL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.QUANT_VOID_PLATE.1"),
                        unboundtech.common.UTRecipesT3.quantVoidPlate == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.quantVoidPlate),
                        new ResearchPage("unboundtech.research_page.QUANT_VOID_PLATE.2")))
                .registerResearchItem();

        // Ихор-квантовая ткань: 56 единиц (T5).
        new ResearchItem(
                ICHOR_QUANT_CLOTH, CATEGORY,
                new AspectList().add(Aspect.CLOTH, 18).add(Aspect.MAGIC, 14).add(Aspect.AURA, 12).add(Aspect.ENERGY, 12),
                14, 4, 2,
                new ItemStack(unboundtech.common.UTItems.ichorQuantCloth))
                .setParents(QUANT_VOID_PLATE)
                .setParentsHidden(THAUM_NANOWEAVE, VIS_CRYSTAL, "ICHOR_CLOTH")
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ICHOR_QUANT_CLOTH.1"),
                        unboundtech.common.UTRecipesT3.ichorQuantCloth == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ichorQuantCloth),
                        new ResearchPage("unboundtech.research_page.ICHOR_QUANT_CLOTH.2")))
                .registerResearchItem();

        // Иридиевый наконечник: Praecantatio 16, Ordo 12, Machina 12,
        // Perditio 10 = 50 (T4).
        new ResearchItem(
                IRIDIUM_WAND_CAP, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 16).add(Aspect.ORDER, 12)
                        .add(Aspect.MECHANISM, 12).add(Aspect.ENTROPY, 10),
                14, 0, 2,
                new ItemStack(unboundtech.common.UTItems.iridiumWandCap))
                .setParents(VOID_IRIDIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.IRIDIUM_WAND_CAP.1"),
                        new ResearchPage("unboundtech.research_page.IRIDIUM_WAND_CAP.2"),
                        unboundtech.common.UTRecipesT3.iridiumWandCap == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.iridiumWandCap)))
                .registerResearchItem();

        // Иридиевый стержень: Praecantatio 18, Potentia 16, Machina 14,
        // Ordo 12 = 60 (T5).
        new ResearchItem(
                IRIDIUM_WAND_ROD, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 18).add(Aspect.ENERGY, 16)
                        .add(Aspect.MECHANISM, 14).add(Aspect.ORDER, 12),
                16, 0, 3,
                new ItemStack(unboundtech.common.UTItems.iridiumWandRod))
                .setParents(IRIDIUM_WAND_CAP)
                .setParentsHidden(BOSS_FLUX_COLOSSUS, THAUM_NANOWEAVE, "ROD_silverwood")
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.IRIDIUM_WAND_ROD.1"),
                        new ResearchPage("unboundtech.research_page.IRIDIUM_WAND_ROD.2"),
                        unboundtech.common.UTRecipesT3.iridiumWandRod == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.iridiumWandRod)))
                .registerResearchItem();

        // Дезинтегратор: Perditio 18, Telum 16, Vacuos 14, Machina 12, Praecantatio 10 = 70 (T5).
        new ResearchItem(
                DISINTEGRATOR, CATEGORY,
                new AspectList().add(Aspect.ENTROPY, 18).add(Aspect.WEAPON, 16).add(Aspect.VOID, 14)
                        .add(Aspect.MECHANISM, 12).add(Aspect.MAGIC, 10),
                15, -3, 3,
                new ItemStack(unboundtech.common.UTItems.disintegrator))
                .setParents(FLUX_MACHINEGUN)
                .setParentsHidden(BOSS_FLUX_COLOSSUS, QUANT_VOID_PLATE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.DISINTEGRATOR.1"),
                        new ResearchPage("unboundtech.research_page.DISINTEGRATOR.2"),
                        unboundtech.common.UTRecipesT3.disintegrator == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.disintegrator)))
                .registerResearchItem();

        // Синтезатор: Praecantatio 18, Permutatio 16, Machina 14, Vacuos 12, Potentia 10 = 70 (T5).
        new ResearchItem(
                ASPECT_SYNTHESIZER, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 18).add(Aspect.EXCHANGE, 16).add(Aspect.MECHANISM, 14)
                        .add(Aspect.VOID, 12).add(Aspect.ENERGY, 10),
                13, 2, 3,
                new ItemStack(unboundtech.common.UTBlocks.aspectSynthesizer))
                .setParents(VOID_IRIDIUM)
                .setParentsHidden(BOSS_FLUX_COLOSSUS, AETHERIC_ENGINE, RESONANT_SPLITTER)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ASPECT_SYNTHESIZER.1"),
                        new ResearchPage("unboundtech.research_page.ASPECT_SYNTHESIZER.2"),
                        new ResearchPage("unboundtech.research_page.ASPECT_SYNTHESIZER.3"),
                        unboundtech.common.UTRecipesT3.aspectSynthesizer == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.aspectSynthesizer)))
                .registerResearchItem();

        // Клинок: Telum 18, Praecantatio 16, Metallum 14, Perditio 12, Vitium 10 = 70 (T5).
        new ResearchItem(
                ICHOR_IRIDIUM_BLADE, CATEGORY,
                new AspectList().add(Aspect.WEAPON, 18).add(Aspect.MAGIC, 16).add(Aspect.METAL, 14)
                        .add(Aspect.ENTROPY, 12).add(Aspect.TAINT, 10),
                11, 2, 3,
                new ItemStack(unboundtech.common.UTItems.ichorIridiumBlade))
                .setParents(VOID_IRIDIUM)
                .setParentsHidden(BOSS_FLUX_COLOSSUS, ICHOR_QUANT_CLOTH, "ICHOR_SWORD_GEM")
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ICHOR_IRIDIUM_BLADE.1"),
                        new ResearchPage("unboundtech.research_page.ICHOR_IRIDIUM_BLADE.2"),
                        unboundtech.common.UTRecipesT3.ichorIridiumBlade == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ichorIridiumBlade)))
                .registerResearchItem();

        // Сингулятор: Praecantatio 14, Potentia 12, Machina 10, Ordo 10
        // = 46 (T4), complexity 3.
        new ResearchItem(
                SINGULATOR, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 14).add(Aspect.ENERGY, 12)
                        .add(Aspect.MECHANISM, 10).add(Aspect.ORDER, 10),
                15, 2, 3,
                new ItemStack(unboundtech.common.UTBlocks.singulator))
                .setParents(IRIDIUM_WAND_CAP)
                .setParentsHidden(VIS_CRYSTAL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.SINGULATOR.1"),
                        new ResearchPage("unboundtech.research_page.SINGULATOR.2"),
                        new ResearchPage("unboundtech.research_page.SINGULATOR.3"),
                        unboundtech.common.UTRecipesT3.singulator == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.singulator)))
                .registerResearchItem();

        // Нано-Таум: Tutamen 14, Machina 12, Praecantatio 10, Potentia 8
        // = 44 (T4), родители — кованый доспех и двигатель. Доспех скрытым
        // родителем: линия к нему прошла бы через половину вкладки.
        new ResearchItem(
                NANO_THAUM_ARMOR, CATEGORY,
                new AspectList().add(Aspect.ARMOR, 14).add(Aspect.MECHANISM, 12)
                        .add(Aspect.MAGIC, 10).add(Aspect.ENERGY, 8),
                8, 4, 3,
                new ItemStack(unboundtech.common.UTItems.nanoThaumChestplate))
                .setParents(AETHERIC_ENGINE)
                .setParentsHidden(THAUM_NANOWEAVE, VIS_CRYSTAL, TEMPERED_ARMOR, "ARMORFORTRESS", "GOGGLES",
                        "BOOTSTRAVELLER", "VOIDMETAL")
                .setPages(armourPages(NANO_THAUM_ARMOR, unboundtech.common.UTRecipesT3.nanoThaum))
                .registerResearchItem();

        // Квантовая развилка: 4 аспекта, 56 единиц каждая (T5). Ихорный путь
        // скрыто требует ихорной ткани и ихория.
        new ResearchItem(
                QUANT_VOID_ARMOR, CATEGORY,
                new AspectList().add(Aspect.VOID, 16).add(Aspect.ARMOR, 16)
                        .add(Aspect.MAGIC, 14).add(Aspect.METAL, 10),
                7, 6, 3,
                new ItemStack(unboundtech.common.UTItems.quantVoidChestplate))
                .setParents(NANO_THAUM_ARMOR)
                .setParentsHidden(QUANT_VOID_PLATE, DUNGEON_MECHANIST_RIFT, "VOIDMETAL")
                .setPages(armourPages(QUANT_VOID_ARMOR, unboundtech.common.UTRecipesT3.quantVoid))
                .registerResearchItem();
        new ResearchItem(
                QUANT_ICHOR_ARMOR, CATEGORY,
                new AspectList().add(Aspect.AURA, 16).add(Aspect.ARMOR, 14)
                        .add(Aspect.MAGIC, 14).add(Aspect.GREED, 12),
                9, 6, 3,
                new ItemStack(unboundtech.common.UTItems.quantIchorChestplate))
                .setParents(NANO_THAUM_ARMOR)
                .setParentsHidden(ICHOR_QUANT_CLOTH, DUNGEON_MECHANIST_RIFT, "ICHOR_CLOTH", "ICHORIUM")
                .setPages(armourPages(QUANT_ICHOR_ARMOR, unboundtech.common.UTRecipesT3.quantIchor,
                        unboundtech.common.UTRecipesT3.quantRecast))
                .registerResearchItem();

        // Техномаг: лорная запись, объясняющая, почему мод существует
        // (§3.1: если бы школы разговаривали, мост построили бы без игрока).
        new ResearchItem(
                TECHNOMANCER, CATEGORY,
                new AspectList().add(Aspect.MAN, 8).add(Aspect.EXCHANGE, 8)
                        .add(Aspect.MIND, 6),
                0, -2, 1,
                new ItemStack(net.minecraft.init.Items.EMERALD))
                .setParents(INTRO)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.TECHNOMANCER.1"),
                        new ResearchPage("unboundtech.research_page.TECHNOMANCER.2")))
                .registerResearchItem();

        // Техно-духи: Bestia 8, Potentia 8, Praecantatio 6 = 22; лорная
        // запись complexity 1 — ниже вилки T3 намеренно (§6: исключение
        // §2.2, запись без предмета меряется на тир ниже).
        new ResearchItem(
                TECHNO_SPIRITS, CATEGORY,
                new AspectList().add(Aspect.BEAST, 8).add(Aspect.ENERGY, 8)
                        .add(Aspect.MAGIC, 6),
                -4, 0, 1,
                new ItemStack(unboundtech.common.UTItems.chargedSpark))
                .setParents(INTRO)
                .setParentsHidden(AETHERIC_ENGINE)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.TECHNO_SPIRITS.1"),
                        new ResearchPage("unboundtech.research_page.TECHNO_SPIRITS.2"),
                        new ResearchPage("unboundtech.research_page.TECHNO_SPIRITS.3")))
                .registerResearchItem();

        // КПК (`mechanist_pda.md` §6): Machina 10, Potentia 8, Iter 8,
        // Cognitio 8 = 34.
        new ResearchItem(
                MECHANIST_PDA, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 10).add(Aspect.ENERGY, 8)
                        .add(Aspect.TRAVEL, 8).add(Aspect.MIND, 8),
                -6, -1, 2,
                new ItemStack(unboundtech.common.UTItems.mechanistPda))
                .setParents(TECHNO_SPIRITS)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.MECHANIST_PDA.1"),
                        new ResearchPage("unboundtech.research_page.MECHANIST_PDA.2"),
                        unboundtech.common.UTRecipesT3.mechanistPda == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.mechanistPda),
                        new ResearchPage("unboundtech.research_page.MECHANIST_PDA.3")))
                .registerResearchItem();

        // Разлом (`flux_colossus.md` §6): запись о нём и запись из архива
        // скрыты и отмечаются сами, исследовать там нечего.
        new ResearchItem(
                DUNGEON_MECHANIST_RIFT, CATEGORY,
                new AspectList(),
                -6, 1, 1,
                new ItemStack(unboundtech.common.UTBlocks.riftLamp))
                .setRound().setSpecial().setHidden()
                .setParentsHidden(TECHNO_SPIRITS)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.1"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.2"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.3"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.4"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.13"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.6"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.12"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.10"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.11"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.7"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.8"),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.9"),
                        unboundtech.common.UTCrafting.mechanistFuse == null ? null
                                : new ResearchPage(unboundtech.common.UTCrafting.mechanistFuse),
                        new ResearchPage("unboundtech.research_page.DUNGEON_MECHANIST_RIFT.5")))
                .registerResearchItem();
        new ResearchItem(
                VOICE_IN_STATIC, CATEGORY,
                new AspectList(),
                -6, 3, 1,
                new ItemStack(unboundtech.common.UTBlocks.mechanistCore))
                .setRound().setSecondary().setHidden()
                .setParents(DUNGEON_MECHANIST_RIFT)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.VOICE_IN_STATIC.1"),
                        new ResearchPage("unboundtech.research_page.VOICE_IN_STATIC.2")))
                .registerResearchItem();
        // Machina 16, Praecantatio 14, Potentia 12, Mortuus 10 = 52 (T5).
        new ResearchItem(
                BOSS_FLUX_COLOSSUS, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 16).add(Aspect.MAGIC, 14)
                        .add(Aspect.ENERGY, 12).add(Aspect.DEATH, 10),
                -8, 1, 3,
                new ItemStack(unboundtech.common.UTItems.colossusHeart))
                .setSpecial().setHidden()
                .setParents(DUNGEON_MECHANIST_RIFT)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.BOSS_FLUX_COLOSSUS.1"),
                        new ResearchPage("unboundtech.research_page.BOSS_FLUX_COLOSSUS.2"),
                        new ResearchPage("unboundtech.research_page.BOSS_FLUX_COLOSSUS.3")))
                .registerResearchItem();

        // Фокус Заряда: Praecantatio 12, Potentia 12, Machina 8 = 32 (§6).
        new ResearchItem(
                FOCUS_CHARGE, CATEGORY,
                new AspectList().add(Aspect.MAGIC, 12).add(Aspect.ENERGY, 12)
                        .add(Aspect.MECHANISM, 8),
                9, 2, 2,
                new ItemStack(unboundtech.common.UTItems.focusCharge))
                .setParents(AETHERIC_ENGINE)
                .setParentsHidden(VIS_COIL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FOCUS_CHARGE.1"),
                        new ResearchPage("unboundtech.research_page.FOCUS_CHARGE.2"),
                        unboundtech.common.UTRecipesT3.focusCharge == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.focusCharge)))
                .registerResearchItem();

        // Кольца: Corpus 12, Machina 12, Praecantatio 10 = 34; complexity 2.
        // Одна запись выдаёт все четыре кольца (§6).
        new ResearchItem(
                SCHEMA_RINGS, CATEGORY,
                new AspectList().add(Aspect.FLESH, 12).add(Aspect.MECHANISM, 12)
                        .add(Aspect.MAGIC, 10),
                7, 2, 2,
                new ItemStack(unboundtech.common.UTItems.ringFrame))
                .setParents(AETHERIC_ENGINE)
                .setParentsHidden(THAUM_CARBON_MESH)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.SCHEMA_RINGS.1"),
                        new ResearchPage("unboundtech.research_page.SCHEMA_RINGS.2"),
                        new ResearchPage("unboundtech.research_page.SCHEMA_RINGS.3"),
                        unboundtech.common.UTRecipesT3.ringFrame == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ringFrame),
                        unboundtech.common.UTRecipesT3.ringDrive == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ringDrive),
                        unboundtech.common.UTRecipesT3.ringStride == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ringStride),
                        unboundtech.common.UTRecipesT3.ringBrace == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.ringBrace)))
                .registerResearchItem();

        // Шина: Permutatio 10, Machina 10, Ordo 8, Praecantatio 4 = 32 (§6).
        new ResearchItem(
                ESSENTIA_BUS, CATEGORY,
                new AspectList().add(Aspect.EXCHANGE, 10).add(Aspect.MECHANISM, 10)
                        .add(Aspect.ORDER, 8).add(Aspect.MAGIC, 4),
                5, 2, 3,
                new ItemStack(unboundtech.common.UTBlocks.busNode))
                .setParents(TEMPERED_THAUMIUM)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ESSENTIA_BUS.1"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_BUS.2"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_BUS.3"),
                        unboundtech.common.UTRecipesT3.busNode == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.busNode),
                        unboundtech.common.UTRecipesT3.conduitI == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.conduitI)))
                .registerResearchItem();

        // Накопитель: Vacuos 12, Ordo 10, Machina 8, Praecantatio 4 = 34 (§6).
        new ResearchItem(
                ESSENTIA_VAULT, CATEGORY,
                new AspectList().add(Aspect.VOID, 12).add(Aspect.ORDER, 10)
                        .add(Aspect.MECHANISM, 8).add(Aspect.MAGIC, 4),
                5, 4, 3,
                new ItemStack(unboundtech.common.UTBlocks.vaultController))
                .setParents(ESSENTIA_BUS)
                .setParentsHidden(VIS_CRYSTAL)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.ESSENTIA_VAULT.1"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_VAULT.2"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_VAULT.3"),
                        new ResearchPage("unboundtech.research_page.ESSENTIA_VAULT.4"),
                        unboundtech.common.UTRecipesT3.vaultController == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.vaultController),
                        unboundtech.common.UTRecipesT3.vaultGolemPort == null ? null
                                : new ResearchPage(
                                        unboundtech.common.UTRecipesT3.vaultGolemPort)))
                .registerResearchItem();

        if (unboundtech.module.UTModule.RADIATION.isEnabled()) {
            registerRadiation();
        }
        registerUnthinkable();
        if (unboundtech.module.UTModule.RADIATION.isEnabled()) {
            registerOuterMind();
            registerBehindTheWall();
        }
        registerWarp();
        UTLog.info("Tier T3 research registered (overclocker, condenser, splitter,"
                + " crucible, bus, vault)");
    }


    /**
     * Страницы записи о материале: лор, затем ОБА пути (§6 карточки — игрок
     * сразу видит, что путей два).
     *
     * ⚠️ Путь А показан текстом, а не страницей рецепта: рецепт доменной печи
     * живёт в реестре IC2, а {@code ResearchPage} умеет только рецепты ТК и
     * ванильный {@code IRecipe}. Страницы «рецепт машины IC2» в API нет.
     */
    private static ResearchPage[] temperedMaterialPages() {
        return pages(
                new ResearchPage("unboundtech.research_page.TEMPERED_THAUMIUM.1"),
                new ResearchPage("unboundtech.research_page.TEMPERED_THAUMIUM.2"),
                new ResearchPage("unboundtech.research_page.TEMPERED_THAUMIUM.3"),
                unboundtech.common.UTRecipesT2.temperedCrucible == null
                        ? null
                        : new ResearchPage(unboundtech.common.UTRecipesT2.temperedCrucible));
    }

    private static ResearchPage recipePage(net.minecraft.item.crafting.IRecipe recipe) {
        return recipe == null ? null : new ResearchPage(recipe);
    }

    /** Выбрасывает страницы, которых нет: пустую страницу показывать нельзя. */
    /** Две страницы текста и по странице на каждый рецепт; отсутствующий набор пропускается. */
    private static ResearchPage[] armourPages(String key,
                                              thaumcraft.api.crafting.InfusionRecipe[]... sets) {
        java.util.List<ResearchPage> kept = new java.util.ArrayList<>();
        if (!NANO_THAUM_ARMOR.equals(key)) {   // у квантовых сетов первая страница об откровении
            kept.add(new ResearchPage("unboundtech.research_page." + key + ".0"));
        }
        kept.add(new ResearchPage("unboundtech.research_page." + key + ".1"));
        kept.add(new ResearchPage("unboundtech.research_page." + key + ".2"));
        for (thaumcraft.api.crafting.InfusionRecipe[] set : sets) {
            if (set != null) {
                for (thaumcraft.api.crafting.InfusionRecipe recipe : set) {
                    kept.add(new ResearchPage(recipe));
                }
            }
        }
        return kept.toArray(new ResearchPage[0]);
    }

    private static ResearchPage[] pages(ResearchPage... candidates) {
        java.util.List<ResearchPage> kept = new java.util.ArrayList<>();
        for (ResearchPage page : candidates) {
            if (page != null) {
                kept.add(page);
            }
        }
        return kept.toArray(new ResearchPage[0]);
    }

    /**
     * Запись владельца. Стоит под «Открытием Внешних Земель», во вкладке порта.
     * Числа в тексте и на схеме считаны с TileEntityNuke: 64 динамита и 12 плутония
     * дают 63.8, предел мощности в настройках IC2 по умолчанию 60.
     */
    private static void registerUnthinkable() {
        ItemStack nuke = unboundtech.compat.ic2.IC2Handles.item("te", "nuke");
        // Alienis 14, Perditio 14, Potentia 12, Vacuos 10, Cognitio 6 = 56.
        new ResearchItem(
                UNTHINKABLE, "ELDRITCH",
                new AspectList().add(Aspect.ELDRITCH, 14).add(Aspect.ENTROPY, 14)
                        .add(Aspect.ENERGY, 12).add(Aspect.VOID, 10)
                        .add(Aspect.MIND, 6),
                -5, 5, 3,
                nuke.isEmpty() ? new ItemStack(net.minecraft.init.Blocks.TNT) : nuke)
                .setConcealed()
                .setParents("OUTERREV")
                .setParentsHidden(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.1"),
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.2"),
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.3"),
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.4"),
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.5"),
                        new ResearchPage("unboundtech.research_page.UNTHINKABLE.6"))
                .registerResearchItem();
    }

    /**
     * Война механистов с Внешним Разумом (просьба владельца от 2026-12-30): каждая
     * Гниющая Пустошь была порталом. Только при модуле радиации: без него нет Пустошей.
     */
    private static void registerOuterMind() {
        // Alienis 14, Cognitio 14, Machina 12, Spiritus 10, Venenum 6 = 56.
        new ResearchItem(
                OUTER_MIND, "ELDRITCH",
                new AspectList().add(Aspect.ELDRITCH, 14).add(Aspect.MIND, 14)
                        .add(Aspect.MECHANISM, 12).add(Aspect.SOUL, 10)
                        .add(Aspect.POISON, 6),
                -5, 7, 3,
                new ItemStack(unboundtech.common.UTBlocks.radBloom))
                .setConcealed()
                .setParents("UNTHINKABLE")
                .setParentsHidden(LORE_ROTTING_WASTES, TECHNO_SPIRITS)
                .setPages(
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.1"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.2"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.3"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.4"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.5"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.6"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.7"),
                        new ResearchPage("unboundtech.research_page.OUTER_MIND.8"))
                .registerResearchItem();
    }

    /**
     * То, что за Внешними Землями (карточка docs/design/parasites_lore.md). Эти
     * записи есть всегда и паразитов не называют: без SRP книга не должна обещать
     * того, чего в игре нет.
     */
    private static void registerBehindTheWall() {
        // Alienis 14, Cognitio 10, Vacuos 10, Tutamen 8 = 42.
        record(WALL_WATCH, new AspectList().add(Aspect.ELDRITCH, 14).add(Aspect.MIND, 10)
                        .add(Aspect.VOID, 10).add(Aspect.ARMOR, 8),
                -5, 9, new ItemStack(net.minecraft.init.Items.ENDER_EYE), 4)
                .setParents("OUTER_MIND")
                .registerResearchItem();
        // Cognitio 10, Alienis 8, Permutatio 8, Ordo 6 = 32.
        record(WALL_INVENTORY, new AspectList().add(Aspect.MIND, 10).add(Aspect.ELDRITCH, 8)
                        .add(Aspect.EXCHANGE, 8).add(Aspect.ORDER, 6),
                -7, 9, new ItemStack(net.minecraft.init.Items.WRITABLE_BOOK), 3)
                .setParents("WALL_WATCH")
                .registerResearchItem();
        // Alienis 12, Tutamen 10, Machina 10, Ignis 8 = 40.
        record(WALL_ATTEMPTS, new AspectList().add(Aspect.ELDRITCH, 12).add(Aspect.ARMOR, 10)
                        .add(Aspect.MECHANISM, 10).add(Aspect.FIRE, 8),
                -3, 9, new ItemStack(net.minecraft.init.Items.FLINT_AND_STEEL), 4)
                .setParents("WALL_WATCH")
                .registerResearchItem();
    }

    /** Записи о самих паразитах. Только с модом SRP, от них ничего не зависит. */
    public static void registerParasites() {
        // Открывается осмотром любого паразита таумометром.
        record(SRP_ARRIVAL, new AspectList().add(Aspect.ELDRITCH, 10).add(Aspect.FLESH, 8)
                        .add(Aspect.EXCHANGE, 6),
                -7, 5, new ItemStack(net.minecraft.init.Items.ROTTEN_FLESH), 3)
                .setHidden()
                .setEntityTriggers(unboundtech.compat.srp.SRPAspects.entities())
                .registerResearchItem();
        record(SRP_ADAPTATION, new AspectList().add(Aspect.ELDRITCH, 10).add(Aspect.ARMOR, 10)
                        .add(Aspect.WEAPON, 8),
                -9, 5, new ItemStack(net.minecraft.init.Items.SHIELD), 2)
                .setParents("SRP_ARRIVAL")
                .registerResearchItem();
        record(SRP_SIGNAL, new AspectList().add(Aspect.ELDRITCH, 12).add(Aspect.MIND, 8)
                        .add(Aspect.ENERGY, 8),
                -9, 7, new ItemStack(net.minecraft.init.Blocks.NOTEBLOCK), 2)
                .setParents("SRP_ARRIVAL")
                .registerResearchItem();
        warp(SRP_ARRIVAL, 1);
    }

    /** Второстепенная запись из одних страниц текста во вкладке запретных знаний. */
    private static ResearchItem record(String key, AspectList cost, int x, int y,
                                       ItemStack icon, int count) {
        ResearchPage[] pages = new ResearchPage[count];
        for (int i = 0; i < count; i++) {
            pages[i] = new ResearchPage("unboundtech.research_page." + key + "." + (i + 1));
        }
        return new ResearchItem(key, "ELDRITCH", cost, x, y, 2, icon)
                .setRound().setSecondary().setConcealed().setPages(pages);
    }

    private static void registerRadiation() {
        // Venenum 6, Perditio 5, Potentia 4 = 15 (T1).
        lore(new ResearchItem(
                LORE_RAD_STORM, CATEGORY,
                new AspectList().add(Aspect.POISON, 6).add(Aspect.ENTROPY, 5)
                        .add(Aspect.ENERGY, 4),
                -4, 5, 1,
                new ItemStack(net.minecraft.init.Items.WATER_BUCKET)), 3);
        // Bestia 10, Venenum 10, Perditio 8 = 28.
        lore(new ResearchItem(
                LORE_RAD_FAUNA, CATEGORY,
                new AspectList().add(Aspect.BEAST, 10).add(Aspect.POISON, 10)
                        .add(Aspect.ENTROPY, 8),
                -2, 6, 1,
                new ItemStack(unboundtech.common.UTItems.glowingFlesh))
                .setParents(LORE_RAD_STORM), 2);
        // Herba 9, Venenum 8, Corpus 6 = 23.
        lore(new ResearchItem(
                LORE_RAD_TENTACLE, CATEGORY,
                new AspectList().add(Aspect.PLANT, 9).add(Aspect.POISON, 8)
                        .add(Aspect.FLESH, 6),
                -3, 8, 1,
                new ItemStack(unboundtech.common.UTBlocks.tendrilVine))
                .setParents(LORE_RAD_FAUNA), 2);
        // Perditio 10, Venenum 8, Terra 6 = 24.
        lore(new ResearchItem(
                LORE_ROTTING_WASTES, CATEGORY,
                new AspectList().add(Aspect.ENTROPY, 10).add(Aspect.POISON, 8)
                        .add(Aspect.EARTH, 6),
                -5, 7, 1,
                new ItemStack(unboundtech.common.UTBlocks.radBloom))
                .setParents(LORE_RAD_STORM), 3);
        // Ignis 10, Venenum 8, Potentia 6 = 24 (T2).
        new ResearchItem(
                DIRTY_ALUMENTUM, CATEGORY,
                new AspectList().add(Aspect.FIRE, 10).add(Aspect.POISON, 8)
                        .add(Aspect.ENERGY, 6),
                0, 5, 2,
                new ItemStack(unboundtech.common.UTItems.dirtyAlumentum))
                .setConcealed()
                .setParents(ALUMENTUM_FUEL, LORE_RAD_FAUNA)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.DIRTY_ALUMENTUM.1"),
                        unboundtech.common.UTCrafting.dirtyAlumentum == null ? null
                                : new ResearchPage(unboundtech.common.UTCrafting.dirtyAlumentum),
                        new ResearchPage("unboundtech.research_page.DIRTY_ALUMENTUM.2")))
                .registerResearchItem();
        // Venenum 14, Perditio 14, Praecantatio 12, Telum 8 = 48 (T4).
        new ResearchItem(
                FOCUS_DECAY, CATEGORY,
                new AspectList().add(Aspect.POISON, 14).add(Aspect.ENTROPY, 14)
                        .add(Aspect.MAGIC, 12).add(Aspect.WEAPON, 8),
                -1, 8, 3,
                new ItemStack(unboundtech.common.UTItems.focusDecay))
                .setConcealed()
                .setParents(LORE_RAD_FAUNA)
                .setParentsHidden(FLUX_ARQUEBUS)
                .setPages(pages(
                        new ResearchPage("unboundtech.research_page.FOCUS_DECAY.1"),
                        unboundtech.common.UTRecipesT3.focusDecay == null ? null
                                : new ResearchPage(unboundtech.common.UTRecipesT3.focusDecay),
                        new ResearchPage("unboundtech.research_page.FOCUS_DECAY.2")))
                .registerResearchItem();
        warp(FOCUS_DECAY, 1);
    }

    private static void lore(ResearchItem item, int count) {
        ResearchPage[] pages = new ResearchPage[count];
        for (int i = 0; i < count; i++) {
            pages[i] = new ResearchPage("unboundtech.research_page." + item.key + "." + (i + 1));
        }
        item.setRound().setSecondary().setHidden().setPages(pages).registerResearchItem();
    }

    /** Знания Механистов даром не даются: поздние открытия приносят Искажение (решение владельца). */
    private static void registerWarp() {
        warp(VOID_IRIDIUM, 1);
        warp(SINGULATOR, 1);
        warp(NANO_THAUM_ARMOR, 1);
        warp(MECHANIST_MORTAR, 1);
        warp(FLUX_MACHINEGUN, 1);
        warp(QUANT_VOID_PLATE, 1);
        warp(ICHOR_QUANT_CLOTH, 1);
        warp(IRIDIUM_WAND_ROD, 2);
        warp(ASPECT_SYNTHESIZER, 2);
        warp(ICHOR_IRIDIUM_BLADE, 2);
        warp(QUANT_ICHOR_ARMOR, 2);
        warp(QUANT_VOID_ARMOR, 3);
        warp(DISINTEGRATOR, 3);
        warp(UNTHINKABLE, 2);
        if (unboundtech.module.UTModule.RADIATION.isEnabled()) {
            warp(OUTER_MIND, 1);
        warp(WALL_WATCH, 1);
        }
    }

    /** Записи T4 и T5, в которые Внешний Разум дописал последнюю страницу. */
    private static final String[] WHISPERS = {
            VOID_IRIDIUM, SINGULATOR, NANO_THAUM_ARMOR, QUANT_VOID_PLATE, CARTRIDGE_PRESS,
            TRANSMUTATION_TEMPLATES, FLUX_MACHINEGUN, MECHANIST_MORTAR, DISINTEGRATOR,
            ASPECT_SYNTHESIZER, ICHOR_IRIDIUM_BLADE, IRIDIUM_WAND_ROD, QUANT_VOID_ARMOR,
            QUANT_ICHOR_ARMOR, MACHINE_MUTATION, THAUM_NANOWEAVE, ICHOR_QUANT_CLOTH,
            IRIDIUM_WAND_CAP, CROSSED_MACHINES, PROTECTIVE_BAUBLES, BOSS_FLUX_COLOSSUS};

    /** Звать последним: аддоны тоже дописывают страницы, а эта должна замыкать запись. */
    public static void registerWhispers() {
        for (String key : WHISPERS) {
            ResearchItem entry = thaumcraft.api.research.ResearchCategories.getResearch(key);
            if (entry == null || entry.getPages() == null) {
                continue;   // записи аддонов без самого аддона нет
            }
            ResearchPage[] pages = java.util.Arrays.copyOf(entry.getPages(), entry.getPages().length + 1);
            pages[pages.length - 1] = new ResearchPage("unboundtech.research_page." + key + ".w");
            entry.setPages(pages);
        }
    }

    private static void warp(String key, int amount) {
        thaumcraft.api.ThaumcraftApi.addWarpToResearch(key, amount);
    }

    /**
     * Запись модуля asp. Вызывается ПОСЛЕ {@link #register()} (категория уже
     * существует) и только при активном модуле — у игрока без ASP записи нет.
     */
    public static void registerAspLore() {
        ItemStack sunnarium = unboundtech.compat.ModItems.item(
                unboundtech.CompatIds.ASP, "crafting", 0);
        new ResearchItem(
                SOLAR_SUNNARIUM, CATEGORY,
                new AspectList().add(Aspect.LIGHT, 4).add(Aspect.ENERGY, 4)
                        .add(Aspect.FIRE, 2),
                -1, -3, 1,
                sunnarium.isEmpty()
                        ? new ItemStack(net.minecraft.init.Items.GLOWSTONE_DUST)
                        : sunnarium)
                .setRound()
                .setSecondary()
                .setParents(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.SOLAR_SUNNARIUM.1"),
                        new ResearchPage("unboundtech.research_page.SOLAR_SUNNARIUM.2"))
                .registerResearchItem();
        UTLog.info("Research {} registered (asp module)", SOLAR_SUNNARIUM);
    }

    /** Очки в чужих шлемах: простой верстак, магический верстак, наполнение. */
    public static void registerGoggles() {
        java.util.List<ResearchPage> pages = new java.util.ArrayList<>();
        pages.add(new ResearchPage("unboundtech.research_page.GOGGLES_IN_HELMET.1"));
        if (!unboundtech.common.UTCrafting.GOGGLES.isEmpty()) {
            pages.add(new ResearchPage(unboundtech.common.UTCrafting.GOGGLES
                    .toArray(new net.minecraft.item.crafting.IRecipe[0])));
        }
        pages.add(new ResearchPage(unboundtech.common.UTRecipesGoggles.tempered));
        pages.add(new ResearchPage("unboundtech.research_page.GOGGLES_IN_HELMET.2"));
        for (thaumcraft.api.crafting.InfusionRecipe recipe : unboundtech.common.UTRecipesGoggles.INFUSED) {
            pages.add(new ResearchPage(recipe));
        }
        new ResearchItem(
                GOGGLES_IN_HELMET, CATEGORY,
                new AspectList().add(Aspect.SENSES, 12).add(Aspect.ARMOR, 8)
                        .add(Aspect.MECHANISM, 8).add(Aspect.MAGIC, 6),
                3, -5, 2,
                unboundtech.common.crafting.GogglesInside.put(new ItemStack(unboundtech.common.UTItems.temperedHelmet)))
                .setParents(TEMPERED_ARMOR)
                .setParentsHidden("GOGGLES")
                .setPages(pages.toArray(new ResearchPage[0]))
                .registerResearchItem();
    }

    /** Стол Шаблонов: после рецепта, страница держит его объект. */
    public static void registerTemplates() {
        new ResearchItem(
                TRANSMUTATION_TEMPLATES, CATEGORY,
                new AspectList().add(Aspect.MIND, 14).add(Aspect.EXCHANGE, 12)
                        .add(Aspect.MECHANISM, 10).add(Aspect.ORDER, 6),
                1, -5, 3,
                new ItemStack(unboundtech.common.UTBlocks.templateBench))
                .setParents(ELECTRIC_SCRIBING, SOLAR_SUNNARIUM)
                .setPages(
                        new ResearchPage("unboundtech.research_page.TRANSMUTATION_TEMPLATES.1"),
                        new ResearchPage("unboundtech.research_page.TRANSMUTATION_TEMPLATES.2"),
                        new ResearchPage(unboundtech.common.UTRecipesT2.templateBench))
                .registerResearchItem();
    }

    /** После обоих аддон-модулей: страницы собираются из того, что нашлось. */
    public static void registerCrossing() {
        java.util.List<ResearchPage> pages = new java.util.ArrayList<>();
        java.util.List<unboundtech.common.graft.RecipeGraft> all = new java.util.ArrayList<>();
        pages.add(new ResearchPage("unboundtech.research_page.CROSSED_MACHINES.1"));
        if (unboundtech.module.UTModule.METS.isEnabled()) {
            crossing(pages, all, "mets", unboundtech.common.graft.GraftRecipes.mets());
        }
        boolean plates = !all.isEmpty();   // меч и нагрудники берут квант-пустотные пластины
        if (unboundtech.module.UTModule.ASP.isEnabled()) {
            crossing(pages, all, "asp", unboundtech.common.graft.GraftRecipes.asp());
        }
        if (all.isEmpty()) {
            return;
        }
        // Скрещивание: Machina 14, Permutatio 12, Praecantatio 12, Sano 8 = 46 (T4).
        ResearchItem crossed = new ResearchItem(
                CROSSED_MACHINES, CATEGORY,
                new AspectList().add(Aspect.MECHANISM, 14).add(Aspect.EXCHANGE, 12)
                        .add(Aspect.MAGIC, 12).add(Aspect.HEAL, 8),
                6, 5, 3,
                icon(all.get(0)))
                .setParents(THAUM_NANOWEAVE)
                .setParentsHidden(VIS_COIL, VIS_CRYSTAL)
                .setPages(pages.toArray(new ResearchPage[0]));
        if (plates) {
            crossed.setParentsHidden(VIS_COIL, VIS_CRYSTAL, QUANT_VOID_PLATE);
        }
        crossed.registerResearchItem();
        // Мутация: Vitium 18, Permutatio 14, Corpus 14, Machina 10 = 56 (T5).
        new ResearchItem(
                MACHINE_MUTATION, CATEGORY,
                new AspectList().add(Aspect.TAINT, 18).add(Aspect.EXCHANGE, 14)
                        .add(Aspect.FLESH, 14).add(Aspect.MECHANISM, 10),
                6, 7, 3,
                new ItemStack(unboundtech.common.UTItems.glowingFlesh))
                .setParents(CROSSED_MACHINES)
                .setPages(new ResearchPage("unboundtech.research_page.MACHINE_MUTATION.1"),
                        new ResearchPage(unboundtech.common.graft.GraftRecipes.mutation(all.get(0))),
                        new ResearchPage("unboundtech.research_page.MACHINE_MUTATION.2"))
                .registerResearchItem();
        warp(CROSSED_MACHINES, 1);
        warp(MACHINE_MUTATION, 3);
        UTLog.info("Crossing: {} recipe(s)", all.size());
    }

    private static void crossing(java.util.List<ResearchPage> pages,
                                 java.util.List<unboundtech.common.graft.RecipeGraft> all, String addon,
                                 java.util.List<unboundtech.common.graft.RecipeGraft> made) {
        if (made.isEmpty()) {
            return;
        }
        pages.add(new ResearchPage("unboundtech.research_page.CROSSED_MACHINES." + addon));
        for (unboundtech.common.graft.RecipeGraft recipe : made) {
            pages.add(new ResearchPage(recipe));
        }
        all.addAll(made);
    }

    /** Рецепт берёт вещь с любым износом, а значку нужна обычная мета. */
    private static ItemStack icon(unboundtech.common.graft.RecipeGraft recipe) {
        return new ItemStack(recipe.getRecipeInput().getItem());
    }

    /** Запись модуля mets. Контракт тот же, что у {@link #registerAspLore()}. */
    public static void registerMetsLore() {
        ItemStack circuit = unboundtech.compat.ModItems.item(
                unboundtech.CompatIds.METS, "super_circuit", 0);
        new ResearchItem(
                TECHNO_MATERIALS, CATEGORY,
                new AspectList().add(Aspect.METAL, 4).add(Aspect.MECHANISM, 4)
                        .add(Aspect.ORDER, 2),
                1, -3, 1,
                circuit.isEmpty()
                        ? new ItemStack(net.minecraft.init.Items.IRON_INGOT)
                        : circuit)
                .setRound()
                .setSecondary()
                .setParents(INTRO)
                .setPages(
                        new ResearchPage("unboundtech.research_page.TECHNO_MATERIALS.1"),
                        new ResearchPage("unboundtech.research_page.TECHNO_MATERIALS.2"))
                .registerResearchItem();
        UTLog.info("Research {} registered (mets module)", TECHNO_MATERIALS);
    }
}
