package unboundtech.common.rift;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.EnumFacing;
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
import unboundtech.config.UTConfig;

/**
 * Где стоят Разломы (`dungeon_and_boss.md` §3.1): мир порезан на участки, на
 * участке не больше одного Разлома, и только в горах.
 *
 * <p>Место выбирают, когда рядом с ним впервые создаётся местность. Высоты
 * берутся у генератора мира, соседние чанки ради этого не создаются. Если там
 * уже успели побывать, участок остаётся без Разлома: половина данжа, обрезанная
 * по границе старых чанков, никому не нужна.
 */
public final class RiftMap extends WorldSavedData {

    private static final String NAME = "unboundtech_rifts";
    /** За сколько чанков до места принимать решение. */
    private static final int NOTICE = 6;
    /** Сколько точек участка проверить на горы и сколько из них осмотреть. */
    private static final int TRIES = 48;
    private static final int SPOTS = 3;
    private static final int RISE = 5;
    private static final int MAX_ENTRANCE = 150;

    private final Map<ChunkPos, Rift> found = new HashMap<>();
    private final Map<ChunkPos, Boolean> closed = new HashMap<>();
    /** Горные точки участков: считаются по зерну мира, сохранять незачем. */
    private final Map<ChunkPos, ChunkPos[]> spots = new HashMap<>();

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

    public Iterable<Rift> all() {
        return this.found.values();
    }

    /** Построенный по команде Разлом тоже занимает место на карте. */
    public void add(Rift rift) {
        this.found.put(new ChunkPos(rift.origin), rift);
        this.markDirty();
    }

    /** Создаётся чанк: решает судьбу соседних мест, если пора. */
    public void approach(World world, IChunkGenerator generator, int chunkX, int chunkZ) {
        int size = UTConfig.riftSection;
        for (int sx = Math.floorDiv(chunkX - NOTICE, size); sx <= Math.floorDiv(chunkX + NOTICE, size); sx++) {
            for (int sz = Math.floorDiv(chunkZ - NOTICE, size); sz <= Math.floorDiv(chunkZ + NOTICE, size); sz++) {
                for (ChunkPos spot : this.spots(world, sx, sz)) {
                    if (Math.abs(spot.x - chunkX) <= NOTICE && Math.abs(spot.z - chunkZ) <= NOTICE) {
                        this.decide(world, generator, new ChunkPos(sx, sz), spot,
                                new ChunkPos(chunkX, chunkZ));
                    }
                }
            }
        }
    }

    /** Ищет ближайший Разлом, заглядывая на ещё не созданные участки вокруг. */
    @Nullable
    public Rift nearest(World world, IChunkGenerator generator, BlockPos from) {
        int size = UTConfig.riftSection;
        int homeX = Math.floorDiv(from.getX() >> 4, size);
        int homeZ = Math.floorDiv(from.getZ() >> 4, size);
        for (int sx = homeX - 1; sx <= homeX + 1; sx++) {
            for (int sz = homeZ - 1; sz <= homeZ + 1; sz++) {
                for (ChunkPos spot : this.spots(world, sx, sz)) {
                    this.decide(world, generator, new ChunkPos(sx, sz), spot, null);
                }
            }
        }
        Rift best = null;
        for (Rift rift : this.found.values()) {
            if (best == null || rift.entrance().distanceSq(from) < best.entrance().distanceSq(from)) {
                best = rift;
            }
        }
        return best;
    }

    private void decide(World world, IChunkGenerator generator, ChunkPos section, ChunkPos spot,
                        @Nullable ChunkPos current) {
        if (this.closed.containsKey(spot) || this.closed.containsKey(section(section))) {
            return;
        }
        this.closed.put(spot, true);
        this.markDirty();
        Rift rift = new RiftSurvey(world, generator).around(spot, RISE,
                UTConfig.riftEntrance, MAX_ENTRANCE);
        if (rift == null || !untouched(world, rift, current)) {
            return;
        }
        this.closed.put(section(section), true);
        this.found.put(new ChunkPos(rift.origin), rift);
        UTLog.info("Mechanist Rift: entrance at {}, arena at {}", rift.entrance(), rift.origin);
    }

    /** Участки и точки лежат в одном списке, участки отодвинуты далеко за край мира. */
    private static ChunkPos section(ChunkPos section) {
        return new ChunkPos(section.x + 10_000_000, section.z);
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

    private ChunkPos[] spots(World world, int sx, int sz) {
        return this.spots.computeIfAbsent(new ChunkPos(sx, sz), key -> {
            int size = UTConfig.riftSection;
            Random random = new Random(world.getSeed() ^ sx * 341873128712L + sz * 132897987541L
                    + 0x52494654L);
            int margin = Math.min(NOTICE, size / 4);
            java.util.List<ChunkPos> mountains = new java.util.ArrayList<>();
            for (int i = 0; i < TRIES && mountains.size() < SPOTS; i++) {
                ChunkPos at = new ChunkPos(sx * size + margin + random.nextInt(size - 2 * margin),
                        sz * size + margin + random.nextInt(size - 2 * margin));
                Biome biome = world.getBiomeProvider().getBiome(at.getBlock(8, 64, 8));
                if (BiomeDictionary.hasType(biome, BiomeDictionary.Type.MOUNTAIN)) {
                    mountains.add(at);
                }
            }
            return mountains.toArray(new ChunkPos[0]);
        });
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        NBTTagList rifts = tag.getTagList("Rifts", Constants.NBT.TAG_COMPOUND);
        for (int i = 0; i < rifts.tagCount(); i++) {
            Rift rift = Rift.read(rifts.getCompoundTagAt(i));
            this.found.put(new ChunkPos(rift.origin), rift);
        }
        int[] done = tag.getIntArray("Closed");
        for (int i = 0; i + 1 < done.length; i += 2) {
            this.closed.put(new ChunkPos(done[i], done[i + 1]), true);
        }
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        NBTTagList rifts = new NBTTagList();
        for (Rift rift : this.found.values()) {
            rifts.appendTag(rift.write());
        }
        tag.setTag("Rifts", rifts);
        int[] done = new int[this.closed.size() * 2];
        int i = 0;
        for (ChunkPos at : this.closed.keySet()) {
            done[i++] = at.x;
            done[i++] = at.z;
        }
        tag.setIntArray("Closed", done);
        return tag;
    }
}
