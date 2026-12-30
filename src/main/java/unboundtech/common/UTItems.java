package unboundtech.common;

import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.EnumHelper;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.oredict.OreDictionary;
import unboundtech.UnboundTech;
import unboundtech.common.items.ItemCartridge;
import unboundtech.common.items.ItemVoidIridium;
import unboundtech.common.items.ItemElectricScribingTools;
import unboundtech.common.items.ItemFluxArquebus;
import unboundtech.common.items.ItemFluxRevolver;
import unboundtech.common.items.ItemChargedSpark;
import unboundtech.common.items.ItemFocusCharge;
import unboundtech.common.items.ItemSchemaRing;
import unboundtech.common.items.ItemFluxCharge;
import unboundtech.common.items.ItemNanoThaumArmor;
import unboundtech.common.items.ItemNanoThaumBoots;
import unboundtech.common.items.ItemNanoThaumChestplate;
import unboundtech.common.items.ItemQuantIchorArmor;
import unboundtech.common.items.ItemQuantVoidArmor;
import unboundtech.common.items.ItemQuantVoidChestplate;
import unboundtech.common.items.ItemTemperedArmor;
import unboundtech.common.items.ItemThaumicOverclocker;
import unboundtech.common.items.ItemTemperedTools;
import unboundtech.common.items.ItemUTResource;

