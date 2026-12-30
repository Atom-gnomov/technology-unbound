package unboundtech.common;

import net.minecraft.item.ItemStack;
import thaumcraft.api.ThaumcraftApi;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.crafting.InfusionRecipe;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.tinkerer.kami.ItemKamiResource;
import unboundtech.UTLog;
import unboundtech.compat.ic2.IC2Handles;
import unboundtech.research.UTResearch;

/**
 * ИНФУЗИОННЫЕ рецепты мода — отдельно от арканных намеренно: матрица
 * платит эссенцией из банок, и составные аспекты здесь ЗАКОННЫ, а
 * гвард-тест «в арканных стоимостях только прималы» сторожит файлы
 * UTRecipes*T*.java построчно и не отличил бы одно от другого.
 */
public final class UTRecipesInfusion {

    private UTRecipesInfusion() {
    }

    /** Таум-углеродная ткань (`materials.md` §1): в тигле, поэтому составные аспекты законны и тут. */
    public static thaumcraft.api.crafting.CrucibleRecipe registerCarbonMesh() {
        ItemStack mesh = IC2Handles.item("crafting", "carbon_mesh");
        if (mesh.isEmpty()) {
            UTLog.warn("Thaum-Carbon Mesh recipe skipped: IC2 carbon mesh not found");
            return null;
        }
        return ThaumcraftApi.addCrucibleRecipe(
                UTResearch.THAUM_CARBON_MESH,
                new ItemStack(UTItems.thaumCarbonMesh),
                mesh,
                new AspectList().add(Aspect.METAL, 8).add(Aspect.MAGIC, 8).add(Aspect.CLOTH, 8));
    }

