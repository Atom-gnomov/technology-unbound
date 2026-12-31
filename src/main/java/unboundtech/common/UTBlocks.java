package unboundtech.common;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import net.minecraft.block.material.Material;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.event.RegistryEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.registry.GameRegistry;
import unboundtech.UnboundTech;
import unboundtech.common.blocks.BlockAethericEngine;
import unboundtech.common.blocks.BlockAwakeningPedestal;
import unboundtech.common.blocks.BlockFluxCondenser;
import unboundtech.common.blocks.BlockBusNode;
import unboundtech.common.blocks.BlockSingulator;
import unboundtech.common.blocks.BlockCartridgeLine;
import unboundtech.common.blocks.BlockEssentiaConduit;
import unboundtech.common.blocks.BlockInductionCrucible;
import unboundtech.common.blocks.BlockMechanistMortar;
import unboundtech.common.blocks.BlockOldGenerator;
import unboundtech.common.blocks.BlockPhotonLight;
import unboundtech.common.blocks.BlockVaultCasing;
import unboundtech.common.blocks.BlockVaultController;
import unboundtech.common.blocks.BlockVaultGolemPort;
import unboundtech.common.blocks.BlockResonantSplitter;
import unboundtech.common.blocks.BlockRift;
import unboundtech.common.blocks.BlockRiftBelt;
import unboundtech.common.blocks.BlockRiftBreaker;
import unboundtech.common.blocks.BlockRiftDevice;
import unboundtech.common.blocks.BlockRiftFacing;
import unboundtech.common.blocks.BlockRiftLock;
import unboundtech.common.blocks.BlockRiftScheme;
import unboundtech.common.blocks.BlockRiftShutter;
import unboundtech.common.blocks.BlockRiftTrap;
import unboundtech.common.tiles.TileAethericEngine;
import unboundtech.common.tiles.TileAwakeningPedestal;
import unboundtech.common.tiles.TileFluxCondenser;
import unboundtech.common.tiles.TileBusNode;
import unboundtech.common.tiles.TileEssentiaVaultController;
import unboundtech.common.tiles.TileInductionCrucible;
import unboundtech.common.tiles.TileMechanistMortar;
import unboundtech.common.tiles.TileRiftPress;
import unboundtech.common.tiles.TileRiftVent;
import unboundtech.common.tiles.TileVaultGolemPort;
import unboundtech.common.tiles.TileResonantSplitter;

/**
 * Реестр блоков мода и их ItemBlock-ов.
 *
 * Блоки регистрируются всегда (иначе мир с сохранёнными блоками ломается
 * при выключенном модуле); гейт модуля решает только судьбу рецептов и
 * исследований — выключенный CORE делает машины недоступными в игре,
 * но уже поставленные блоки не превращаются в дыры.
 */
@Mod.EventBusSubscriber(modid = UnboundTech.MODID)
public final class UTBlocks {

    public static final String AETHERIC_ENGINE = "aetheric_engine";
    public static final String FLUX_CONDENSER = "flux_condenser";
    public static final String RESONANT_SPLITTER = "resonant_splitter";
    public static final String INDUCTION_CRUCIBLE = "induction_crucible";
    public static final String BUS_NODE = "bus_node";
    public static final String CONDUIT_I = "essentia_conduit_i";
    public static final String CONDUIT_II = "essentia_conduit_ii";
    public static final String CONDUIT_III = "essentia_conduit_iii";
    public static final String VAULT_CASING = "essentia_vault_casing";
    public static final String VAULT_CONTROLLER = "essentia_vault_controller";
    public static final String VAULT_GOLEM_PORT = "essentia_vault_golem_port";
    public static final String MECHANIST_MORTAR = "mechanist_mortar";
    public static final String SINGULATOR = "singulator";
    public static final String CARTRIDGE_LINE = "cartridge_line";
    public static final String AWAKENING_PEDESTAL = "awakening_pedestal";

    /**
     * Пополняет сам {@link #make}: в отдельный список Сингулятор и Патронную
     * Линию вписать забыли, и в игре их не было вовсе.
     */
    private static final List<Block> ALL = new ArrayList<>();