/**
 * Реестр предметов мода (тир T2, `03_progression.md` §2).
 *
 * Предметы, как и блоки, регистрируются ВСЕГДА — иначе мир с ними ломается
 * при выключенном модуле; гейт модуля решает судьбу рецептов и исследований,
 * а не самого предмета.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTItems {

    public static final String TEMPERED_INGOT = "tempered_thaumium_ingot";
    public static final String THAUM_CARBON_MESH = "thaum_carbon_mesh";
    public static final String VIS_CRYSTAL = "vis_crystal";
    public static final String VIS_COIL = "vis_coil";
    public static final String THAUM_NANOWEAVE = "thaum_nanoweave";
    public static final String QUANT_VOID_PLATE = "quant_void_plate";
    public static final String ICHOR_QUANT_CLOTH = "ichor_quant_cloth";
    public static final String TEMPERED_HELMET = "tempered_helmet";
    public static final String TEMPERED_CHESTPLATE = "tempered_chestplate";
    public static final String TEMPERED_LEGGINGS = "tempered_leggings";
    public static final String TEMPERED_BOOTS = "tempered_boots";
    public static final String TEMPERED_SWORD = "tempered_sword";
    public static final String TEMPERED_PICKAXE = "tempered_pickaxe";
    public static final String TEMPERED_AXE = "tempered_axe";
    public static final String TEMPERED_SHOVEL = "tempered_shovel";
    public static final String TEMPERED_HOE = "tempered_hoe";
    public static final String ELECTRIC_SCRIBING = "electric_scribing_tools";
    /** T3: сгущённый флюкс, сырьё флюкс-патрона (`flux_condenser.md` §4.2). */
    public static final String FLUX_CHARGE = "flux_charge";
    /** T3: апгрейд машин IC2 — скорость за эссенцию (`thaumic_overclocker.md`). */
    public static final String THAUMIC_OVERCLOCKER = "thaumic_overclocker";
    /** ПРОТОТИП T4 (только внешний вид, решение владельца). */
    public static final String CASING = "casing";
    public static final String CARTRIDGE_INCENDIARY = "cartridge_incendiary";
    public static final String CARTRIDGE_ILLUMINATING = "cartridge_illuminating";
    public static final String FLUX_REVOLVER = "flux_revolver";
    public static final String FLUX_ARQUEBUS = "flux_arquebus";
    public static final String FLUX_MACHINEGUN = "flux_machinegun";
    public static final String CARTRIDGE_VIS = "cartridge_vis";
    public static final String CARTRIDGE_FLUX = "cartridge_flux";
    public static final String CARTRIDGE_BALL = "cartridge_ball";
    public static final String CARTRIDGE_SPARK = "cartridge_spark";
    public static final String VOID_IRIDIUM = "void_iridium";
    public static final String IRIDIUM_WAND_CAP = "iridium_wand_cap";
    public static final String IRIDIUM_WAND_ROD = "iridium_wand_rod";
    public static final String DISINTEGRATOR = "disintegrator";
    public static final String ICHOR_IRIDIUM_BLADE = "ichor_iridium_blade";
    public static final String VIS_EDGE = "vis_edge";
    public static final String CARTRIDGE_BELT = "cartridge_belt";
    public static final String RESONANCE_AMULET = "resonance_amulet";
    public static final String TESLA_GIRDLE = "tesla_girdle";
    public static final String FOCUS_CHARGE = "focus_charge";
    public static final String CHARGED_SPARK = "charged_spark";
    public static final String COLOSSUS_HEART = "colossus_heart";
    public static final String MECHANIST_SHUNT = "mechanist_shunt";
    public static final String ARCHIVE_KEY = "archive_key";
    public static final String RING_FRAME = "ring_frame";
    public static final String RING_DRIVE = "ring_drive";
    public static final String RING_STRIDE = "ring_stride";
    public static final String RING_BRACE = "ring_brace";

    public static final String QUANT_VOID_HELMET = "quant_void_helmet";
    public static final String QUANT_VOID_CHESTPLATE = "quant_void_chestplate";
    public static final String QUANT_VOID_LEGGINGS = "quant_void_leggings";
    public static final String QUANT_VOID_BOOTS = "quant_void_boots";
    public static final String QUANT_ICHOR_HELMET = "quant_ichor_helmet";
    public static final String QUANT_ICHOR_CHESTPLATE = "quant_ichor_chestplate";
    public static final String QUANT_ICHOR_LEGGINGS = "quant_ichor_leggings";
    public static final String QUANT_ICHOR_BOOTS = "quant_ichor_boots";

    public static final String NANO_THAUM_HELMET = "nano_thaum_helmet";
    public static final String NANO_THAUM_CHESTPLATE = "nano_thaum_chestplate";
    public static final String NANO_THAUM_LEGGINGS = "nano_thaum_leggings";
    public static final String NANO_THAUM_BOOTS = "nano_thaum_boots";

    /** Оредикт материала (`tempered_thaumium.md`). */
    public static final String ORE_INGOT = "ingotTemperedThaumium";
    /** Оредикт таумия ТК — материал починки ключа. */
    public static final String ORE_THAUMIUM = "ingotThaumium";

    /**
     * `tempered_thaumium_tools.md` §5: алмаз с прочностью ×1.2.
     * Порядок аргументов: уровень добычи, прочность, скорость, урон,
     * зачаровываемость.
     */
    public static final Item.ToolMaterial TOOL_MATERIAL = EnumHelper.addToolMaterial(
            "TEMPERED_THAUMIUM", 3, 1873, 8.0F, 3.0F, 10);

    /**
     * `tempered_thaumium_armor.md` §5. Массив поглощения индексируется
     * СЛОТОМ ({@code EntityEquipmentSlot.getIndex()}): ботинки, поножи,
     * нагрудник, шлем — то есть 3 / 7 / 10 / 4 при канонных
     * «шлем 4, нагрудник 10, поножи 7, ботинки 3». Сумма 24 = алмаз ×1.2.
     */
    public static final ItemArmor.ArmorMaterial ARMOR_MATERIAL = EnumHelper.addArmorMaterial(
            "TEMPERED_THAUMIUM", UnboundTech.MODID + ":tempered", 30,
            new int[]{3, 7, 10, 4}, 6, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 1.0F);

    public static Item temperedIngot;
    /** Промежуточные материалы (`docs/design/materials.md`). */
    public static Item thaumCarbonMesh;
    public static Item visCrystal;
    public static Item visCoil;
    public static Item crystalDust;
    public static Item syntheticShard;
    public static Item thaumNanoweave;
    public static Item quantVoidPlate;
    public static Item ichorQuantCloth;
    public static Item temperedHelmet;
    public static Item temperedChestplate;
    public static Item temperedLeggings;
    public static Item temperedBoots;
    public static Item temperedSword;
    public static Item temperedPickaxe;
    public static Item temperedAxe;
    public static Item temperedShovel;
    public static Item temperedHoe;
    public static Item electricScribingTools;
    public static Item fluxCharge;
    public static Item thaumicOverclocker;
    public static Item nanoThaumHelmet;
    public static Item nanoThaumChestplate;
    public static Item nanoThaumLeggings;
    public static Item nanoThaumBoots;
    public static Item quantVoidHelmet;
    public static Item quantVoidChestplate;
    public static Item quantVoidLeggings;
    public static Item quantVoidBoots;
    public static Item quantIchorHelmet;
    public static Item quantIchorChestplate;
    public static Item quantIchorLeggings;
    public static Item quantIchorBoots;
    public static Item casing;
    public static Item cartridgeIncendiary;
    public static Item cartridgeIlluminating;
    public static Item fluxRevolver;
    public static Item fluxArquebus;
    /** Из архива Разлома (`flux_arquebus.md` §4.2). */
    public static Item mechanistArquebus;
    /** Предохранитель второго генератора (`docs/design/rift_halls.md`). */
    public static Item mechanistFuse;
    public static Item fluxMachinegun;
    public static Item cartridgeVis;
    public static Item cartridgeFlux;
    public static Item cartridgeBall;
    public static Item cartridgeSpark;
    public static Item voidIridium;
    public static Item iridiumWandCap;
    public static Item iridiumWandRod;
    public static Item disintegrator;
    public static Item ichorIridiumBlade;
    public static Item visEdge;
    public static Item cartridgeBelt;
    public static Item resonanceAmulet;
    public static Item teslaGirdle;
    public static Item focusCharge;
    public static Item chargedSpark;
    public static Item colossusHeart;
    public static Item mechanistShunt;
    public static Item mechanistPda;
    public static Item archiveKey;
    public static Item glowingFlesh;
    public static Item sporeSac;
    public static Item dirtyAlumentum;
    /** Только с ASP; иначе null. */
    public static Item transmutationSheet;
    public static Item focusDecay;
    public static Item ringFrame;
    public static Item ringDrive;
    public static Item ringStride;
    public static Item ringBrace;

    /**
     * Нано-Таум (`nano_thaum_armor.md` §5): очки 4/9/7/4, зачаровываемость 30.
     * Это защита разряженной брони, поглощение считает {@link ItemNanoThaumArmor}.
     */
    public static final ItemArmor.ArmorMaterial NANO_THAUM = EnumHelper.addArmorMaterial(
            "NANO_THAUM", UnboundTech.MODID + ":nano_thaum", 40,
            new int[]{4, 7, 9, 4}, 30, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.5F);

    /** Квант-Гибрид (`quantum_hybrid_armour.md` §5): 4/9/8/4, пока есть заряд. */
    public static final ItemArmor.ArmorMaterial QUANT_HYBRID = EnumHelper.addArmorMaterial(
            "QUANT_HYBRID", UnboundTech.MODID + ":quant_hybrid", 40,
            new int[]{4, 8, 9, 4}, 30, SoundEvents.ITEM_ARMOR_EQUIP_IRON, 0.0F);

    private UTItems() {
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        thaumCarbonMesh = make(new ItemUTResource("unboundtech.tooltip.thaum_carbon_mesh"), THAUM_CARBON_MESH);
        visCrystal = make(new ItemUTResource("unboundtech.tooltip.vis_crystal"), VIS_CRYSTAL);
        crystalDust = make(new unboundtech.common.items.ItemSixAspects("unboundtech.tooltip.crystal_dust"),
                "crystal_dust");
        syntheticShard = make(new unboundtech.common.items.ItemSixAspects("unboundtech.tooltip.synthetic_shard"),
                "synthetic_shard");
        visCoil = make(new ItemUTResource("unboundtech.tooltip.vis_coil"), VIS_COIL);
        thaumNanoweave = make(new ItemUTResource("unboundtech.tooltip.thaum_nanoweave"), THAUM_NANOWEAVE);
        quantVoidPlate = make(new ItemUTResource("unboundtech.tooltip.quant_void_plate"), QUANT_VOID_PLATE);
        ichorQuantCloth = make(new ItemUTResource("unboundtech.tooltip.ichor_quant_cloth"), ICHOR_QUANT_CLOTH);
        temperedIngot = make(new ItemUTResource("unboundtech.tooltip.tempered_ingot"),
                TEMPERED_INGOT);

        temperedHelmet = make(new ItemTemperedArmor(ARMOR_MATERIAL, EntityEquipmentSlot.HEAD),
                TEMPERED_HELMET);
        temperedChestplate = make(new ItemTemperedArmor(ARMOR_MATERIAL, EntityEquipmentSlot.CHEST),
                TEMPERED_CHESTPLATE);
        temperedLeggings = make(new ItemTemperedArmor(ARMOR_MATERIAL, EntityEquipmentSlot.LEGS),
                TEMPERED_LEGGINGS);
        temperedBoots = make(new ItemTemperedArmor(ARMOR_MATERIAL, EntityEquipmentSlot.FEET),
                TEMPERED_BOOTS);

        temperedSword = make(new ItemTemperedTools.Sword(TOOL_MATERIAL), TEMPERED_SWORD);
        temperedPickaxe = make(new ItemTemperedTools.Pickaxe(TOOL_MATERIAL), TEMPERED_PICKAXE);
        temperedAxe = make(new ItemTemperedTools.Axe(TOOL_MATERIAL), TEMPERED_AXE);
        temperedShovel = make(new ItemTemperedTools.Spade(TOOL_MATERIAL), TEMPERED_SHOVEL);
        temperedHoe = make(new ItemTemperedTools.Hoe(TOOL_MATERIAL), TEMPERED_HOE);

        electricScribingTools = make(new ItemElectricScribingTools(), ELECTRIC_SCRIBING);
        if (unboundtech.module.UTModule.ASP.isEnabled()) {
            transmutationSheet = make(new unboundtech.common.items.ItemTransmutationSheet(), "transmutation_sheet");
        }
        fluxCharge = make(new ItemFluxCharge(), FLUX_CHARGE);
        thaumicOverclocker = make(new ItemThaumicOverclocker(), THAUMIC_OVERCLOCKER);
        quantVoidHelmet = make(new ItemQuantVoidArmor(QUANT_HYBRID,
                EntityEquipmentSlot.HEAD), QUANT_VOID_HELMET);
        quantVoidChestplate = make(new ItemQuantVoidChestplate(QUANT_HYBRID), QUANT_VOID_CHESTPLATE);
        quantVoidLeggings = make(new ItemQuantVoidArmor(QUANT_HYBRID,
                EntityEquipmentSlot.LEGS), QUANT_VOID_LEGGINGS);
        quantVoidBoots = make(new ItemQuantVoidArmor(QUANT_HYBRID,
                EntityEquipmentSlot.FEET), QUANT_VOID_BOOTS);
        quantIchorHelmet = make(new ItemQuantIchorArmor(QUANT_HYBRID,
                EntityEquipmentSlot.HEAD), QUANT_ICHOR_HELMET);
        quantIchorChestplate = make(new ItemQuantIchorArmor(QUANT_HYBRID,
                EntityEquipmentSlot.CHEST), QUANT_ICHOR_CHESTPLATE);
        quantIchorLeggings = make(new ItemQuantIchorArmor(QUANT_HYBRID,
                EntityEquipmentSlot.LEGS), QUANT_ICHOR_LEGGINGS);
        quantIchorBoots = make(new ItemQuantIchorArmor(QUANT_HYBRID,
                EntityEquipmentSlot.FEET), QUANT_ICHOR_BOOTS);
        nanoThaumHelmet = make(new ItemNanoThaumArmor(NANO_THAUM,
                EntityEquipmentSlot.HEAD), NANO_THAUM_HELMET);
        nanoThaumChestplate = make(new ItemNanoThaumChestplate(NANO_THAUM), NANO_THAUM_CHESTPLATE);
        nanoThaumLeggings = make(new ItemNanoThaumArmor(NANO_THAUM,
                EntityEquipmentSlot.LEGS), NANO_THAUM_LEGGINGS);
        nanoThaumBoots = make(new ItemNanoThaumBoots(NANO_THAUM), NANO_THAUM_BOOTS);

        casing = make(new ItemUTResource("unboundtech.tooltip.casing"), CASING);
        cartridgeIncendiary = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_INCENDIARY,
                "unboundtech.tooltip.cartridge_incendiary"), CARTRIDGE_INCENDIARY);
        cartridgeIlluminating = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_ILLUMINATING,
                "unboundtech.tooltip.cartridge_illuminating"), CARTRIDGE_ILLUMINATING);
        cartridgeBall = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_BALL,
                "unboundtech.tooltip.cartridge_ball"), CARTRIDGE_BALL);
        // T4 (`void_iridium.md`, `iridium_wand_components.md`)
        voidIridium = make(new ItemVoidIridium(), VOID_IRIDIUM);
        iridiumWandCap = make(new Item().setMaxStackSize(16), IRIDIUM_WAND_CAP);
        iridiumWandRod = make(new unboundtech.common.items.ItemIridiumWandRod(), IRIDIUM_WAND_ROD);
        disintegrator = make(new unboundtech.common.items.ItemDisintegrator(), DISINTEGRATOR);
        ichorIridiumBlade = make(new unboundtech.common.items.ItemIchorIridiumBlade(), ICHOR_IRIDIUM_BLADE);
        visEdge = make(new unboundtech.common.items.ItemVisEdge(), VIS_EDGE);
        // T4: защитная бижутерия (`protective_baubles.md`)
        resonanceAmulet = make(
                new unboundtech.common.items.baubles.ItemResonanceAmulet(),
                RESONANCE_AMULET);
        teslaGirdle = make(
                new unboundtech.common.items.baubles.ItemTeslaGirdle(),
                TESLA_GIRDLE);
        cartridgeBelt = make(new unboundtech.common.items.ItemCartridgeBelt(),
                CARTRIDGE_BELT);
        fluxRevolver = make(new ItemFluxRevolver(), FLUX_REVOLVER);
        fluxArquebus = make(new ItemFluxArquebus(false), FLUX_ARQUEBUS);
        mechanistArquebus = make(new ItemFluxArquebus(true), "mechanist_arquebus");
        fluxMachinegun = make(new unboundtech.common.items.ItemFluxMachinegun(), FLUX_MACHINEGUN);
        cartridgeVis = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_VIS,
                "unboundtech.tooltip.cartridge_vis"), CARTRIDGE_VIS);
        cartridgeFlux = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_FLUX,
                "unboundtech.tooltip.cartridge_flux"), CARTRIDGE_FLUX);
        cartridgeSpark = make(new ItemCartridge(
                unboundtech.common.entities.EntityFluxBullet.TYPE_SPARK,
                "unboundtech.tooltip.cartridge_spark"), CARTRIDGE_SPARK);
        focusCharge = make(new ItemFocusCharge(), FOCUS_CHARGE);
        chargedSpark = make(new ItemChargedSpark(), CHARGED_SPARK);
        colossusHeart = make(new unboundtech.common.items.ItemColossusHeart(), COLOSSUS_HEART);
        mechanistPda = make(new unboundtech.common.items.ItemMechanistPda(), "mechanist_pda");
        mechanistShunt = make(new ItemUTResource("unboundtech.tooltip.mechanist_shunt")
                .setMaxStackSize(4), MECHANIST_SHUNT);
        mechanistFuse = make(new ItemUTResource("unboundtech.tooltip.mechanist_fuse") {
            /** Без него дальше не пройти, поэтому с пола он не исчезает. */
            @Override
            public int getEntityLifespan(ItemStack stack, net.minecraft.world.World world) {
                return Integer.MAX_VALUE;
            }
        }.setMaxStackSize(4), "mechanist_fuse");
        archiveKey = make(new ItemUTResource("unboundtech.tooltip.archive_key")
                .setMaxStackSize(1), ARCHIVE_KEY);
        glowingFlesh = make(new unboundtech.common.items.ItemGlowingFlesh(), "glowing_flesh");
        sporeSac = make(new unboundtech.common.items.ItemSporeSac(), "spore_sac");
        dirtyAlumentum = make(new unboundtech.common.items.ItemDirtyAlumentum(), "dirty_alumentum");
        focusDecay = make(new unboundtech.common.items.ItemFocusDecay(), "focus_decay");
        ringFrame = make(new ItemSchemaRing(ItemSchemaRing.Variant.FRAME), RING_FRAME);
        ringDrive = make(new ItemSchemaRing(ItemSchemaRing.Variant.DRIVE), RING_DRIVE);
        ringStride = make(new ItemSchemaRing(ItemSchemaRing.Variant.STRIDE), RING_STRIDE);
        ringBrace = make(new ItemSchemaRing(ItemSchemaRing.Variant.BRACE), RING_BRACE);

        event.getRegistry().registerAll(all());
    }

    /**
     * Оредикт и материалы починки. Зовётся из {@code init}: обеим строкам
     * нужен уже созданный предмет, а {@code setRepairItem} принимает
     * готовый {@link ItemStack}.
     */
    public static void init() {
        OreDictionary.registerOre(ORE_INGOT, new ItemStack(temperedIngot));
        SyntheticShards.registerOres();
        // Иридиевый наконечник жезла (`iridium_wand_components.md` §4.1):
        // база 0.75 — лучше пустотного и ихорного (0.8), особая скидка
        // 0.65 на Ordo и Perditio; craftCost 12. WandCap кладёт себя в
        // реестр сам, хук порту не нужен (§2.1 карточки).
        new thaumcraft.api.wands.WandCap("iridium", 0.75f,
                java.util.Arrays.asList(
                        thaumcraft.api.aspects.Aspect.ORDER,
                        thaumcraft.api.aspects.Aspect.ENTROPY),
                0.65f, new ItemStack(iridiumWandCap), 12)
                .setTexture(new net.minecraft.util.ResourceLocation(
                        unboundtech.UnboundTech.MODID,
                        "textures/models/wand_cap_iridium.png"));
        // Стержень (§4.2): 150 виса каждого вида и подзарядка от EU.
        new thaumcraft.api.wands.WandRod("iridium",
                unboundtech.common.items.ItemIridiumWandRod.CAPACITY,
                new ItemStack(iridiumWandRod), 12,
                new unboundtech.common.wands.IridiumRodCharge(),
                new net.minecraft.util.ResourceLocation(
                        unboundtech.UnboundTech.MODID,
                        "textures/models/wand_rod_iridium.png")).setGlowing(true);
        ItemStack ingot = new ItemStack(temperedIngot);
        TOOL_MATERIAL.setRepairItem(ingot);
        ARMOR_MATERIAL.setRepairItem(ingot);
        // Регистр апгрейдов IC2 — только подсказки в GUI машин (§12.1
        // карточки: побочной валидации у него нет, безопасно).
        ic2.api.upgrade.UpgradeRegistry.register(new ItemStack(thaumicOverclocker));
        // Профиль аспектов револьвера — ручной (`flux_revolver.md` §7):
        // Telum движок сам не припишет, наши стволы не наследуют
        // ItemSword/ItemBow, а компоненты рецепта его не содержат.
        // Техно-дух сканируется таумометром (`techno_spirit.md` §7):
        // у сущности нет рецепта, аспекты назначаются вручную.
        // Имя сущности порт сверяет с её ключом в реестре, через двоеточие.
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":techno_spirit",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.BEAST, 5)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 4)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 3)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 2));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":mechanist_servitor",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 5)
                        .add(thaumcraft.api.aspects.Aspect.BEAST, 3)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 3)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 2));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":mechanist_overseer",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 8)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 6)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 5)
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 3));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":thaumonaut",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.ARMOR, 8)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 6)
                        .add(thaumcraft.api.aspects.Aspect.WATER, 5)
                        .add(thaumcraft.api.aspects.Aspect.TAINT, 4));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":mechanist_artisan",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 5)
                        .add(thaumcraft.api.aspects.Aspect.MAN, 3)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 3)
                        .add(thaumcraft.api.aspects.Aspect.TOOL, 3));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":rift_turret",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 5)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 4)
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 3));
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":rad_tentacle",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.PLANT, 8)
                        .add(thaumcraft.api.aspects.Aspect.POISON, 6)
                        .add(thaumcraft.api.aspects.Aspect.FLESH, 5)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 4)
                        .add(thaumcraft.api.aspects.Aspect.ENTROPY, 4));
        // Колосса таумометр читает только мёртвым (`flux_colossus.md` §9).
        thaumcraft.api.ThaumcraftApi.registerEntityTag(
                UnboundTech.MODID + ":flux_colossus",
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 10)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 8)
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 6)
                        .add(thaumcraft.api.aspects.Aspect.DEATH, 5)
                        .add(thaumcraft.api.aspects.Aspect.DARKNESS, 3),
                new thaumcraft.api.ThaumcraftApi.EntityTagsNBT("Corpse", (byte) 1));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(colossusHeart),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.ENERGY, 20)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 16)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 12)
                        .add(thaumcraft.api.aspects.Aspect.TAINT, 8)
                        .add(thaumcraft.api.aspects.Aspect.FLESH, 6));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(UTBlocks.aspectSynthesizer),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 12)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 10)
                        .add(thaumcraft.api.aspects.Aspect.EXCHANGE, 8)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 6)
                        .add(thaumcraft.api.aspects.Aspect.VOID, 4));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(disintegrator),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.ENTROPY, 16)
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 14)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 10)
                        .add(thaumcraft.api.aspects.Aspect.VOID, 8)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 6));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(fluxArquebus),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 12)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 10)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 6)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 5));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(mechanistArquebus),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 16)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 10)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 10)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 6));
        // Пулемёт (`flux_machinegun.md` §7): профиль тоже ручной.
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(fluxMachinegun),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 16)
                        .add(thaumcraft.api.aspects.Aspect.METAL, 12)
                        .add(thaumcraft.api.aspects.Aspect.MECHANISM, 10)
                        .add(thaumcraft.api.aspects.Aspect.MOTION, 6));
        thaumcraft.api.ThaumcraftApi.registerObjectTag(new ItemStack(fluxRevolver),
                new thaumcraft.api.aspects.AspectList()
                        .add(thaumcraft.api.aspects.Aspect.METAL, 8)
                        .add(thaumcraft.api.aspects.Aspect.WEAPON, 6)
                        .add(thaumcraft.api.aspects.Aspect.TOOL, 4)
                        .add(thaumcraft.api.aspects.Aspect.MAGIC, 3));
    }

    /** Предмет-патрон по типу пули — для разрядки стволов. */
    public static Item cartridgeFor(int bulletType) {
        switch (bulletType) {
            case 1: return cartridgeIlluminating;
            case 2: return cartridgeVis;
            case 3: return cartridgeFlux;
            case 4: return cartridgeBall;
            case 5: return cartridgeSpark;
            default: return cartridgeIncendiary;
        }
    }

    private static Item make(Item item, String name) {
        return item
                .setRegistryName(UnboundTech.MODID, name)
                .setTranslationKey(UnboundTech.MODID + "." + name)
                .setCreativeTab(UTBlocks.TAB);
    }

    /** Все предметы мода — для регистрации и для моделей на клиенте. */
    public static Item[] all() {
        Item[] items = {
                temperedIngot, thaumCarbonMesh, visCrystal,
                visCoil, crystalDust, syntheticShard, thaumNanoweave, quantVoidPlate, ichorQuantCloth,
                temperedHelmet, temperedChestplate, temperedLeggings, temperedBoots,
                temperedSword, temperedPickaxe, temperedAxe, temperedShovel, temperedHoe,
                electricScribingTools, fluxCharge, thaumicOverclocker,
                nanoThaumHelmet, nanoThaumChestplate, nanoThaumLeggings, nanoThaumBoots,
                quantVoidHelmet, quantVoidChestplate, quantVoidLeggings, quantVoidBoots,
                quantIchorHelmet, quantIchorChestplate, quantIchorLeggings, quantIchorBoots,
                casing, cartridgeIncendiary, cartridgeIlluminating, fluxRevolver,
                fluxArquebus, mechanistArquebus, fluxMachinegun, cartridgeVis, cartridgeFlux, cartridgeBall, cartridgeSpark,
                voidIridium, iridiumWandCap, iridiumWandRod, visEdge, cartridgeBelt,
                disintegrator, ichorIridiumBlade,
                resonanceAmulet, teslaGirdle,
                focusCharge, chargedSpark, mechanistPda, colossusHeart, mechanistShunt, mechanistFuse, archiveKey, glowingFlesh, sporeSac, dirtyAlumentum, focusDecay, ringFrame, ringDrive, ringStride, ringBrace,
        };
        return transmutationSheet == null ? items
                : org.apache.commons.lang3.ArrayUtils.add(items, transmutationSheet);
    }
}
