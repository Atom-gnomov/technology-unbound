package unboundtech.common.rift;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import net.minecraft.util.EnumFacing;
import unboundtech.common.rift.RiftPlan.Cell;

/**
 * Малый Разлом (`docs/design/rift_kinds.md` §4): круглый зал, ниша с сундуком в
 * глубине и такой же винтовой спуск, как у большого. Начало координат в центре
 * зала, y = 0 — плиты пола, вход с юга.
 */
public final class DenPlan {

    static final int SHAFT_Z = 17;
    static final int NORTH = -14;
    static final int SHELL = 11;
    static final int TOP = 8;
    /** Где спит Надзиратель и откуда его видно с порога. */
    public static final int LAIR_Z = -5;
    /** Выше этого в зале только кладка. */
    public static final int CEILING = 7;
    static final int CHEST_Z = -12;

    /** Рабочее место бригады: где стоят и с какой стороны машина. */
    static final class Bench {
        final int x;
        final int z;
        final EnumFacing side;

        private Bench(int x, int z, EnumFacing side) {
            this.x = x;
            this.z = z;
            this.side = side;
        }
    }

    /** Две машины у стен и одна перед нишей; место у неё то же, где спал бы Надзиратель. */
    static final List<Bench> BENCHES = Collections.unmodifiableList(Arrays.asList(
            new Bench(-7, -2, EnumFacing.WEST), new Bench(0, LAIR_Z, EnumFacing.NORTH),
            new Bench(7, -2, EnumFacing.EAST)));

    /** Где висят техно-духи, если зал достался им. */
    static final int[][] NEST = {{0, LAIR_Z}, {-3, -4}, {3, -4}, {-2, -2}, {2, -2}};
    static final int ROUND = 0;
    static final int SQUARE = 1;
    static final int CROSS = 2;

    private static final double WALL = 9.6;
    private static final double RIM = 11.3;
    private static final int EAVES = 4;

    private DenPlan() {
    }

    private static int ceiling(double r) {
        double t = Math.min(1.0, r / WALL);
        return EAVES + (int) (2.6 * Math.sqrt(1.0 - t * t));
    }

    static Cell at(int x, int y, int z, int shape) {
        if (y < RiftPlan.BOTTOM || y > TOP) {
            return null;
        }
        double r = Math.sqrt(x * x + z * z);
        int side = Math.abs(x);
        if (z >= 9 && z <= SHAFT_Z - 5 && side <= 2 && y <= 4) {   // проход к лестнице
            return side <= 1 && y >= 1 && y <= 3 ? Cell.AIR
                    : y == 0 ? side == 0 ? Cell.VEIN : Cell.TILE : Cell.BRICK;
        }
        if (z <= -9 && z >= NORTH && side <= 3 && y <= 5) {   // ниша цеха
            return niche(x, y, z);
        }
        if (shape != ROUND) {
            return angular(x, y, z, r, shape);
        }
        if (r <= WALL) {
            if (y <= 0) {
                return y < 0 ? Cell.BRICK : floor(x, z, r);
            }
            int top = ceiling(r);
            return y > top ? y <= top + 2 ? Cell.BRICK : null : wall(x, y, z, r);
        }
        return r <= RIM && y <= EAVES + 2 ? Cell.BRICK : null;
    }

    /** Тот же зал, но с бригадой: по бокам от машин стеллажи. */
    static Cell manned(int x, int y, int z, int shape) {
        int side = Math.abs(x);
        boolean rack = side == 8 && Math.abs(z + 2) == 1 && (y == 1 || y == 2)
                || side == 1 && z == LAIR_Z - 1 && y == 1;
        return rack ? Cell.RACK : at(x, y, z, shape);
    }

    /** Гнездо: лом, вокруг которого вьются духи. По краям кучи проход остаётся. */
    static Cell nested(int x, int y, int z, int shape) {
        int side = Math.abs(x);
        int off = Math.abs(z - LAIR_Z);
        boolean heap = y == 1 && side + off <= 1 || y == 2 && side + off == 0;
        return heap ? Cell.SCRAP : at(x, y, z, shape);
    }

    private static boolean inside(int x, int z, int shape) {
        int wide = Math.max(Math.abs(x), Math.abs(z));
        return shape == SQUARE ? wide <= 8 : wide <= 5 || wide <= 8 && Math.min(Math.abs(x), Math.abs(z)) <= 3;
    }

    /** Квадратный зал с колоннами и зал крестом. */
    private static Cell angular(int x, int y, int z, double r, int shape) {
        if (!inside(x, z, shape)) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (inside(x + dx, z + dz, shape)) {
                        return y <= EAVES + 3 ? Cell.BRICK : null;
                    }
                }
            }
            return null;
        }
        if (y <= 0) {
            return y < 0 ? Cell.BRICK : floor(x, z, r);
        }
        int side = Math.abs(x);
        int off = Math.abs(z);
        int top = Math.max(side, off) <= 4 ? EAVES + 2 : EAVES + 1;
        if (y > top) {
            return y <= top + 2 ? Cell.BRICK : null;
        }
        boolean pillar = side == 5 && off == 5
                || (shape == SQUARE ? off == 8 && side == 4 || side == 8 && (z == 4 || z == -7)
                : off == 8 && side == 3 || side == 8 && z == 3);
        return !pillar ? Cell.AIR : y == 3 ? Cell.LAMP : Cell.PILLAR;
    }

    private static Cell niche(int x, int y, int z) {
        int side = Math.abs(x);
        if (side <= 2 && z >= NORTH + 1 && y >= 1 && y <= 4) {
            if (x == 0 && z == CHEST_Z && y == 1) {
                return Cell.STORE;
            }
            return side == 2 && z == NORTH + 1 ? y == 3 ? Cell.LAMP : Cell.PILLAR
                    : x == 0 && z == NORTH + 1 && y == 3 ? Cell.EMBLEM : Cell.AIR;
        }
        return y == 0 && side <= 2 && z >= NORTH + 1 ? Cell.TILE : Cell.BRICK;
    }

    /** Кольцо жил вокруг логова и луч к выходу. */
    private static Cell floor(int x, int z, double r) {
        double lair = Math.sqrt(x * x + (z - LAIR_Z) * (z - LAIR_Z));
        return Math.abs(lair - 3.0) < 0.5 || x == 0 && z > LAIR_Z + 3 ? Cell.VEIN : Cell.TILE;
    }

    /** Восемь пилястр с лампами; у входа и ниши их нет. */
    private static Cell wall(int x, int y, int z, double r) {
        if (r <= WALL - 1.0) {
            return Cell.AIR;
        }
        double turn = Math.toDegrees(Math.atan2(z, x));
        int step = (int) Math.round(turn / 30.0);
        boolean near = Math.abs(turn - step * 30.0) < 3.4 && Math.floorMod(step, 6) != 3;
        return near ? y == 3 ? Cell.LAMP : Cell.PILLAR : Cell.AIR;
    }
}
