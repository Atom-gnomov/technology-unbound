package unboundtech.common.world;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.gen.layer.GenLayer;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.event.terraingen.WorldTypeEvent;
import net.minecraftforge.fml.common.eventhandler.EventPriority;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import unboundtech.config.UTConfig;
import unboundtech.module.UTModule;

/**
 * Кладёт пятна Пустошей поверх готовой карты биомов. Через общий список с весами было бы проще,
 * но новый вес перетасовал бы все биомы существующего мира, и по краю разведанного легли бы швы.
 */
public final class WastesLayer extends GenLayer {

    private static final int[][] PROBES = {{0, 0}, {80, 0}, {-80, 0}, {0, 80}, {0, -80}};

    private final GenLayer below;
    /** Карта, по которой решается, суша ли здесь; у обоих масштабов она одна. */
    private final GenLayer coarse;
    private final int scale;
    private final long seed;
    private final int spacing;
    private final Map<Long, Boolean> dry;

    private WastesLayer(GenLayer below, GenLayer coarse, int scale, long seed, Map<Long, Boolean> dry) {
        super(1L);
        this.below = below;
        this.coarse = coarse;
        this.scale = scale;
        this.seed = seed;
        this.spacing = UTConfig.wastesSpacing;
        this.dry = dry;
    }

    /** Подписан на шину генерации рельефа. */
    public static final class Hook {
        @SubscribeEvent(priority = EventPriority.LOWEST)
        public void onLayers(WorldTypeEvent.InitBiomeGens event) {
            GenLayer[] made = event.getNewBiomeGens();
            if (!UTModule.RADIATION.isEnabled() || UTConfig.wastesSpacing <= 0 || made == null || made.length < 2) {
                return;
            }
            Map<Long, Boolean> dry = new ConcurrentHashMap<>();
            GenLayer[] laid = made.clone();
            GenLayer coarse = made[0];
            laid[0] = new WastesLayer(coarse, coarse, 4, event.getSeed(), dry);
            laid[1] = new WastesLayer(made[1], coarse, 1, event.getSeed(), dry);
            for (int i = 2; i < laid.length; i++) {
                laid[i] = made[i] == coarse ? laid[0] : made[i];
            }
            event.setNewBiomeGens(laid);
        }
    }

    @Override
    public int[] getInts(int areaX, int areaZ, int width, int depth) {
        int[] biomes = this.below.getInts(areaX, areaZ, width, depth);
        int fromX = areaX * this.scale;
        int fromZ = areaZ * this.scale;
        int toX = (areaX + width) * this.scale;
        int toZ = (areaZ + depth) * this.scale;
        for (int sx = Math.floorDiv(fromX, this.spacing); sx <= Math.floorDiv(toX, this.spacing); sx++) {
            for (int sz = Math.floorDiv(fromZ, this.spacing); sz <= Math.floorDiv(toZ, this.spacing); sz++) {
                WastesMap.Spot spot = WastesMap.spot(this.seed, this.spacing, sx, sz);
                if (spot != null && spot.near(fromX, fromZ, toX, toZ) && this.land(spot)) {
                    this.lay(biomes, spot, areaX, areaZ, width, depth);
                }
            }
        }
        return biomes;
    }

    private void lay(int[] biomes, WastesMap.Spot spot, int areaX, int areaZ, int width, int depth) {
        int wastes = Biome.getIdForBiome(BiomeRottingWastes.ONE);
        for (int z = 0; z < depth; z++) {
            for (int x = 0; x < width; x++) {
                int at = x + z * width;
                if (spot.holds((areaX + x) * this.scale, (areaZ + z) * this.scale) && !sea(biomes[at])) {
                    biomes[at] = wastes;
                }
            }
        }
    }

    private boolean land(WastesMap.Spot spot) {
        return this.dry.computeIfAbsent((long) spot.x << 32 ^ spot.z & 0xFFFFFFFFL, key -> {
            for (int[] probe : PROBES) {
                if (sea(this.coarse.getInts(spot.x + probe[0] >> 2, spot.z + probe[1] >> 2, 1, 1)[0])) {
                    return false;
                }
            }
            return true;
        });
    }

    private static boolean sea(int id) {
        Biome biome = Biome.getBiome(id);
        return biome == null || BiomeDictionary.hasType(biome, BiomeDictionary.Type.OCEAN);
    }
}
