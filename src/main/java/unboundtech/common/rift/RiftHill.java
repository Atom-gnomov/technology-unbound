package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import net.minecraft.util.EnumFacing;

/**
 * Гора над Разломом там, где своей горы нет (`docs/design/rift_kinds.md` §5).
 * Считает только форму; блоки кладёт {@link RiftBuilder}. Высоты — от пола зала.
 */
final class RiftHill {

    /** Перед воротами: проход шире балкона, дальше он расходится. */
    private static final int GAP = 4;
    /** Крутизна меняется от места к месту в этих пределах. */
    private static final double GENTLE = 0.72;
    private static final double SHARP = 1.32;
    /** Насколько скруглены вершины. */
    private static final double ROUND = 5.0;
    private static final double SPUR_HALF = 3.0;
    private static final double SPUR_SLOPE = 0.85;
    private static final double MARGIN = 3.0;
    private static final int PEAKS = 4;

    private final Rift rift;
    private final int seed;
    /** {x0, z0, x1, z1, верх}: ниже этого гора над частью Разлома не опустится. */
    private final double[][] parts;

    RiftHill(Rift rift) {
        this.rift = rift;
        this.seed = (int) (rift.origin.getX() * 341873128L + rift.origin.getZ() * 132897987L);
        this.parts = parts(rift, this.seed);
    }

    private static double[][] parts(Rift rift, int seed) {
        int shaft = rift.shaftZ();
        int back = rift.small ? 5 : 9;
        double x = -rift.side.getXOffset() * back;
        double z = shaft - rift.side.getZOffset() * back;
        double peak = rift.exit + (rift.small ? 10 : 19) + (seed >>> 5) % (rift.small ? 4 : 8);
        double[] top = {x - 1, z - 1, x + 1, z + 1, peak};
        double[] stairs = {-4, shaft - 4, 4, shaft + 4, rift.exit + 5};
        List<double[]> all = new ArrayList<>(Arrays.asList(rift.small
                ? new double[][]{top, stairs, {-8, -8, 8, 8, DenPlan.TOP}, {-3, DenPlan.NORTH, 3, 0, 6}}
                : new double[][]{top, stairs, {-15, -15, 15, 15, RiftPlan.TOP},
                        {-5, RiftPlan.NORTH, 5, 0, 7}, {-46, 24, 46, 52, 16}}));
        // Боковые вершины за воротами: с одной горой получается ровный конус.
        Random random = new Random(seed);
        double from = Math.atan2(-rift.side.getZOffset(), -rift.side.getXOffset());
        for (int i = 0; i < PEAKS; i++) {
            double turn = from + (random.nextDouble() - 0.5) * Math.PI * 1.1;
            double far = (rift.small ? 8 : 15) * (1.0 + random.nextDouble());
            double px = x + Math.cos(turn) * far;
            double pz = z + Math.sin(turn) * far;
            all.add(new double[]{px, pz, px, pz, rift.ground()
                    + (peak - rift.ground()) * (0.4 + 0.42 * random.nextDouble())});
        }
        return all.toArray(new double[0][]);
    }

    /** Дальше этого от оси спуска горы уже нет. */
    static int reach(Rift rift) {
        RiftHill hill = new RiftHill(rift);
        double far = 0.0;
        for (double[] part : hill.parts) {
            double spread = Math.max(0.0, (part[4] + MARGIN - rift.ground() + 6.0) / GENTLE) + ROUND;
            far = Math.max(far, Math.max(Math.max(-part[0], part[2]),
                    Math.max(rift.shaftZ() - part[1], part[3] - rift.shaftZ())) + spread);
        }
        // лестница от ворот до земли идёт вполовину полого
        return (int) Math.ceil(Math.max(far,
                RiftBuilder.PORCH_TO + 18 + 2 * (rift.exit - rift.ground())));
    }

