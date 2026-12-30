package unboundtech.config;

import java.io.File;
import java.util.EnumMap;
import java.util.Map;
import net.minecraftforge.common.config.Configuration;
import net.minecraftforge.common.config.Property;
import unboundtech.UTLog;
import unboundtech.aspects.AspectFormula;
import unboundtech.energy.EnergyCanon;
import unboundtech.energy.OverclockRules;
import unboundtech.module.UTModule;

/**
 * Конфиг мода: config/unboundtech.cfg.
 * Категории: [modules] — выключатели модулей, [energy] — курсы EnergyCanon.
 */
public final class UTConfig {

    /** 2 — удешевлён Расщепитель. */
    private static final String VERSION = "2";

    private static final String CAT_MODULES = "modules";
    private static final String CAT_ENERGY = "energy";
    private static final String CAT_OVERCLOCK = "overclock";
    private static final String CAT_ASPECTS = "aspects";
    private static final String CAT_RIFT = "rift";
    private static final String CAT_RADIATION = "radiation";

    /** Сторона квадрата, в котором не больше одного пятна Гниющих Пустошей; 0 выключает биом. */
    public static int wastesSpacing;

    /** Разлом Механистов: появляется ли, сторона участка в чанках, высота ворот, отдых пьедестала. */
    public static boolean riftEnabled;
    public static int riftSection;
    public static boolean riftHills;
    public static boolean riftSmall;
    public static int riftSmallSection;
    public static int riftEntrance;
    public static int riftCooldownDays;
    /** Блоки Разлома не ломаются, пока не побеждён хозяин. */
    public static boolean riftSealed;

    /** Рад-гроза: доля дождей на тир игрока, доля гроз с очагом, отдых между грозами в днях. */
    public static float stormChance;
    public static float stormFocusChance;
    public static int stormRestDays;

    private static Configuration config;
    private static final Map<UTModule, Boolean> MODULE_FLAGS = new EnumMap<>(UTModule.class);

    private UTConfig() {
    }

