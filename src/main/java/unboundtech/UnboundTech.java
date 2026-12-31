package unboundtech;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import unboundtech.config.UTConfig;
import unboundtech.module.ModuleManager;

/**
 * Unbound Technology — мост между TC4 Unbound и IndustrialCraft 2.
 *
 * Жизненный цикл (см. docs/integration/phase1_core_spec.md в репо порта):
 *  - preInit: конфиг, решение о включённых модулях;
 *  - init:    контент, не зависящий от чужого postInit;
 *  - postInit: аспекты, исследования и рецепты — строго ПОСЛЕ Thaumcraft
 *    (after:thaumcraft гарантирует порядок postInit между модами) и IC2.
 */
@Mod(
    modid = UnboundTech.MODID,
    name = UnboundTech.NAME,
    version = UnboundTech.VERSION,
    dependencies = "required-after:forge@[14.23.5.2847,);"
                 + "required-after:thaumcraft;"
                 + "required-after:ic2;"
                 + "after:mets;"
                 + "after:advanced_solar_panels",
    acceptedMinecraftVersions = "[1.12.2]"
)
public class UnboundTech {

    public static final String MODID = "unboundtech";
    public static final String NAME = "Unbound Technology";
    public static final String VERSION = "0.3.2";

    static {
        net.minecraftforge.fluids.FluidRegistry.enableUniversalBucket();   // Forge ждёт этого до preInit
    }

    @Mod.Instance(MODID)
    public static UnboundTech instance;

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        UTLog.info("{} {} pre-init", NAME, VERSION);
        UTConfig.load(event.getSuggestedConfigurationFile());
        ModuleManager.preInit();
        unboundtech.common.UTEntities.register();
        unboundtech.common.entities.SparkArc.register();
        unboundtech.common.entities.DisintegratorBeam.register();
        unboundtech.common.pda.PdaNet.register();
        unboundtech.common.radiation.RadNet.register();
        unboundtech.common.EnergySight.register();
        unboundtech.common.rift.RiftSeal.register();
        MinecraftForge.EVENT_BUS.register(new unboundtech.common.rift.RiftSeal());
        unboundtech.common.entities.UTVillagers.register();
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(
                new unboundtech.common.world.WorldGenExileHut(), 100);
        unboundtech.common.world.WorldGenRift rifts = new unboundtech.common.world.WorldGenRift();
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(rifts, 200);
        MinecraftForge.TERRAIN_GEN_BUS.register(rifts);
        MinecraftForge.TERRAIN_GEN_BUS.register(new unboundtech.common.world.WastesLayer.Hook());
        net.minecraftforge.fml.common.registry.GameRegistry.registerWorldGenerator(
                new unboundtech.common.world.WorldGenRottingCrater(), 210);
        MinecraftForge.EVENT_BUS.register(rifts);   // осмотр для КПК идёт по тикам мира
        MinecraftForge.EVENT_BUS.register(new unboundtech.common.entities.ArtisanAlarm());
        unboundtech.common.rift.RiftLoot.register();
        unboundtech.common.UTMigrations.register();
        MinecraftForge.EVENT_BUS.register(new unboundtech.common.mech.MechDrops());
        MinecraftForge.EVENT_BUS.register(this);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        net.minecraftforge.fml.common.network.NetworkRegistry.INSTANCE
                .registerGuiHandler(this, new unboundtech.common.gui.UTGuiHandler());
        ModuleManager.init();
    }

    @Mod.EventHandler
    public void serverStarting(net.minecraftforge.fml.common.event.FMLServerStartingEvent event) {
        event.registerServerCommand(new unboundtech.common.rift.CommandRift());
        event.registerServerCommand(new unboundtech.common.radiation.CommandRadStorm());
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        ModuleManager.postInit();
        UTLog.info("{} loaded. Modules: {}", NAME, ModuleManager.enabledSummary());
    }
}
