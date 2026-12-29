package unboundtech.common.rift;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkPrimer;
import net.minecraft.world.gen.ChunkGeneratorOverworld;
import net.minecraft.world.gen.IChunkGenerator;

/**
 * Осмотр местности до её создания: ищет склон, в который можно врезать ворота,
 * или ровное место, где можно насыпать гору.
 */
final class RiftSurvey {

    /** Время вышло: осмотр продолжат в следующий тик, прочитанные высоты останутся. */
    static final class Pause extends RuntimeException {
        private static final long serialVersionUID = 1L;

        Pause() {
            super(null, null, false, false);
        }
    }

    private static final int[] ALONG = {-4, 0, 4};
    /** Точка и высота над полом зала, на которой там должна быть порода. */
    private static final int[][] COVER = {{0, 0, 21}, {-19, -19, 21}, {19, -19, 21}, {-19, 19, 21},
            {19, 19, 21}, {0, 28, 21}, {0, -28, 21}, {-45, 25, 19}, {45, 25, 19}, {-45, 51, 19}, {45, 51, 19}};
    /** То же для малого зала: купол, бока и ниша с сундуком. */
    private static final int[][] DEN_COVER = {{0, 0, 9}, {-9, -4, 8}, {9, -4, 8}, {-9, 5, 8}, {9, 5, 8},
            {-3, -14, 7}, {3, -14, 7}};
    private static final int REMEMBER = 600;
    /** Неровность, которую гора ещё скроет. */
    private static final int BUMPS = 8;

    private final World world;
    private final IChunkGenerator generator;
    private final Map<ChunkPos, int[]> heights = new LinkedHashMap<ChunkPos, int[]>(64, 0.75F, true) {
        private static final long serialVersionUID = 1L;

        @Override
        protected boolean removeEldestEntry(Map.Entry<ChunkPos, int[]> eldest) {
            return this.size() > REMEMBER;
        }
    };
    private long deadline = Long.MAX_VALUE;

    RiftSurvey(World world, IChunkGenerator generator) {
        this.world = world;
        this.generator = generator;
    }

    boolean by(IChunkGenerator other) {
        return this.generator == other;
    }

    /** До какого времени {@link System#nanoTime} можно читать новые чанки. */
    RiftSurvey until(long deadline) {
        this.deadline = deadline;
        return this;
    }

    /** Высота верхнего блока земли; под водой −1. */
    private int ground(int x, int z) {
        ChunkPos at = new ChunkPos(x >> 4, z >> 4);
        int[] map = this.heights.get(at);
        if (map == null) {
            if (this.deadline != Long.MAX_VALUE && System.nanoTime() > this.deadline) {
                throw new Pause();
            }
            map = this.read(at);
            this.heights.put(at, map);
        }
        return map[(x & 15) << 4 | z & 15];
    }

    private int[] read(ChunkPos at) {
        int[] map = new int[256];
        if (this.generator instanceof ChunkGeneratorOverworld) {
            // Черновик рельефа без пещер и построек: ваниль сама так ищет место особняку.
            ChunkPrimer primer = new ChunkPrimer();
            ((ChunkGeneratorOverworld) this.generator).setBlocksInChunk(at.x, at.z, primer);
            for (int i = 0; i < 256; i++) {
                // findGroundBlockIdx смотрит в соседний столбец и на краю чанка падает
                int y = 255;
                while (y > 0 && primer.getBlockState(i >> 4, y, i & 15).getMaterial() == Material.AIR) {
                    y--;
                }
                map[i] = solid(primer.getBlockState(i >> 4, y, i & 15)) ? y : -1;
            }
        } else {
            Chunk chunk = this.generator.generateChunk(at.x, at.z);
            BlockPos.MutableBlockPos top = new BlockPos.MutableBlockPos();
            for (int i = 0; i < 256; i++) {
                int y = chunk.getTopFilledSegment() + 15;
                while (y > 0 && chunk.getBlockState(top.setPos(i >> 4, y, i & 15)).getMaterial()
                        == Material.AIR) {
                    y--;
                }
                map[i] = solid(chunk.getBlockState(top.setPos(i >> 4, y, i & 15))) ? y : -1;
            }
        }
        return map;
    }