    /** Гниющие Пустоши. */
    public static Block ashenDirt;
    public static Block scorchedStone;
    public static Block ashLayer;
    public static Block slagBlock;
    public static Block ashBrick;
    public static Block radCrust;
    public static Block contaminatedWater;
    public static Block deadGrass;
    public static Block radBloom;
    public static Block tendrilVine;
    public static Block bloatcap;
    public static Block deadTrunk;
    public static Block scorchedStairs;
    public static Block scorchedSlab;
    public static Block scorchedSlabDouble;

    public static Block aethericEngine;
    public static Block fluxCondenser;
    public static Block resonantSplitter;
    public static Block phialStation;
    public static Block essentiaBurner;
    /** Только с ASP; иначе null. */
    public static Block templateBench;
    public static Block inductionCrucible;
    public static Block busNode;
    public static Block singulator;
    public static Block cartridgeLine;
    public static Block conduitI;
    public static Block conduitII;
    public static Block conduitIII;
    public static Block vaultCasing;
    public static Block vaultController;
    public static Block vaultGolemPort;
    public static Block mechanistMortar;
    /** Кладка и механизмы Разлома Механистов. */
    public static Block riftBrick;
    public static Block riftTile;
    public static Block riftStep;
    public static Block riftPillar;
    public static Block riftLamp;
    public static Block riftVein;
    public static Block riftScrap;
    public static Block riftEmblem;
    public static Block riftGate;
    public static Block riftArchive;
    public static Block riftPylonBase;
    public static Block riftPylonCap;
    /** Залы и цеха (`docs/design/rift_halls.md`). */
    public static Block riftRack;
    public static Block riftTable;
    public static Block riftDuct;
    public static Block riftStripes;
    public static Block riftBelt;
    public static Block riftVent;
    public static Block riftPress;
    public static Block riftLeak;
    public static Block riftLitter;
    public static Block riftHanging;
    public static Block riftScheme;
    public static Block riftBreaker;
    public static Block riftGenerator;
    public static Block riftShutter;
    public static Block riftLocker;
    public static Block awakeningPedestal;
    public static Block mechanistCore;
    /** Таум-Генератор старых миров, превращается в Эфирный Двигатель. */
    public static Block oldGenerator;
    public static final String ASPECT_SYNTHESIZER = "aspect_synthesizer";
    public static Block aspectSynthesizer;

    /** Свет осветительного патрона: без предмета, ставится только снарядом. */
    public static Block photonLight;

    /** Вкладка креатива мода; иконка — Эфирный Двигатель. */
    public static Block mechReinforcedStone;
    public static Block mechReinforcedGlass;
    public static Block mechMachineCasing;
    public static Block mechAdvancedCasing;

    public static final CreativeTabs TAB = new CreativeTabs(UnboundTech.MODID) {
        @Override
        public ItemStack createIcon() {
            return aethericEngine == null
                    ? new ItemStack(net.minecraft.init.Items.REDSTONE)
                    : new ItemStack(aethericEngine);
        }

        @Override
        @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
        public void displayAllRelevantItems(net.minecraft.util.NonNullList<ItemStack> list) {
            super.displayAllRelevantItems(list);
            unboundtech.common.mech.MechKit.addAll(list);
        }
    };

    private UTBlocks() {
    }

