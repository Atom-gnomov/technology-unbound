package unboundtech.common.rift;

import java.util.HashMap;
import java.util.Map;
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

/** Осмотр местности до её создания: ищет склон, в который можно врезать ворота. */
final class RiftSurvey {

    private static final int[] ALONG = {-4, 0, 4};
    private static final int[][] COVER = {{0, 0}, {-19, -19}, {19, -19}, {-19, 19}, {19, 19}, {0, 28}, {0, -28}};

    private final World world;
    private final IChunkGenerator generator;
    private final Map<ChunkPos, int[]> heights = new HashMap<>();

    RiftSurvey(World world, IChunkGenerator generator) {
        this.world = world;
        this.generator = generator;
    }

    /** Высота верхнего блока земли; под водой −1. */
    private int ground(int x, int z) {
        int[] map = this.heights.computeIfAbsent(new ChunkPos(x >> 4, z >> 4), this::read);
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
            for (int i = 0; i < 256; i++) {
                int y = Math.max(0, chunk.getHeightValue(i >> 4, i & 15) - 1);
                map[i] = solid(chunk.getBlockState(i >> 4, y, i & 15)) ? y : -1;
            }
        }
        return map;
    }

    private static boolean solid(IBlockState state) {
        return state.getMaterial().isSolid();
    }

    /** Лучший склон в чанке и его соседях или {@code null}. */
    @Nullable
    Rift around(ChunkPos spot, int rise, int lowest, int highest) {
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
                        Rift rift = Rift.under(new BlockPos(x, this.porch(x, z, side), z), side);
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
        for (int[] at : COVER) {
            if (this.ground(rift.origin.getX() + at[0], rift.origin.getZ() + at[1])
                    < rift.origin.getY() + RiftPlan.TOP + 3) {
                return false;
            }
        }
        return true;
    }
}