    /** Верхний блок горы в этом столбце, если бы прохода к воротам не было. */
    int top(int x, int z) {
        double best = this.spur(x, z);
        double slope = (GENTLE + SHARP) / 2.0 + (SHARP - GENTLE) / 2.0 * this.noise(x, z, 17);
        for (double[] part : this.parts) {
            double dx = Math.max(0.0, Math.max(part[0] - x, x - part[2]));
            double dz = Math.max(0.0, Math.max(part[1] - z, z - part[3]));
            double off = Math.sqrt(dx * dx + dz * dz + ROUND * ROUND) - ROUND;
            best = Math.max(best, part[4] + MARGIN - off * slope);
        }
        double foot = best - this.rift.ground();
        if (foot <= -6.0) {
            return Integer.MIN_VALUE;
        }
        if (foot < 6.0) {   // подножие сходит на нет полого
            best = this.rift.ground() + (foot + 6.0) * (foot + 6.0) / 24.0;
        }
        double rough = Math.max(0.0, Math.min(1.0, (foot + 6.0) / 12.0));
        best += (this.noise(x, z, 11) * 3.0 + this.noise(x, z, 5) * 1.8) * rough;
        return (int) Math.floor(best);
    }

    /** Отрог, по гребню которого спускается лестница. */
    private double spur(int x, int z) {
        int out = this.out(x, z);
        if (out < 5) {
            return Double.NEGATIVE_INFINITY;
        }
        double aside = Math.max(0.0, this.along(x, z) - SPUR_HALF);
        return this.rift.exit - Math.max(0, out - RiftBuilder.PORCH_TO) / 2.0 - aside * SPUR_SLOPE;
    }

    /** Сколько блоков от оси спуска в сторону ворот. */
    int out(int x, int z) {
        EnumFacing side = this.rift.side;
        return x * side.getXOffset() + (z - this.rift.shaftZ()) * side.getZOffset();
    }

    /** И сколько вбок от дорожки. */
    int along(int x, int z) {
        EnumFacing side = this.rift.side;
        return Math.abs(x * side.getZOffset()) + Math.abs((z - this.rift.shaftZ()) * side.getXOffset());
    }

    /** Потолок для горы над проходом к воротам и лестницей. */
    double path(int x, int z) {
        int out = this.out(x, z);
        int along = this.along(x, z);
        if (out < 5) {
            return Double.POSITIVE_INFINITY;
        }
        double floor = Math.max(this.rift.ground(),
                this.rift.exit - Math.max(0, out - RiftBuilder.PORCH_TO) / 2.0);
        double aside = along - GAP - Math.max(0, out - RiftBuilder.PORCH_TO) * 0.18;
        return aside <= 0.0 ? floor : floor + aside * 1.7;
    }

    /** Полублоков от пола зала до ступени лестницы или −1, если её здесь нет. */
    int stair(int x, int z) {
        int out = this.out(x, z) - RiftBuilder.PORCH_TO;
        int along = this.along(x, z);
        int level = this.rift.exit * 2 - out;
        return out < 1 || along > 1 || level <= this.rift.ground() * 2 ? -1 : level;
    }

    /** Плавный шум −1..1: узлы сетки со случайными высотами. */
    private double noise(int x, int z, int cell) {
        int cx = Math.floorDiv(x, cell);
        int cz = Math.floorDiv(z, cell);
        double fx = ease((x - cx * cell) / (double) cell);
        double fz = ease((z - cz * cell) / (double) cell);
        double north = this.node(cx, cz, cell) * (1 - fx) + this.node(cx + 1, cz, cell) * fx;
        double south = this.node(cx, cz + 1, cell) * (1 - fx) + this.node(cx + 1, cz + 1, cell) * fx;
        return north * (1 - fz) + south * fz;
    }

    private static double ease(double t) {
        return t * t * (3 - 2 * t);
    }

    private double node(int x, int z, int cell) {
        int h = this.seed + x * 374761393 + z * 668265263 + cell * 1274126177;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 32767.5 - 1.0;
    }
}
