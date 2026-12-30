package unboundtech.common.rift;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.gen.IChunkGenerator;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import net.minecraftforge.common.BiomeDictionary;
import net.minecraftforge.common.util.Constants;
import unboundtech.UTLog;
import unboundtech.common.world.WorldGenRottingCrater;
import unboundtech.config.UTConfig;

/**
 * Где стоят Разломы (`dungeon_and_boss.md` §3.1, `docs/design/rift_kinds.md`).
 * Мир порезан на участки: большие, по одному Разлому с Колоссом, и малые, по
 * одному залу с Надзирателем.
 *
 * <p>Судьбу участка решают целиком, один раз: когда рядом с возможным местом
 * создаётся местность или когда участок попал на экран КПК. Высоты берутся у
 * генератора мира, соседние чанки ради этого не создаются. Если на месте уже
 * успели побывать, его пропускают: половина данжа, обрезанная по границе старых
 * чанков, никому не нужна.
 */
public final class RiftMap extends WorldSavedData {

    private static final String NAME = "unboundtech_rifts";
    /** За сколько чанков до места принимать решение: дальше Разлом с горой не достаёт. */
    private static final int NOTICE = 9;
    /** Сколько точек участка проверить на горы и сколько из них осмотреть. */
    private static final int TRIES = 48;
    private static final int SLOPES = 3;
    private static final int LEVELS = 4;
    private static final int RISE = 5;
    private static final int MAX_ENTRANCE = 150;
    private static final int APART = 48;
    private static final int VILLAGE = 7;
    /** Так помечены решённые участки в файлах прежних версий. */
    private static final int OLD_SECTION = 10_000_000;

    /** Участок большой или малой сетки. */
    private static final class Plot {
        final boolean small;
        final int x;
        final int z;

        Plot(boolean small, int x, int z) {
            this.small = small;
            this.x = x;
            this.z = z;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Plot && ((Plot) other).small == this.small
                    && ((Plot) other).x == this.x && ((Plot) other).z == this.z;
        }

        @Override
        public int hashCode() {
            return (this.x * 31 + this.z) * 2 + (this.small ? 1 : 0);
        }
    }

    /** Возможное место: склон или ровная земля. */
    private static final class Spot {
        final ChunkPos at;
        final boolean slope;

        Spot(ChunkPos at, boolean slope) {
            this.at = at;
            this.slope = slope;
        }
    }

    private final Map<ChunkPos, Rift> found = new HashMap<>();
    private final Set<Plot> done = new HashSet<>();
    /** Места считаются по зерну мира, сохранять незачем. */
    private final Map<Plot, List<Spot>> spots = new HashMap<>();
    /** Участки, которые попросил показать КПК, и сколько мест в них уже отвергнуто. */
    private final Deque<Plot> wanted = new ArrayDeque<>();
    private final Map<Plot, Integer> tried = new HashMap<>();
    private RiftSurvey survey;

    public RiftMap(String name) {
        super(name);
    }

    public static RiftMap of(World world) {
        MapStorage storage = world.getPerWorldStorage();
        RiftMap map = (RiftMap) storage.getOrLoadData(RiftMap.class, NAME);
        if (map == null) {
            map = new RiftMap(NAME);
            storage.setData(NAME, map);
        }
        return map;
    }

    public Collection<Rift> all() {
        return Collections.unmodifiableCollection(this.found.values());
    }

    /**
     * Участки решены при других настройках: где Разлома не нашлось, ищем заново.
     * Где он есть, второго не будет, а в исследованных местах помешает {@link #untouched}.
     */
    private void recount(boolean small) {
        this.done.removeIf(plot -> plot.small == small);
        for (Rift rift : this.found.values()) {
            if (rift.small == small) {
                this.done.add(plot(small, rift.origin.getX() >> 4,
                        rift.origin.getZ() + rift.shaftZ() >> 4));
            }
        }
    }

    /** Построенный по команде Разлом тоже занимает место на карте. */
    public void add(Rift rift) {
        this.found.put(new ChunkPos(rift.origin), rift);
        this.markDirty();
    }

