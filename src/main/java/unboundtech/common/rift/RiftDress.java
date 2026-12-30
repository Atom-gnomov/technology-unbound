package unboundtech.common.rift;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import unboundtech.common.UTBlocks;
import unboundtech.common.blocks.BlockRiftBrick;
import unboundtech.common.blocks.BlockRiftDebris;
import unboundtech.common.blocks.BlockRiftLamp;
import unboundtech.common.blocks.BlockRiftStyled;
import unboundtech.common.rift.RiftPlan.Cell;

/**
 * Отделка: цвет кладки зависит от цеха, следы времени от {@link RiftWear}. На
 * чертёж не влияет: проходы, машины и бой остаются прежними. Всё считается по
 * координатам, поэтому соседние чанки сходятся, а починка возвращает то же самое.
 */
public final class RiftDress {

    private RiftDress() {
    }

    /** Кладка этого цеха; у Разломов прежних версий всё как было. */
    /** Кирпич того Разлома, на чьей арене стоит пьедестал. */
    public static IBlockState brick(net.minecraft.world.World world, BlockPos pedestal) {
        return style(RiftMap.of(world).at(pedestal.add(0, -1, -RiftPlan.PEDESTAL_Z)),
                UTBlocks.riftBrick.getDefaultState());
    }

    static IBlockState style(Rift rift, IBlockState state) {
        return rift != null && rift.plan > 0 && state.getBlock() instanceof BlockRiftStyled
                ? state.withProperty(BlockRiftStyled.KIND, rift.kind) : state;
    }

    static IBlockState dress(Rift rift, BlockPos pos, Cell cell, IBlockState state) {
        if (rift == null || rift.plan == 0) {
            return state;
        }
        IBlockState styled = style(rift, state);
        int x = pos.getX() - rift.origin.getX();
        int y = pos.getY() - rift.origin.getY();
        int z = pos.getZ() - rift.origin.getZ();
        // На арене свет и пол не трогаем: по ним читают бой.
        boolean arena = !rift.small && z < 22;
        if (cell == Cell.BRICK && (rift.wear == RiftWear.OVERGROWN || rift.wear == RiftWear.FROZEN)) {
            return patch(pos, 3) < (arena ? 0.25 : 0.5)
                    ? styled.withProperty(BlockRiftBrick.WEAR, rift.wear) : styled;
        }
        if (cell == Cell.LAMP && !arena) {
            return styled.withProperty(BlockRiftLamp.LIT, noise(pos, 1) >= rift.wear.dark);
        }
        if (cell == Cell.AIR && !arena && rift.wear != RiftWear.WHOLE && !rift.stairs(x, z)) {
            if (rift.at(x, y - 1, z) == Cell.TILE && patch(pos, 5) < 0.33) {
                return UTBlocks.riftLitter.getDefaultState().withProperty(BlockRiftDebris.WEAR, rift.wear);
            }
            if (rift.at(x, y + 1, z) == Cell.BRICK && patch(pos, 7) < 0.2) {
                return UTBlocks.riftHanging.getDefaultState().withProperty(BlockRiftDebris.WEAR, rift.wear);
            }
        }
        return styled;
    }

    /** Число от нуля до единицы, своё у каждой клетки. */
    private static double noise(BlockPos pos, int salt) {
        return noise(pos.getX(), pos.getY(), pos.getZ(), salt);
    }

    private static double noise(int x, int y, int z, int salt) {
        long mix = x * 3129871L ^ z * 116129781L ^ y * 42317861L ^ salt * 0x9E3779B97F4A7C15L;
        mix = (mix ^ mix >>> 30) * 0xBF58476D1CE4E5B9L;
        mix = (mix ^ mix >>> 27) * 0x94D049BB133111EBL;
        return ((mix ^ mix >>> 31) >>> 11) * 0x1.0p-53;
    }

    /** То же, но пятнами в три блока, а не россыпью. */
    private static double patch(BlockPos pos, int salt) {
        double blot = noise(Math.floorDiv(pos.getX(), 3), Math.floorDiv(pos.getY(), 3),
                Math.floorDiv(pos.getZ(), 3), salt);
        return blot * 0.7 + noise(pos, salt + 1) * 0.3;
    }
}