    @SubscribeEvent
    public static void registerBlocks(RegistryEvent.Register<Block> event) {
        aethericEngine = make(new BlockAethericEngine(), AETHERIC_ENGINE);
        fluxCondenser = make(new BlockFluxCondenser(), FLUX_CONDENSER);
        phialStation = make(new unboundtech.common.blocks.BlockPhialStation(), "phial_station");
        essentiaBurner = make(new unboundtech.common.blocks.BlockEssentiaBurner(), "essentia_burner");
        if (unboundtech.module.UTModule.ASP.isEnabled()) {   // без преобразователя стол бессмыслен
            templateBench = make(new unboundtech.common.blocks.BlockTemplateBench(), "template_bench");
            GameRegistry.registerTileEntity(unboundtech.common.tiles.TileTemplateBench.class,
                    new ResourceLocation(UnboundTech.MODID, "template_bench"));
        }
        resonantSplitter = make(new BlockResonantSplitter(), RESONANT_SPLITTER);
        inductionCrucible = make(new BlockInductionCrucible(), INDUCTION_CRUCIBLE);
        busNode = make(new BlockBusNode(), BUS_NODE);
        singulator = make(new BlockSingulator(), SINGULATOR);
        cartridgeLine = make(new BlockCartridgeLine(), CARTRIDGE_LINE);
        conduitI = make(new BlockEssentiaConduit(2), CONDUIT_I);
        conduitII = make(new BlockEssentiaConduit(4), CONDUIT_II);
        conduitIII = make(new BlockEssentiaConduit(8), CONDUIT_III);
        vaultCasing = make(new BlockVaultCasing(), VAULT_CASING);
        vaultController = make(new BlockVaultController(), VAULT_CONTROLLER);
        vaultGolemPort = make(new BlockVaultGolemPort(), VAULT_GOLEM_PORT);
        mechanistMortar = make(new BlockMechanistMortar(), MECHANIST_MORTAR);
        aspectSynthesizer = make(new unboundtech.common.blocks.BlockAspectSynthesizer(), ASPECT_SYNTHESIZER);
        riftBrick = make(new unboundtech.common.blocks.BlockRiftBrick(), "rift_brick");
        riftTile = make(new unboundtech.common.blocks.BlockRiftStyled(SoundType.STONE), "rift_tile");
        riftStep = make(new unboundtech.common.blocks.BlockRiftStyled(SoundType.STONE).shaped(0, 8), "rift_step");
        riftPillar = make(new unboundtech.common.blocks.BlockRiftStyled(SoundType.STONE), "rift_pillar");
        riftLamp = make(new unboundtech.common.blocks.BlockRiftLamp(), "rift_lamp");
        riftVein = make(new BlockRift(SoundType.METAL).glowing(0.5F), "rift_vein");
        riftScrap = make(new BlockRift(SoundType.METAL), "rift_scrap");
        riftEmblem = make(new unboundtech.common.blocks.BlockRiftEmblem(), "rift_emblem");
        riftGate = make(new BlockRiftLock(false), "rift_gate");
        riftArchive = make(new BlockRiftLock(true), "rift_archive");
        riftPylonBase = make(new BlockRift(SoundType.METAL).fixed(), "rift_pylon_base");
        riftPylonCap = make(new BlockRift(SoundType.METAL).fixed(), "rift_pylon_cap");
        riftRack = make(new BlockRift(SoundType.METAL).hollow(), "rift_rack");
        riftTable = make(new BlockRiftFacing(SoundType.METAL).hollow(), "rift_table");
        riftDuct = make(new BlockRift(SoundType.METAL).shaped(3, 16), "rift_duct");
        riftStripes = make(new BlockRift(SoundType.STONE), "rift_stripes");
        riftBelt = make(new BlockRiftBelt(), "rift_belt");
        riftVent = make(new BlockRiftTrap(TileRiftVent::new), "rift_vent");
        riftPress = make(new BlockRiftTrap(TileRiftPress::new), "rift_press");
        ashenDirt = make(new unboundtech.common.blocks.wasteland.BlockAshenDirt(), "ashen_dirt");
        scorchedStone = make(waste(Material.ROCK, SoundType.STONE, 1.5F, 10.0F), "scorched_stone");
        ashLayer = make(new unboundtech.common.blocks.wasteland.BlockAshLayer(), "ash_layer");
        slagBlock = make(waste(Material.ROCK, SoundType.METAL, 2.5F, 10.0F), "slag_block");
        ashBrick = make(waste(Material.ROCK, SoundType.STONE, 2.0F, 10.0F), "ash_brick");
        radCrust = make(new unboundtech.common.blocks.wasteland.BlockRadCrust(), "rad_crust");
        contaminatedWater = make(new unboundtech.common.blocks.wasteland.BlockContaminatedWater(), "contaminated_water");
        deadGrass = make(new unboundtech.common.blocks.wasteland.BlockWastePlant(true), "dead_grass");
        radBloom = make(new unboundtech.common.blocks.wasteland.BlockWastePlant(false).setLightLevel(7.0F / 15.0F), "rad_bloom");
        tendrilVine = make(new unboundtech.common.blocks.wasteland.BlockTendrilVine(), "tendril_vine");
        bloatcap = make(new unboundtech.common.blocks.wasteland.BlockBloatcap(), "bloatcap");
        deadTrunk = make(new unboundtech.common.blocks.wasteland.BlockDeadTrunk(), "dead_trunk");
        scorchedStairs = make(new unboundtech.common.blocks.wasteland.BlockWasteStairs(scorchedStone.getDefaultState()), "scorched_stairs");
        scorchedSlab = make(new unboundtech.common.blocks.wasteland.BlockScorchedSlab(), "scorched_slab");
        scorchedSlabDouble = make(new unboundtech.common.blocks.wasteland.BlockScorchedSlab.Pair(), "scorched_slab_double");
        riftLeak = make(new BlockRiftTrap(unboundtech.common.tiles.TileRiftLeak::new), "rift_leak");
        riftLitter = make(new unboundtech.common.blocks.BlockRiftDebris(false), "rift_litter");
        riftHanging = make(new unboundtech.common.blocks.BlockRiftDebris(true), "rift_hanging");
        riftScheme = make(new BlockRiftScheme(), "rift_scheme");
        riftBreaker = make(new BlockRiftBreaker(), "rift_breaker");
        riftGenerator = make(new BlockRiftDevice(true).hollow(), "rift_generator");
        riftShutter = make(new BlockRiftShutter(), "rift_shutter");
        riftLocker = make(new BlockRiftDevice(false), "rift_locker");
        awakeningPedestal = make(new BlockAwakeningPedestal(), AWAKENING_PEDESTAL);
        mechanistCore = make(new BlockRift(SoundType.METAL).shaped(3, 13).glowing(0.8F),
                "mechanist_core");
        // Без своей арены эти части ничего не делают, а убрать их нечем.
        for (Block part : new Block[]{riftGate, riftArchive, riftPylonBase, riftPylonCap,
                awakeningPedestal, riftLitter, riftHanging}) {
            part.setCreativeTab(null);
        }
        photonLight = new BlockPhotonLight()
                .setRegistryName(UnboundTech.MODID, "photon_light")
                .setTranslationKey(UnboundTech.MODID + ".photon_light");
        event.getRegistry().register(photonLight);
        oldGenerator = new BlockOldGenerator()
                .setRegistryName(UnboundTech.MODID, "thaum_generator")
                .setTranslationKey(UnboundTech.MODID + "." + AETHERIC_ENGINE);
        event.getRegistry().register(oldGenerator);
        mechReinforcedStone = make(new unboundtech.common.blocks.BlockMech(Material.ROCK,
                SoundType.STONE, 80.0F, 180.0F, false), "mech_reinforced_stone");
        mechReinforcedGlass = make(new unboundtech.common.blocks.BlockMech(Material.GLASS,
                SoundType.GLASS, 5.0F, 108.0F, true), "mech_reinforced_glass");
        mechMachineCasing = make(new unboundtech.common.blocks.BlockMech(Material.ROCK,
                SoundType.METAL, 5.0F, 10.0F, false), "mech_machine_casing");
        mechAdvancedCasing = make(new unboundtech.common.blocks.BlockMech(Material.ROCK,
                SoundType.METAL, 8.0F, 10.0F, false), "mech_advanced_casing");
        mechReinforcedStone.setHarvestLevel("pickaxe", 2);
        event.getRegistry().registerAll(all());

        GameRegistry.registerTileEntity(TileAethericEngine.class,
                new ResourceLocation(UnboundTech.MODID, AETHERIC_ENGINE));
        GameRegistry.registerTileEntity(TileFluxCondenser.class,
                new ResourceLocation(UnboundTech.MODID, FLUX_CONDENSER));
        GameRegistry.registerTileEntity(
                unboundtech.common.tiles.TileSingulator.class,
                new ResourceLocation(UnboundTech.MODID, SINGULATOR));
        GameRegistry.registerTileEntity(
                unboundtech.common.tiles.TileCartridgeLine.class,
                new ResourceLocation(UnboundTech.MODID, CARTRIDGE_LINE));
        GameRegistry.registerTileEntity(unboundtech.common.tiles.TilePhialStation.class,
                new ResourceLocation(UnboundTech.MODID, "phial_station"));
        GameRegistry.registerTileEntity(unboundtech.common.tiles.TileEssentiaBurner.class,
                new ResourceLocation(UnboundTech.MODID, "essentia_burner"));
        GameRegistry.registerTileEntity(TileResonantSplitter.class,
                new ResourceLocation(UnboundTech.MODID, RESONANT_SPLITTER));
        GameRegistry.registerTileEntity(TileInductionCrucible.class,
                new ResourceLocation(UnboundTech.MODID, INDUCTION_CRUCIBLE));
        GameRegistry.registerTileEntity(TileBusNode.class,
                new ResourceLocation(UnboundTech.MODID, BUS_NODE));
        GameRegistry.registerTileEntity(TileEssentiaVaultController.class,
                new ResourceLocation(UnboundTech.MODID, VAULT_CONTROLLER));
        GameRegistry.registerTileEntity(TileVaultGolemPort.class,
                new ResourceLocation(UnboundTech.MODID, VAULT_GOLEM_PORT));
        GameRegistry.registerTileEntity(TileAwakeningPedestal.class,
                new ResourceLocation(UnboundTech.MODID, AWAKENING_PEDESTAL));
        GameRegistry.registerTileEntity(TileRiftVent.class,
                new ResourceLocation(UnboundTech.MODID, "rift_vent"));
        GameRegistry.registerTileEntity(unboundtech.common.tiles.TileRiftLeak.class,
                new ResourceLocation(UnboundTech.MODID, "rift_leak"));
        GameRegistry.registerTileEntity(TileRiftPress.class,
                new ResourceLocation(UnboundTech.MODID, "rift_press"));
        GameRegistry.registerTileEntity(unboundtech.common.tiles.TileAspectSynthesizer.class,
                new ResourceLocation(UnboundTech.MODID, ASPECT_SYNTHESIZER));
        GameRegistry.registerTileEntity(TileMechanistMortar.class,
                new ResourceLocation(UnboundTech.MODID, MECHANIST_MORTAR));
    }