    private static boolean solid(IBlockState state) {
        return state.getMaterial().isSolid();
    }

    /** Лучший склон в чанке и его соседях или {@code null}. */
    @Nullable
    Rift around(ChunkPos spot, int rise, int lowest, int highest, RiftKind kind) {
        Rift best = null;
        int score = Integer.MIN_VALUE;
        for (int x = spot.getXStart() - 12; x <= spot.getXEnd() + 12; x += 3) {
            for (int z = spot.getZStart() - 12; z <= spot.getZEnd() + 12; z += 3) {
                int hill = this.ground(x, z);
                if (hill < lowest + rise) {
                    continue;
                }
                for (EnumFacing side : EnumFacing.HORIZONTALS) {
                    int next = this.score(x, z, hill, side, rise, lowest, highest);
                    if (next > score) {
                        Rift rift = Rift.under(new BlockPos(x, this.porch(x, z, side), z), side,
                                kind, false);
                        if (this.covered(rift)) {
                            score = next;
                            best = rift;
                        }
                    }
                }
            }
        }
        return best;
    }

    /** Разлом под собственной горой посреди этого чанка, если здесь сухо и ровно. */
    @Nullable
    Rift level(ChunkPos spot, Random random, RiftKind kind, boolean small) {
        int x = spot.getXStart() + 8;
        int z = spot.getZStart() + 8;
        int step = small ? 6 : 9;
        int low = Integer.MAX_VALUE;
        int high = Integer.MIN_VALUE;
        int sum = 0;
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                int ground = this.ground(x + dx * step, z + dz * step);
                if (ground < 1) {
                    return null;
                }
                low = Math.min(low, ground);
                high = Math.max(high, ground);
                sum += ground;
            }
        }
        if (high - low > BUMPS) {
            return null;
        }
        Rift rift = Rift.hill(new BlockPos(x, Math.round(sum / 25.0F), z),
                EnumFacing.byHorizontalIndex(random.nextInt(4)), kind, small);
        return rift.exit > rift.ground() || this.covered(rift) ? rift : null;
    }

    private int porch(int x, int z, EnumFacing side) {
        return this.ground(x + side.getXOffset() * 7, z + side.getZOffset() * 7);
    }

    /** Чем ровнее площадка, выше гора за спиной и свободнее вид, тем лучше. */
    private int score(int x, int z, int hill, EnumFacing side, int rise, int lowest, int highest) {
        int floor = this.porch(x, z, side);
        if (floor < lowest || floor > highest || hill - floor < rise) {
            return Integer.MIN_VALUE;
        }
        int rough = 0;
        for (int along : ALONG) {
            for (int out = 6; out <= 10; out += 4) {
                int ground = this.ground(x + side.getXOffset() * out + side.getZOffset() * along,
                        z + side.getZOffset() * out + side.getXOffset() * along);
                if (ground < 0 || ground > floor + 6 || ground < floor - 12) {
                    return Integer.MIN_VALUE;
                }
                rough += Math.abs(ground - floor);
            }
            // дальше гора не должна снова подниматься прямо перед вратами
            if (this.ground(x + side.getXOffset() * 16 + side.getZOffset() * along,
                    z + side.getZOffset() * 16 + side.getXOffset() * along) > floor + 3) {
                return Integer.MIN_VALUE;
            }
        }
        return Math.min(12, hill - floor) * 2 - rough;
    }

    /** Над всеми залами должна остаться порода, иначе купол вылезет в долину. */
    private boolean covered(Rift rift) {
        for (int[] at : rift.small ? DEN_COVER : COVER) {
            if (this.ground(rift.origin.getX() + at[0], rift.origin.getZ() + at[1])
                    < rift.origin.getY() + at[2]) {
                return false;
            }
        }
        return true;
    }
}