    /** Вис-Кристалл (`materials.md` §2). energy_crystal у IC2 отдельный предмет, не вариант crafting. */
    public static InfusionRecipe registerVisCrystal() {
        ItemStack crystal = anyCharge(IC2Handles.item("energy_crystal"));
        if (crystal.isEmpty()) {
            UTLog.warn("Vis Crystal recipe skipped: IC2 energy crystal not found");
            return null;
        }
        ItemStack shard = new ItemStack(ConfigItems.itemShard, 1, 6);
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.VIS_CRYSTAL,
                new ItemStack(UTItems.visCrystal),
                3,
                new AspectList().add(Aspect.ENERGY, 16).add(Aspect.CRYSTAL, 16).add(Aspect.MAGIC, 16),
                crystal,
                new ItemStack[]{shard, shard.copy(), shard.copy(), shard.copy()});
    }

    /** Вис-катушка (`materials.md` §3): тигель, как у ткани. */
    public static thaumcraft.api.crafting.CrucibleRecipe registerVisCoil() {
        ItemStack coil = IC2Handles.item("crafting", "coil");
        if (coil.isEmpty()) {
            UTLog.warn("Vis Coil recipe skipped: IC2 coil not found");
            return null;
        }
        return ThaumcraftApi.addCrucibleRecipe(
                UTResearch.VIS_COIL,
                new ItemStack(UTItems.visCoil),
                coil,
                new AspectList().add(Aspect.ENERGY, 6).add(Aspect.MAGIC, 6).add(Aspect.METAL, 4));
    }

    /** Таум-нановолокно (`materials.md` §4): из двух отрезов ткани два отреза нановолокна. */
    public static InfusionRecipe registerNanoweave() {
        ItemStack mesh = new ItemStack(UTItems.thaumCarbonMesh);
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.THAUM_NANOWEAVE,
                new ItemStack(UTItems.thaumNanoweave, 2),
                4,
                new AspectList().add(Aspect.CLOTH, 16).add(Aspect.MECHANISM, 16).add(Aspect.MAGIC, 16),
                mesh,
                new ItemStack[]{
                        mesh.copy(),
                        new ItemStack(ConfigItems.itemResource, 1, 3),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 6),
                });
    }

    /** Квант-пустотная пластина (`materials.md` §5): две за раз, по одному Пустотному Иридию на каждую. */
    public static InfusionRecipe registerQuantVoidPlate() {
        ItemStack iridium = IC2Handles.item("crafting", "iridium");
        if (iridium.isEmpty()) {
            UTLog.warn("Quant-Void Plate recipe skipped: IC2 iridium plate not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.QUANT_VOID_PLATE,
                new ItemStack(UTItems.quantVoidPlate, 2),
                8,
                new AspectList().add(Aspect.VOID, 24).add(Aspect.METAL, 24)
                        .add(Aspect.ENERGY, 16).add(Aspect.ARMOR, 8),
                iridium,
                new ItemStack[]{
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(ConfigItems.itemResource, 1, 16),
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(UTItems.visCrystal),
                });
    }

    /** Ихор-квантовая ткань (`materials.md` §6): две за раз. */
    public static InfusionRecipe registerIchorQuantCloth() {
        ItemStack iridium = IC2Handles.item("crafting", "iridium");
        if (iridium.isEmpty() || ConfigItems.itemKamiResource == null) {
            UTLog.warn("Ichor-Quant Cloth recipe skipped: IC2 iridium plate or ichorcloth not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.ICHOR_QUANT_CLOTH,
                new ItemStack(UTItems.ichorQuantCloth, 2),
                10,
                new AspectList().add(Aspect.CLOTH, 32).add(Aspect.MAGIC, 32)
                        .add(Aspect.ENERGY, 16).add(Aspect.AURA, 16),
                kami(ItemKamiResource.ICHORCLOTH),
                new ItemStack[]{
                        kami(ItemKamiResource.ICHORCLOTH),
                        new ItemStack(UTItems.thaumNanoweave),
                        iridium,
                        new ItemStack(UTItems.visCrystal),
                });
    }

    /**
     * Флюкс-Аркебуза (`flux_arquebus.md` §6): первый ствол, требующий
     * алтаря. Центр — Флюкс-Револьвер (расходуется), нестабильность 5
     * (нижняя граница вилки T4 после калибровки).
     */
    public static InfusionRecipe registerFluxArquebus() {
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.FLUX_ARQUEBUS,
                new ItemStack(UTItems.fluxArquebus),
                5,
                new AspectList().add(Aspect.WEAPON, 32).add(Aspect.FIRE, 24)
                        .add(Aspect.MECHANISM, 16).add(Aspect.MAGIC, 16),
                new ItemStack(UTItems.fluxRevolver),
                new ItemStack[]{
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 1),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 4),
                        new ItemStack(UTItems.thaumCarbonMesh),
                });
    }

    /**
     * Мортира Механистов (`mechanist_mortar.md` §6): нестабильность 9 —
     * нижняя граница T5, чуть тяжелее крафта Ихора, как положено
     * вершине оружейной ветки. Центр — продвинутый корпус машины IC2,
     * аркебуза расходуется.
     */
    /** Флюкс-Пулемёт (`flux_machinegun.md` §6). Аркебуза годится и потёртая. */
    public static InfusionRecipe registerFluxMachinegun() {
        ItemStack weave = new ItemStack(UTItems.thaumNanoweave);
        ItemStack circuit = IC2Handles.item("crafting", "advanced_circuit");
        if (circuit.isEmpty()) {
            UTLog.warn("Flux Machinegun recipe skipped: IC2 parts not found");
            return null;
        }
        InfusionRecipe recipe = new unboundtech.common.crafting.RecipeMachinegun(
                UTResearch.FLUX_MACHINEGUN,
                new ItemStack(UTItems.fluxMachinegun),
                9,
                new AspectList().add(Aspect.WEAPON, 56).add(Aspect.MECHANISM, 40)
                        .add(Aspect.FIRE, 28).add(Aspect.MAGIC, 26),
                new ItemStack(UTItems.fluxArquebus, 1,
                        net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE),
                new ItemStack[]{
                        new ItemStack(UTItems.voidIridium),
                        weave,
                        circuit,
                        new ItemStack(UTItems.temperedIngot),
                        weave.copy(),
                });
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        return recipe;
    }

    public static InfusionRecipe registerMechanistMortar() {
        ItemStack casing = IC2Handles.item("resource", "advanced_machine");
        ItemStack iridium = IC2Handles.item("crafting", "iridium");
        if (casing.isEmpty() || iridium.isEmpty()) {
            UTLog.warn("Mechanist Mortar recipe skipped: IC2 parts not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.MECHANIST_MORTAR,
                new ItemStack(unboundtech.common.UTBlocks.mechanistMortar),
                9,
                new AspectList().add(Aspect.WEAPON, 56).add(Aspect.MECHANISM, 40)
                        .add(Aspect.EARTH, 32).add(Aspect.MAGIC, 24),
                casing,
                new ItemStack[]{
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(UTItems.fluxArquebus),
                        new ItemStack(UTItems.temperedIngot),
                        iridium,
                        new ItemStack(ConfigItems.itemShard, 1, 3),
                });
    }

    /**
     * Фокус Заряда (`techno_foci.md` §6): матрица инфузии, нестабильность
     * 3. Центр по карточке — «пустой фокус ТК», которого в TC4 не
     * существует (второй такой случай после «флюкса конденсатора») —
     * адаптация: центр — Вис-катушка;
     * пьедесталы карточки сохранены.
     */
    /**
     * Пустотный Иридий (`void_iridium.md` §6): центр — иридиевая руда
     * IC2, нестабильность 8. ⚠️ Реализационная замена пьедесталов: в
     * ТК4 нет кристаллов Vacuos/Metallum (шарды только прималов) —
     * вместо них шард Perditio (дух Пустоты) и слиток таумия (Metallum);
     * зафиксировано канон-заметкой при коммите.
     */
    public static InfusionRecipe registerVoidIridium() {
        ItemStack ore = IC2Handles.item("misc_resource", "iridium_ore");
        if (ore.isEmpty()) {
            ore = IC2Handles.item("resource", "iridium_ore");
        }
        if (ore.isEmpty()) {
            UTLog.warn("Void Iridium recipe skipped: IC2 iridium ore not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.VOID_IRIDIUM,
                new ItemStack(UTItems.voidIridium),
                8,
                new AspectList().add(Aspect.VOID, 28).add(Aspect.METAL, 28)
                        .add(Aspect.MAGIC, 18).add(Aspect.EXCHANGE, 12),
                ore,
                new ItemStack[]{
                        new ItemStack(ConfigItems.itemResource, 1, 16),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(ConfigItems.itemResource, 1, 16),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemResource, 1, 2),
                });
    }

    /**
     * Иридиевый наконечник (`iridium_wand_components.md` §6): x2 за
     * крафт — их всегда нужно два; центр — иридиевая пластина IC2.
     */
    public static InfusionRecipe registerIridiumWandCap() {
        ItemStack plate = IC2Handles.item("crafting", "iridium");
        if (plate.isEmpty()) {
            UTLog.warn("Iridium Wand Cap recipe skipped: IC2 iridium plate not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.IRIDIUM_WAND_CAP,
                new ItemStack(UTItems.iridiumWandCap, 2),
                5,
                new AspectList().add(Aspect.MAGIC, 24).add(Aspect.ORDER, 16)
                        .add(Aspect.ENTROPY, 16).add(Aspect.METAL, 12),
                IC2Handles.withCount(plate, 2),
                new ItemStack[]{
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(ConfigItems.itemShard, 1, 4),
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                });
    }

    /** Иридиевый стержень (`iridium_wand_components.md` §6): центр — Сердце Колосса. */
    /** §6: Пулемёт и Сердце внутрь; вторая половина рецепта из IC2. */
    public static InfusionRecipe registerDisintegrator() {
        ItemStack crystal = anyCharge(IC2Handles.item("lapotron_crystal"));
        if (crystal.isEmpty()) {
            UTLog.warn("Disintegrator recipe skipped: IC2 lapotron crystal not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.DISINTEGRATOR,
                new ItemStack(UTItems.disintegrator),
                9,
                new AspectList().add(Aspect.ENTROPY, 64).add(Aspect.WEAPON, 48)
                        .add(Aspect.MAGIC, 32).add(Aspect.MECHANISM, 32).add(Aspect.VOID, 24),
                new ItemStack(UTItems.colossusHeart),
                new ItemStack[]{
                        anyCharge(new ItemStack(UTItems.fluxMachinegun)),   // износ тоже в мете
                        new ItemStack(UTItems.quantVoidPlate),
                        crystal,
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(UTItems.quantVoidPlate),
                        new ItemStack(UTItems.thaumNanoweave),
                });
    }

    /** §6: в моде Пустотный Иридий слитком, блока у него нет, поэтому в центре слиток. */
    public static InfusionRecipe registerAspectSynthesizer() {
        ItemStack mfsu = IC2Handles.item("te", "mfsu");
        if (mfsu.isEmpty()) {
            UTLog.warn("Aspect Synthesizer recipe skipped: IC2 MFSU not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.ASPECT_SYNTHESIZER,
                new ItemStack(UTBlocks.aspectSynthesizer),
                10,
                new AspectList().add(Aspect.MAGIC, 64).add(Aspect.EXCHANGE, 48)
                        .add(Aspect.ENERGY, 32).add(Aspect.MECHANISM, 32).add(Aspect.VOID, 24),
                new ItemStack(UTItems.voidIridium),
                new ItemStack[]{
                        new ItemStack(UTItems.colossusHeart),
                        new ItemStack(ConfigItems.itemResource, 1, 16),
                        mfsu,
                        new ItemStack(UTBlocks.resonantSplitter),
                        new ItemStack(ConfigItems.itemResource, 1, 16),
                        new ItemStack(thaumcraft.common.config.ConfigBlocks.blockJar, 1, 0),
                });
    }

    /** §6: меч сохраняет режим, имя и зачарования. */
    @SuppressWarnings("unchecked")
    public static InfusionRecipe registerIchorIridiumBlade() {
        if (ConfigItems.itemKamiResource == null
                || ConfigItems.itemIchorSwordAdv == null) {
            UTLog.warn("Ichor-Iridium Blade recipe skipped: ichor sword not found");
            return null;
        }
        InfusionRecipe recipe = new unboundtech.common.crafting.RecipeBlade(
                UTResearch.ICHOR_IRIDIUM_BLADE,
                new ItemStack(UTItems.ichorIridiumBlade),
                10,
                new AspectList().add(Aspect.MAGIC, 64).add(Aspect.WEAPON, 48)
                        .add(Aspect.METAL, 40).add(Aspect.ENTROPY, 32).add(Aspect.TAINT, 16),
                new ItemStack(ConfigItems.itemIchorSwordAdv),
                new ItemStack[]{
                        new ItemStack(UTItems.colossusHeart),
                        new ItemStack(UTItems.quantVoidPlate),
                        new ItemStack(UTItems.ichorQuantCloth),
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(UTItems.quantVoidPlate),
                        kami(ItemKamiResource.ICHOR),
                });
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        return recipe;
    }

    public static InfusionRecipe registerIridiumWandRod() {
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.IRIDIUM_WAND_ROD,
                new ItemStack(UTItems.iridiumWandRod),
                8,
                new AspectList().add(Aspect.MAGIC, 40).add(Aspect.ENERGY, 32)
                        .add(Aspect.MECHANISM, 24).add(Aspect.VOID, 16),
                new ItemStack(UTItems.colossusHeart),
                new ItemStack[]{
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(ConfigItems.itemWandRod, 1, 2),
                        new ItemStack(UTItems.thaumNanoweave),
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(ConfigItems.itemShard, 1, 0),
                });
    }

    /**
     * Сингулятор (`singulator.md` §6): центр — МФЭ IC2, нестабильность 6.
     */
    public static InfusionRecipe registerSingulator() {
        ItemStack mfe = IC2Handles.item("te", "mfe");
        if (mfe.isEmpty()) {
            UTLog.warn("Singulator recipe skipped: IC2 MFE not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.SINGULATOR,
                new ItemStack(unboundtech.common.UTBlocks.singulator),
                6,
                new AspectList().add(Aspect.MAGIC, 32).add(Aspect.ENERGY, 24)
                        .add(Aspect.ORDER, 16).add(Aspect.MECHANISM, 16),
                mfe,
                new ItemStack[]{
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(UTItems.iridiumWandCap),
                        new ItemStack(UTItems.visCrystal),
                        new ItemStack(UTItems.voidIridium),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(UTItems.temperedIngot),
                });
    }

    /**
     * Вис-Кромка (`vis_edge.md` §6): центр — углеволоконная пластина
     * IC2; регистрируется только при наличии нано-сабли (§6: без
     * энергоклинков объекта в игре не появляется).
     */
    public static InfusionRecipe registerVisEdge() {
        if (IC2Handles.item("nano_saber").isEmpty()) {
            UTLog.warn("Vis Edge skipped: no IC2 nano saber — no energy blades");
            return null;
        }
        ItemStack plate = IC2Handles.item("crafting", "carbon_plate");
        if (plate.isEmpty()) {
            UTLog.warn("Vis Edge recipe skipped: IC2 carbon plate not found");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.VIS_EDGE,
                new ItemStack(UTItems.visEdge),
                5,
                new AspectList().add(Aspect.WEAPON, 28).add(Aspect.ENTROPY, 24)
                        .add(Aspect.MAGIC, 18).add(Aspect.FIRE, 12),
                plate,
                new ItemStack[]{
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(ConfigItems.itemShard, 1, 1),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 0),
                });
    }

    /**
     * Резонансный Амулет (`protective_baubles.md` §6): центр — ОБЫЧНЫЙ
     * амулет ТК (ItemBaubleBlanks мета 0), нестабильность 5.
     */
    public static InfusionRecipe registerResonanceAmulet() {
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.PROTECTIVE_BAUBLES,
                new ItemStack(UTItems.resonanceAmulet),
                5,
                new AspectList().add(Aspect.MAGIC, 32).add(Aspect.ORDER, 24)
                        .add(Aspect.ARMOR, 24).add(Aspect.MECHANISM, 16),
                new ItemStack(ConfigItems.itemBaubleBlanks, 1, 0),
                new ItemStack[]{
                        new ItemStack(ConfigItems.itemShard, 1, 4),
                        new ItemStack(ConfigItems.itemShard, 1, 3),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(UTItems.visCrystal),
                });
    }

    /**
     * Тесла-Пояс (`protective_baubles.md` §6): центр — ОБЫЧНЫЙ пояс ТК
     * (ItemBaubleBlanks мета 2), нестабильность 5.
     */
    public static InfusionRecipe registerTeslaGirdle() {
        // §6: ЛапПак или энергокристалл — подменять их инготом нельзя,
        // иначе рецепт теряет смысл (вердикт скептика)
        ItemStack battery = anyCharge(IC2Handles.item("lappack"));
        if (battery.isEmpty()) {
            battery = anyCharge(IC2Handles.item("energy_crystal"));
        }
        if (battery.isEmpty()) {
            UTLog.warn("Tesla Girdle recipe skipped: no IC2 lappack/energy crystal");
            return null;
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.PROTECTIVE_BAUBLES,
                new ItemStack(UTItems.teslaGirdle),
                5,
                new AspectList().add(Aspect.ENERGY, 32).add(Aspect.ARMOR, 24)
                        .add(Aspect.MECHANISM, 20).add(Aspect.AIR, 16),
                new ItemStack(ConfigItems.itemBaubleBlanks, 1, 2),
                new ItemStack[]{
                        new ItemStack(UTItems.visCoil),
                        new ItemStack(ConfigItems.itemShard, 1, 0),
                        new ItemStack(UTItems.visCoil),
                        new ItemStack(UTItems.temperedIngot),
                        battery,
                });
    }

    /**
     * Нано-Таум (`nano_thaum_armor.md` §6): центр — часть нано-брони IC2,
     * нестабильность 6. На каждую часть ровно восемь пьедесталов, чтобы их
     * можно было расставить симметрично. Поэтому к набору карточки добавлены
     * Очки Откровения у шлема и второй свинец у поножей. Боевые
     * таум-ботинки в порте есть, но без рецепта: их место занимают ботинки
     * из закалённого таумия.
     */
    public static InfusionRecipe[] registerNanoThaum() {
        ItemStack lead = IC2Handles.item("plate", "lead");
        ItemStack[] nano = {
                anyCharge(IC2Handles.item("nano_helmet")),
                anyCharge(IC2Handles.item("nano_chestplate")),
                anyCharge(IC2Handles.item("nano_leggings")),
                anyCharge(IC2Handles.item("nano_boots"))};
        ItemStack jetpack = anyCharge(IC2Handles.item("jetpack_electric"));
        boolean complete = !lead.isEmpty() && !jetpack.isEmpty();
        for (ItemStack part : nano) {
            complete &= !part.isEmpty();
        }
        if (!complete) {
            UTLog.warn("Nano-Thaum recipes skipped: IC2 nano armour parts not found");
            return null;
        }
        // Ранец уже внутри: второй IC2 прикрепил бы впустую.
        ic2.core.item.armor.jetpack.JetpackAttachmentRecipe.blacklistedItems
                .add(UTItems.nanoThaumChestplate);
        return new InfusionRecipe[]{
                nanoThaum(UTItems.nanoThaumHelmet, nano[0], lead,
                        ConfigItems.itemHelmFortress, anyCharge(new ItemStack(ConfigItems.itemGoggles))),
                nanoThaum(UTItems.nanoThaumChestplate, nano[1], lead,
                        ConfigItems.itemChestFortress, jetpack),
                nanoThaum(UTItems.nanoThaumLeggings, nano[2], lead,
                        ConfigItems.itemLegsFortress, lead),
                nanoThaum(UTItems.nanoThaumBoots, nano[3], lead,
                        UTItems.temperedBoots, anyCharge(new ItemStack(ConfigItems.itemBootsTraveller)))};
    }

    /** Износ и заряд особой вещи снимает вызывающий: пластины IC2 различаются метой. */
    private static InfusionRecipe nanoThaum(net.minecraft.item.Item result, ItemStack nano,
                                            ItemStack lead, net.minecraft.item.Item armour,
                                            ItemStack special) {
        ItemStack voidMetal = new ItemStack(ConfigItems.itemResource, 1, 16);
        ItemStack weave = new ItemStack(UTItems.thaumNanoweave);
        return armourInfusion(UTResearch.NANO_THAUM_ARMOR, result, 6,
                new AspectList().add(Aspect.MAGIC, 32).add(Aspect.MECHANISM, 24)
                        .add(Aspect.ARMOR, 24).add(Aspect.ENERGY, 16).add(Aspect.METAL, 16),
                nano,
                anyCharge(new ItemStack(armour)), voidMetal, weave,
                new ItemStack(UTItems.visCrystal),
                special.copy(), voidMetal.copy(), weave.copy(), lead.copy());
    }

    /** Квантовый костюм IC2: шлем, нагрудник, поножи, ботинки; null, если чего-то нет. */
    private static ItemStack[] quantumSuit() {
        ItemStack[] suit = {
                anyCharge(IC2Handles.item("quantum_helmet")),
                anyCharge(IC2Handles.item("quantum_chestplate")),
                anyCharge(IC2Handles.item("quantum_leggings")),
                anyCharge(IC2Handles.item("quantum_boots"))};
        for (ItemStack part : suit) {
            if (part.isEmpty()) {
                return null;
            }
        }
        return suit;
    }

    /**
     * Квант-Пустотный (`quantum_hybrid_armour.md` §6, путь А). Как и у
     * Нано-Таума, пьедесталов восемь, чтобы их можно было расставить
     * симметрично: к набору карточки добавлены часть Нано-Таума (§2 зовёт его
     * обязательной ступенью), второй свинец и слиток пустотного металла.
     */
    public static InfusionRecipe[] registerQuantVoid() {
        ItemStack lead = IC2Handles.item("plate", "lead");
        ItemStack[] suit = quantumSuit();
        if (suit == null || lead.isEmpty()) {
            UTLog.warn("Quantum Void recipes skipped: IC2 quantum suit or lead plate not found");
            return null;
        }
        // Ранец уже внутри, а Ихорный летает сам: второй IC2 прикрепил бы впустую.
        ic2.core.item.armor.jetpack.JetpackAttachmentRecipe.blacklistedItems
                .add(UTItems.quantVoidChestplate);
        ic2.core.item.armor.jetpack.JetpackAttachmentRecipe.blacklistedItems
                .add(UTItems.quantIchorChestplate);
        net.minecraft.item.Item[] results = {UTItems.quantVoidHelmet, UTItems.quantVoidChestplate,
                UTItems.quantVoidLeggings, UTItems.quantVoidBoots};
        net.minecraft.item.Item[] voidArmour = {ConfigItems.itemHelmVoid, ConfigItems.itemChestVoid,
                ConfigItems.itemLegsVoid, ConfigItems.itemBootsVoid};
        InfusionRecipe[] recipes = new InfusionRecipe[4];
        for (int i = 0; i < recipes.length; i++) {
            recipes[i] = armourInfusion(UTResearch.QUANT_VOID_ARMOR, results[i], 12,
                    new AspectList().add(Aspect.VOID, 48).add(Aspect.MAGIC, 40)
                            .add(Aspect.ARMOR, 32).add(Aspect.METAL, 24),
                    suit[i],
                    anyCharge(new ItemStack(voidArmour[i])),
                    new ItemStack(UTItems.quantVoidPlate),
                    anyCharge(new ItemStack(nanoThaumPart(i))),
                    lead.copy(),
                    new ItemStack(ConfigItems.itemEldritchObject, 1, 0),
                    new ItemStack(UTItems.quantVoidPlate),
                    new ItemStack(ConfigItems.itemResource, 1, 16),
                    lead.copy());
        }
        return recipes;
    }

    /**
     * Квант-Ихорный (§6, путь Б). Великого Кристалла Завесы в порте нет, его
     * место занимают осколки Незера и Края: Завеса лежит между мирами.
     */
    public static InfusionRecipe[] registerQuantIchor() {
        ItemStack lead = IC2Handles.item("plate", "lead");
        ItemStack[] suit = quantumSuit();
        if (suit == null || lead.isEmpty() || ConfigItems.itemKamiResource == null) {
            UTLog.warn("Quantum Ichor recipes skipped: IC2 quantum suit, lead plate or ichor not found");
            return null;
        }
        InfusionRecipe[] recipes = new InfusionRecipe[4];
        for (int i = 0; i < recipes.length; i++) {
            recipes[i] = armourInfusion(UTResearch.QUANT_ICHOR_ARMOR, quantIchorPart(i), 15,
                    new AspectList().add(Aspect.MAGIC, 64).add(Aspect.AURA, 48)
                            .add(Aspect.ARMOR, 32).add(Aspect.GREED, 24),
                    suit[i],
                    new ItemStack(UTItems.ichorQuantCloth), kami(ItemKamiResource.ICHORIUM),
                    kami(ItemKamiResource.NETHER_SHARD), lead.copy(),
                    new ItemStack(UTItems.ichorQuantCloth), kami(ItemKamiResource.ICHORIUM),
                    kami(ItemKamiResource.ENDER_SHARD), anyCharge(new ItemStack(nanoThaumPart(i))));
        }
        return recipes;
    }

    /** Мостик §4.4: Пустотная часть становится Ихорной на треть дешевле. Обратного пути нет. */
    public static InfusionRecipe[] registerQuantRecast() {
        net.minecraft.item.Item[] sources = {UTItems.quantVoidHelmet, UTItems.quantVoidChestplate,
                UTItems.quantVoidLeggings, UTItems.quantVoidBoots};
        InfusionRecipe[] recipes = new InfusionRecipe[4];
        for (int i = 0; i < recipes.length; i++) {
            recipes[i] = armourInfusion(UTResearch.QUANT_ICHOR_ARMOR, quantIchorPart(i), 15,
                    new AspectList().add(Aspect.MAGIC, 45).add(Aspect.AURA, 34)
                            .add(Aspect.ARMOR, 22).add(Aspect.GREED, 17),
                    anyCharge(new ItemStack(sources[i])),
                    new ItemStack(UTItems.ichorQuantCloth), kami(ItemKamiResource.ICHORIUM),
                    kami(ItemKamiResource.NETHER_SHARD),
                    new ItemStack(UTItems.ichorQuantCloth), kami(ItemKamiResource.ICHORIUM),
                    kami(ItemKamiResource.ENDER_SHARD));
        }
        return recipes;
    }

    private static net.minecraft.item.Item quantIchorPart(int index) {
        return new net.minecraft.item.Item[]{UTItems.quantIchorHelmet, UTItems.quantIchorChestplate,
                UTItems.quantIchorLeggings, UTItems.quantIchorBoots}[index];
    }

    private static net.minecraft.item.Item nanoThaumPart(int index) {
        return new net.minecraft.item.Item[]{UTItems.nanoThaumHelmet, UTItems.nanoThaumChestplate,
                UTItems.nanoThaumLeggings, UTItems.nanoThaumBoots}[index];
    }

    private static ItemStack kami(int meta) {
        return new ItemStack(ConfigItems.itemKamiResource, 1, meta);
    }

    /** Наполнение, после которого броня сохраняет зачарования, имя и заряд. */
    @SuppressWarnings("unchecked")
    private static InfusionRecipe armourInfusion(String research, net.minecraft.item.Item result,
                                                 int instability, AspectList aspects,
                                                 ItemStack central, ItemStack... pedestals) {
        InfusionRecipe recipe = new unboundtech.common.crafting.RecipeUpgradeInfusion(
                research, new ItemStack(result), instability, aspects, central, pedestals);
        ThaumcraftApi.getCraftingRecipes().add(recipe);
        return recipe;
    }

    /**
     * Батарейки IC2 кодируют заряд МЕТАДАННЫМИ (IPseudoDamageItem), а
     * InfusionRecipe сверяет мету точно — иначе матрица приняла бы
     * только разряженный кристалл (вердикт решателя).
     */
    static ItemStack anyCharge(ItemStack stack) {
        return stack.isEmpty() ? stack : new ItemStack(stack.getItem(), 1,
                net.minecraftforge.oredict.OreDictionary.WILDCARD_VALUE);
    }

    public static InfusionRecipe registerFocusCharge() {
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.FOCUS_CHARGE,
                new ItemStack(UTItems.focusCharge),
                3,
                new AspectList().add(Aspect.MAGIC, 24).add(Aspect.ENERGY, 20)
                        .add(Aspect.MECHANISM, 16),
                new ItemStack(UTItems.visCoil),
                new ItemStack[]{
                        new ItemStack(ConfigItems.itemShard, 1, 4),
                        new ItemStack(UTItems.temperedIngot),
                        new ItemStack(ConfigItems.itemShard, 1, 1),
                        new ItemStack(UTItems.temperedIngot),
                });
    }

    public static InfusionRecipe registerFocusDecay() {
        if (!unboundtech.module.UTModule.RADIATION.isEnabled()) {
            return null;   // без радиации не из чего и незачем
        }
        return ThaumcraftApi.addInfusionCraftingRecipe(
                UTResearch.FOCUS_DECAY,
                new ItemStack(UTItems.focusDecay),
                6,
                new AspectList().add(Aspect.ENTROPY, 32).add(Aspect.POISON, 24)
                        .add(Aspect.MAGIC, 24).add(Aspect.ENERGY, 16),
                new ItemStack(UTItems.visCrystal),
                new ItemStack[]{
                        new ItemStack(UTItems.glowingFlesh),
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(UTBlocks.radCrust),
                        new ItemStack(UTItems.glowingFlesh),
                        new ItemStack(ConfigItems.itemShard, 1, 5),
                        new ItemStack(UTItems.thaumCarbonMesh),
                });
    }
}