    /** Разлом с этим залом или {@code null}. */
    @Nullable
    public Rift at(BlockPos origin) {
        Rift rift = this.found.get(new ChunkPos(origin));
        return rift != null && rift.origin.equals(origin) ? rift : null;
    }

    /** Отмечает, что сюда входили или что хозяин побеждён: это видно на КПК. */
    public void mark(@Nullable Rift rift, boolean cleared) {
        if (rift != null && !(rift.visited && (rift.cleared || !cleared))) {
            rift.visited = true;
            rift.cleared |= cleared;
            this.markDirty();
        }
    }

    /** Погиб один из бригады; с последним малый Разлом пройден. */
    public void fell(@Nullable Rift rift) {
        if (rift != null && rift.left > 0) {
            rift.left--;
            this.markDirty();
            if (rift.left == 0) {
                this.mark(rift, true);
            }
        }
    }

    private static int size(boolean small) {
        return small ? UTConfig.riftSmallSection : UTConfig.riftSection;
    }

    private static Plot plot(boolean small, int chunkX, int chunkZ) {
        return new Plot(small, Math.floorDiv(chunkX, size(small)), Math.floorDiv(chunkZ, size(small)));
    }

    // ================= создаётся местность =================

    /** Создаётся чанк: решает судьбу соседних участков, если пора. */
    public void approach(World world, IChunkGenerator generator, int chunkX, int chunkZ) {
        ChunkPos current = new ChunkPos(chunkX, chunkZ);
        for (int grid = 0; grid < 2; grid++) {
            Plot from = plot(grid == 1, chunkX - NOTICE, chunkZ - NOTICE);
            Plot to = plot(grid == 1, chunkX + NOTICE, chunkZ + NOTICE);
            for (int x = from.x; x <= to.x; x++) {
                for (int z = from.z; z <= to.z; z++) {
                    Plot plot = new Plot(grid == 1, x, z);
                    if (!this.done.contains(plot) && this.close(world, plot, current)) {
                        this.decide(world, generator, plot, current, Long.MAX_VALUE);
                    }
                }
            }
        }
    }

    private boolean close(World world, Plot plot, ChunkPos current) {
        for (Spot spot : this.spots(world, plot)) {
            if (Math.abs(spot.at.x - current.x) <= NOTICE && Math.abs(spot.at.z - current.z) <= NOTICE) {
                return true;
            }
        }
        return false;
    }

    // ================= осмотр для КПК =================

    /**
     * Ставит в очередь ещё не решённые участки вокруг.
     *
     * @return сколько из них ждут осмотра
     */
    public int look(BlockPos from, int smallRange) {
        List<Plot> around = new ArrayList<>();
        Plot home = plot(false, from.getX() >> 4, from.getZ() >> 4);
        for (int x = home.x - 1; x <= home.x + 1; x++) {
            for (int z = home.z - 1; z <= home.z + 1; z++) {
                around.add(new Plot(false, x, z));
            }
        }
        Plot low = plot(true, from.getX() - smallRange >> 4, from.getZ() - smallRange >> 4);
        Plot high = plot(true, from.getX() + smallRange >> 4, from.getZ() + smallRange >> 4);
        for (int x = low.x; UTConfig.riftSmall && x <= high.x; x++) {
            for (int z = low.z; z <= high.z; z++) {
                around.add(new Plot(true, x, z));
            }
        }
        around.removeIf(this.done::contains);
        around.sort(java.util.Comparator.comparingDouble(plot -> {
            double dx = (plot.x + 0.5) * size(plot.small) * 16 - from.getX();
            double dz = (plot.z + 0.5) * size(plot.small) * 16 - from.getZ();
            return dx * dx + dz * dz;
        }));
        for (Plot plot : around) {
            if (!this.wanted.contains(plot)) {
                this.wanted.add(plot);
            }
        }
        return around.size();
    }

    /** Осматривает участки из очереди, пока не вышло время. */
    public void work(World world, IChunkGenerator generator, long nanos) {
        long deadline = System.nanoTime() + nanos;
        while (!this.wanted.isEmpty() && System.nanoTime() < deadline) {
            Plot plot = this.wanted.peek();
            if (!this.done.contains(plot) && !this.decide(world, generator, plot, null, deadline)) {
                return;
            }
            this.wanted.remove();
        }
    }