    @SubscribeEvent
    public static void registerItems(RegistryEvent.Register<Item> event) {
        for (Block block : all()) {
            if (!itemless(block)) {
                event.getRegistry().register(itemBlock(block));
            }
        }
        net.minecraftforge.oredict.OreDictionary.registerOre("logWood", deadTrunk);
    }

    private static Block waste(Material material, SoundType sound, float hard, float tough) {
        return new unboundtech.common.blocks.wasteland.BlockWaste(material, net.minecraft.block.material.MapColor.GRAY, sound, "pickaxe", hard, tough);
    }

    /** Жидкость носят в ведре, а двойная плита рассыпается на одинарные: своих предметов у них нет. */
    public static boolean itemless(Block block) {
        return block == contaminatedWater || block == scorchedSlabDouble;
    }

    private static Block make(Block block, String name) {
        ALL.add(block);
        return block
                .setRegistryName(UnboundTech.MODID, name)
                .setTranslationKey(UnboundTech.MODID + "." + name)
                .setCreativeTab(TAB);
    }

    private static ItemBlock itemBlock(Block block) {
        ItemBlock item = block == riftEmblem ? new net.minecraft.item.ItemMultiTexture(block, block,
                stack -> unboundtech.common.rift.RiftKind.byIndex(stack.getMetadata()).key)
                : block instanceof unboundtech.common.blocks.BlockRiftStyled ? new ItemRiftStone(block)
                // §4.1: батарея мортир превращает автонаводку в мясорубку
                : block == mechanistMortar ? new unboundtech.common.blocks.ItemBlockOnePerChunk(block,
                        unboundtech.common.tiles.TileMechanistMortar.class, "unboundtech.mortar.one_per_chunk")
                : block == aspectSynthesizer ? new unboundtech.common.blocks.ItemBlockOnePerChunk(block,
                        unboundtech.common.tiles.TileAspectSynthesizer.class,
                        "unboundtech.synthesizer.one_per_chunk")
                : block == ashLayer ? new net.minecraft.item.ItemSnow(block)
                : block == scorchedSlab ? new net.minecraft.item.ItemSlab(block,
                        (net.minecraft.block.BlockSlab) scorchedSlab, (net.minecraft.block.BlockSlab) scorchedSlabDouble)
                : new ItemBlock(block);
        item.setRegistryName(block.getRegistryName());
        return item;
    }

    /** Кладка цехов: видов много, название одно. */
    private static final class ItemRiftStone extends ItemBlock {

        private ItemRiftStone(Block block) {
            super(block);
            this.setHasSubtypes(true);
            this.setMaxDamage(0);
        }

        @Override
        public int getMetadata(int damage) {
            return damage;
        }
    }

    /** Все блоки мода с предметом — для регистрации и для моделей на клиенте. */
    public static Block[] all() {
        return ALL.toArray(new Block[0]);
    }
}