    public static void load(File file) {
        config = new Configuration(file, VERSION);
        config.load();
        boolean outdated = file.exists() && !VERSION.equals(config.getLoadedConfigVersion());

        config.setCategoryComment(CAT_MODULES,
                "Content modules. A module also requires its companion mod to be present "
                + "(mets/asp); setting false here force-disables it regardless.");
        for (UTModule module : UTModule.values()) {
            boolean value = config.get(CAT_MODULES, module.configKey(), true).getBoolean(true);
            MODULE_FLAGS.put(module, value);
        }

        config.setCategoryComment(CAT_ENERGY,
                "Energy exchange rates (v5 canon). Round-trip Vis->EU->Vis must stay <= 25% "
                + "('second law of thaumodynamics'); a WARN is logged if this config breaks it.");
        EnergyCanon.EU_PER_NODE_ASPECT_SELL = config.get(CAT_ENERGY,
                "eu_per_node_aspect_generated", 2000,
                "EU produced by the Aetheric Engine per 1 unit drawn of node vis (Ignis/Potentia).")
                .getInt(2000);
        EnergyCanon.EU_PER_NODE_ASPECT_BUY = config.get(CAT_ENERGY,
                "eu_per_node_aspect_restored", 8000,
                "EU consumed by the Aetheric Engine to restore 1 unit of node vis.")
                .getInt(8000);
        EnergyCanon.EU_PER_VIS = config.get(CAT_ENERGY, "eu_per_wand_vis", 10000,
                "EU consumed to charge 1 vis directly into a wand (Singulator, iridium rod).")
                .getInt(10000);
        EnergyCanon.EU_PER_WAND_VIS_BACK = config.get(CAT_ENERGY, "eu_per_wand_vis_back", 1000,
                "EU produced by the Focus of Charge per 1 vis drawn from the wand.")
                .getInt(1000);
        EnergyCanon.EU_PER_FLUX_ESSENTIA = config.get(CAT_ENERGY, "eu_per_flux_essentia", 2000,
                "Flux Condenser: EU per 1 Praecantatio essentia from the TC flux scrubber.")
                .getInt(2000);
        Property split = config.get(CAT_ENERGY, "eu_per_split", 1200,
                "Resonant Splitter: EU per operation (1 compound -> both components).");
        if (outdated && split.getInt() == 6000) {   // прежнее значение по умолчанию
            split.set(1200);
        }
        EnergyCanon.EU_PER_SPLIT = split.getInt(1200);

        EnergyCanon.EU_PER_ESSENTIA_PRIMAL = Math.max(1, config.get(CAT_ENERGY,
                "eu_per_essentia_primal", 20000,
                "Aspect Synthesizer: EU per primal in the full breakdown of the aspect.").getInt(20000));
        EnergyCanon.SYNTHESIS_PRIMAL_LIMIT = Math.max(1, config.get(CAT_ENERGY,
                "synthesis_primal_limit", 16,
                "Aspect Synthesizer: aspects with more primals than this are refused.").getInt(16));

        config.setCategoryComment(CAT_ASPECTS,
                "Aspect economy. Item aspects are derived from recipe components at runtime "
                + "(canon: docs/design/04_systems/aspect_economy.md), not hand-assigned.");
        AspectFormula.TRANSFER = config.get(CAT_ASPECTS, "transfer_coefficient", 0.6D,
                "Share of component aspects inherited by the result. Canon range 0.5..0.75: "
                + "below 0.5 items feel empty, above 0.75 crafting an item and melting it "
                + "down yields more essentia than it cost. Values outside the range are clamped.")
                .getDouble(0.6D);

        config.setCategoryComment(CAT_OVERCLOCK,
                "Thaumic Overclocker (upgrade item, used from phase 3; read now so packs can "
                + "pre-configure). The number of upgrades per machine is NOT configurable: it is "
                + "IC2's own upgrade slot count (4 on standard machines).");
        OverclockRules.PROCESS_TIME_MULTIPLIER = config.get(CAT_OVERCLOCK,
                "process_time_multiplier", 0.6D,
                "Processing time multiplier per upgrade (vanilla IC2 overclocker: 0.7).")
                .getDouble(0.6D);
        OverclockRules.ENERGY_DEMAND_MULTIPLIER = config.get(CAT_OVERCLOCK,
                "energy_demand_multiplier", 1.2D,
                "Energy demand multiplier per upgrade (vanilla IC2 overclocker: 1.6).")
                .getDouble(1.2D);
        OverclockRules.CHARGE_CAPACITY = config.get(CAT_OVERCLOCK, "charge_capacity", 32,
                "Capacity of each essentia pool (Machina and Motus) inside the upgrade.")
                .getInt(32);
        OverclockRules.TICKS_PER_ESSENTIA_UNIT = config.get(CAT_OVERCLOCK,
                "ticks_per_essentia_unit", 600,
                "Ticks of active machine work per 1 unit of each aspect.").getInt(600);
        OverclockRules.HEAT_PER_ACTIVE_TICK = config.get(CAT_OVERCLOCK, "heat_per_active_tick", 1,
                "Heat gained per tick while the machine is processing.").getInt(1);
        OverclockRules.COOLING_PER_IDLE_TICK = config.get(CAT_OVERCLOCK, "cooling_per_idle_tick", 2,
                "Heat lost per tick while the machine is idle.").getInt(2);
        OverclockRules.HEAT_THRESHOLD = config.get(CAT_OVERCLOCK, "heat_threshold", 6000,
                "Heat at which the upgrade goes inert and vents flux.").getInt(6000);
        OverclockRules.INERT_TICKS = config.get(CAT_OVERCLOCK, "inert_ticks", 600,
                "How long the upgrade stays inert after overheating.").getInt(600);
        OverclockRules.FLUX_PER_OVERHEAT = config.get(CAT_OVERCLOCK, "flux_per_overheat", 1,
                "Flux gas blocks released above the machine per overheat event.").getInt(1);

        config.setCategoryComment(CAT_RIFT, "Mechanist Rift: the dungeon with the Flux Colossus. "
                + "It appears only in newly generated terrain; '/rift build' places one by hand.");
        riftEnabled = config.get(CAT_RIFT, "generate", true,
                "Generate Rifts in the overworld.").getBoolean(true);
        riftSection = Math.max(640, config.get(CAT_RIFT, "section_blocks", 2500,
                "The world is cut into squares of this size; each holds at most one Rift.",
                640, 100000).getInt(2500)) / 16;
        riftHills = config.get(CAT_RIFT, "build_hills", true,
                "Where a section has no mountain, raise a hill for its Rift. "
                        + "Needed for superflat worlds.").getBoolean(true);
        riftSmall = config.get(CAT_RIFT, "small_rifts", true,
                "Generate small Rifts: one hall with an Overseer or a crew of Artisans that never return.").getBoolean(true);
        riftSmallSection = Math.max(320, config.get(CAT_RIFT, "small_section_blocks", 800,
                "Same as section_blocks, for small Rifts.", 320, 100000).getInt(800)) / 16;
        riftEntrance = Math.max(70, Math.min(140, config.get(CAT_RIFT, "min_entrance_height", 90,
                "A gate cut into a mountainside is never lower than this. "
                        + "Rifts under a raised hill ignore it.", 70, 140).getInt(90)));
        riftSealed = config.get(CAT_RIFT, "sealed_until_cleared", true,
                "Rift blocks cannot be broken until its boss is defeated.").getBoolean();
        riftCooldownDays = Math.max(0, config.get(CAT_RIFT, "cooldown_days", 7,
                "Game days before the pedestal accepts Sparks again after the Colossus is killed.",
                0, 1000).getInt(7));

        config.setCategoryComment(CAT_RADIATION, "Radiation storms. They kill crops, livestock and "
                + "unprotected players under open sky within 48 blocks of a player. Buildings are never harmed.");
        stormChance = (float) config.get(CAT_RADIATION, "storm_chance_per_tier", 0.05D,
                "Chance that a rain turns out to be a radiation storm, multiplied by the research tier "
                        + "(1..5) of the most advanced player. 0 disables natural storms.",
                0.0D, 1.0D).getDouble();
        stormFocusChance = (float) config.get(CAT_RADIATION, "focus_chance", 0.75D,
                "Share of storms with a focus: a pack of mutated mobs to clear.", 0.0D, 1.0D).getDouble();
        stormRestDays = Math.max(0, config.get(CAT_RADIATION, "rest_days", 1,
                "Game days of rest after a storm.", 0, 1000).getInt(1));

        int spacing = config.get(CAT_RADIATION, "wastes_spacing", 2400,
                "Rotting Wastes: at most one patch per square of this many blocks, never close to the world "
                        + "origin or in the sea. Only new terrain is affected. 0 disables the biome.",
                0, 20000).getInt(2400);
        wastesSpacing = spacing <= 0 ? 0 : Math.max(1024, spacing);

        if (outdated || config.hasChanged()) {
            config.save();
        }

        EnergyCanon.validateSecondLaw();
    }

    public static boolean moduleEnabled(UTModule module) {
        Boolean flag = MODULE_FLAGS.get(module);
        if (flag == null) {
            UTLog.warn("Module {} queried before config load; treating as disabled", module);
            return false;
        }
        return flag;
    }
}