    /** Ищет ближайший Разлом такого размера и цеха, заглядывая на соседние участки. */
    @Nullable
    Rift nearest(World world, IChunkGenerator generator, BlockPos from, boolean small,
                 @Nullable RiftKind kind) {
        this.look(from, small ? UTConfig.riftSmallSection * 16 : 0);
        this.work(world, generator, Long.MAX_VALUE / 4);
        Rift best = null;
        for (Rift rift : this.found.values()) {
            if (rift.small == small && (kind == null || rift.kind == kind) && (best == null
                    || rift.entrance().distanceSq(from) < best.entrance().distanceSq(from))) {
                best = rift;
            }
        }
        return best;
    }

    // ================= решение =================

    /** Решает судьбу участка; {@code false}, если не хватило времени. */
    private boolean decide(World world, IChunkGenerator generator, Plot plot,
                           @Nullable ChunkPos current, long deadline) {
        if (this.survey == null || !this.survey.by(generator)) {
            this.survey = new RiftSurvey(world, generator);
        }
        List<Spot> spots = this.spots(world, plot);
        Rift rift = null;
        for (int i = this.tried.getOrDefault(plot, 0); rift == null && i < spots.size(); i++) {
            Spot spot = spots.get(i);
            Random random = new Random(world.getSeed() ^ spot.at.x * 341873128712L
                    + spot.at.z * 132897987541L);
            RiftKind kind = RiftKind.pick(biome(world, spot.at), random);
            try {
                this.survey.until(deadline);
                rift = spot.slope ? this.survey.around(spot.at, RISE, UTConfig.riftEntrance,
                        MAX_ENTRANCE, kind) : this.survey.level(spot.at, random, kind, plot.small);
            } catch (RiftSurvey.Pause pause) {
                this.tried.put(plot, i);
                return false;
            }
            if (rift != null && !(this.alone(rift) && !WorldGenRottingCrater.claims(world, rift.minX(), rift.minZ(),
                    rift.maxX(), rift.maxZ()) && untouched(world, rift, current))) {
                rift = null;
            }
        }
        this.tried.remove(plot);
        this.done.add(plot);
        this.markDirty();
        if (rift != null) {
            rift.wear = RiftWear.pick(biome(world, new ChunkPos(rift.origin)),
                    new Random(rift.origin.toLong() * 31L + 7L));
            this.found.put(new ChunkPos(rift.origin), rift);
            UTLog.info("Mechanist Rift ({}{}): entrance at {}, hall at {}", rift.small ? "small " : "",
                    rift.kind.key, rift.entrance(), rift.origin);
        }
        return true;
    }

    private boolean alone(Rift rift) {
        for (Rift other : this.found.values()) {
            if (other.touches(rift.minX() - APART, rift.minZ() - APART,
                    rift.maxX() + APART, rift.maxZ() + APART)) {
                return false;
            }
        }
        return true;
    }

    /** На месте Разлома ещё ничего не создавали, кроме чанка, который создаётся сейчас. */
    private static boolean untouched(World world, Rift rift, @Nullable ChunkPos current) {
        for (int x = rift.minX() - 8 >> 4; x <= rift.maxX() - 8 >> 4; x++) {
            for (int z = rift.minZ() - 8 >> 4; z <= rift.maxZ() - 8 >> 4; z++) {
                if (current != null && current.x == x && current.z == z
                        || !world.getChunkProvider().isChunkGeneratedAt(x, z)) {
                    continue;
                }
                Chunk chunk = world.getChunkProvider().getLoadedChunk(x, z);
                if (chunk == null || chunk.isTerrainPopulated()) {
                    return false;
                }
            }
        }
        return true;
    }

    // ================= места =================

    private List<Spot> spots(World world, Plot plot) {
        return this.spots.computeIfAbsent(plot, key -> {
            List<Spot> all = new ArrayList<>();
            int size = size(key.small);
            Random random = new Random(world.getSeed() ^ key.x * 341873128712L
                    + key.z * 132897987541L + (key.small ? 0x534D414CL : 0x52494654L));
            int margin = Math.min(key.small ? 3 : 6, size / 4);
            for (int i = 0; !key.small && i < TRIES && all.size() < SLOPES; i++) {
                ChunkPos at = random(key, size, margin, random);
                if (BiomeDictionary.hasType(biome(world, at), BiomeDictionary.Type.MOUNTAIN)) {
                    all.add(new Spot(at, true));
                }
            }
            if (key.small ? !UTConfig.riftSmall : !UTConfig.riftHills) {
                return all;
            }
            int wanted = all.size() + LEVELS;
            for (int i = 0; i < TRIES && all.size() < wanted; i++) {
                ChunkPos at = random(key, size, margin, random);
                if (dry(biome(world, at)) && !village(world, at)) {
                    all.add(new Spot(at, false));
                }
            }
            return all;
        });
    }

    private static ChunkPos random(Plot plot, int size, int margin, Random random) {
        return new ChunkPos(plot.x * size + margin + random.nextInt(size - 2 * margin),
                plot.z * size + margin + random.nextInt(size - 2 * margin));
    }

    static Biome biome(World world, ChunkPos at) {
        return world.getBiomeProvider().getBiome(at.getBlock(8, 64, 8));
    }

    private static boolean dry(Biome biome) {
        return !BiomeDictionary.hasType(biome, BiomeDictionary.Type.WATER)
                && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.BEACH)
                && !BiomeDictionary.hasType(biome, BiomeDictionary.Type.VOID);
    }

    /** Может ли рядом стоять деревня: место для неё ваниль тоже считает по зерну. */
    private static boolean village(World world, ChunkPos at) {
        for (int x = Math.floorDiv(at.x - VILLAGE, 32); x <= Math.floorDiv(at.x + VILLAGE, 32); x++) {
            for (int z = Math.floorDiv(at.z - VILLAGE, 32); z <= Math.floorDiv(at.z + VILLAGE, 32); z++) {
                Random random = new Random(x * 341873128712L + z * 132897987541L
                        + world.getSeed() + 10387312);
                int chunkX = x * 32 + random.nextInt(24);
                int chunkZ = z * 32 + random.nextInt(24);
                if (Math.abs(chunkX - at.x) <= VILLAGE && Math.abs(chunkZ - at.z) <= VILLAGE) {
                    return true;
                }
            }
        }
        return false;
    }

    // ================= память =================

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        NBTTagList rifts = tag.getTagList("Rifts", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < rifts.tagCount(); i++) {
            Rift rift = Rift.read(rifts.getCompoundTagAt(i));
            this.found.put(new ChunkPos(rift.origin), rift);
        }
        int[] closed = tag.getIntArray("Closed");
        for (int i = 0; i + 1 < closed.length; i += 2) {
            if (closed[i] > OLD_SECTION / 2) {
                this.done.add(new Plot(false, closed[i] - OLD_SECTION, closed[i + 1]));
            }
        }
        int[] plots = tag.getIntArray("Plots");
        for (int i = 0; i + 2 < plots.length; i += 3) {
            this.done.add(new Plot(plots[i] == 1, plots[i + 1], plots[i + 2]));
        }
        int[] rules = tag.getIntArray("Rules");
        if (rules.length == 3) {
            if (rules[0] != UTConfig.riftSection || rules[1] == 0 && UTConfig.riftHills) {
                this.recount(false);
            }
            if (rules[2] != UTConfig.riftSmallSection) {
                this.recount(true);
            }
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList rifts = new NBTTagList();
        for (Rift rift : this.found.values()) {
            rifts.appendTag(rift.write());
        }
        tag.setTag("Rifts", rifts);
        int[] plots = new int[this.done.size() * 3];
        int i = 0;
        for (Plot plot : this.done) {
            plots[i++] = plot.small ? 1 : 0;
            plots[i++] = plot.x;
            plots[i++] = plot.z;
        }
        tag.setIntArray("Plots", plots);
        tag.setIntArray("Rules", new int[]{UTConfig.riftSection, UTConfig.riftHills ? 1 : 0,
                UTConfig.riftSmallSection});
        return tag;
    }
}
