package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Чертёж Разлома (`dungeon_and_boss.md` §3.4): арена, преддверие, хранилище и
 * винтовой спуск. Начало координат в центре арены, y = 0 — плиты пола, вход с
 * юга (+z).
 *
 * <p>Каждая клетка считается сама по себе, поэтому мир может строить Разлом по
 * кускам, чанк за чанком, а пьедестал чинит его по тому же чертежу.
 */
public final class RiftPlan {

    /** Что должно стоять в клетке; {@code null} — это не наша забота. */
    public enum Cell {
        AIR, BRICK, TILE, PILLAR, LAMP, VEIN, SCRAP, PEDESTAL, PYLON_BASE, PYLON_CAP,
        GATE, ARCHIVE, CORE, CHEST, STEP,
        /** Сундук и знак цеха: зависят от типа Разлома. */
        STORE, EMBLEM,
        /** Залы и цеха (`docs/design/rift_halls.md`). */
        RACK, TABLE, DUCT, SCHEME, BREAKER, GENERATOR, SHUTTER, LOCKER, VENT, PRESS, STRIPES, BELT,
        MACHINE,
        /** Комнаты второй раскладки: полки, клумбы, клетка, банки, треснувший кожух. */
        BOOKS, SOIL, PLANT, BARS, JAR, LEAK
    }

    public static final int RADIUS = 20;
    /** Дальше от центра арены чертёж кончается, это же граница боя. */
    public static final int REACH = 22;
    public static final int NORTH = -31;
    public static final int SHAFT_Z = 37;
    public static final int SOUTH = SHAFT_Z + 7;
    public static final int BOTTOM = -1;
    public static final int TOP = 18;

    private static final double WALL = 19.6;
    private static final double SHELL = 21.7;
    private static final int EAVES = 7;
    private static final double DOME = 8.0;

    /** Пилоны стоят по диагоналям, номера по часовой стрелке с северо-востока. */
    private static final int[][] PYLON_AT = {{10, -10}, {10, 10}, {-10, 10}, {-10, -10}};
    /** Где в столбе пилона висит катушка: между основанием и навершием. */
    public static final int CORE_Y = 2;

    public static final int PEDESTAL_Z = 11;
    public static final int GATE_Z = -20;
    public static final int ARCHIVE_Z = -28;
    public static final int CHEST_X = -4;
    public static final int CHEST_Z = 28;
    /** Ниши, откуда выходят сервиторы. */
    public static final int DOCK_X = 18;

    private static final double SCRAP_EDGE = 5.6;
    /** В середине кургана сидит сам Колосс. */
    private static final double SCRAP_HOLLOW = 2.4;

    /** Жилы пола кусками; каждый кусок вспыхивает целиком. */
    public static final List<int[][]> VEINS = veins();

    private RiftPlan() {
    }

    public static int[] pylon(int index) {
        return PYLON_AT[index].clone();
    }

    /** Верхняя клетка воздуха над этой точкой пола арены. */
    public static int ceiling(double r) {
        double t = Math.min(1.0, r / RADIUS);
        return EAVES + (int) (DOME * Math.sqrt(1.0 - t * t));
    }

    public static boolean inArena(double x, double y, double z) {
        return x * x + z * z <= RADIUS * RADIUS && y > -1.0 && y < TOP;
    }

    /** Арена, преддверие и хранилище; спуск считает {@link #shaft}. */
    public static Cell at(int x, int y, int z) {
        double r = Math.sqrt(x * x + z * z);
        if (y < BOTTOM || y > TOP) {
            return null;
        }
        Cell passage = passage(x, y, z);
        if (passage != null) {
            return passage;
        }
        if (r <= WALL) {
            if (y == BOTTOM) {
                return Cell.BRICK;
            }
            if (y == 0) {
                return veinAt(x, z) >= 0 ? Cell.VEIN : Cell.TILE;
            }
            int top = ceiling(r);
            if (y <= top) {
                return furniture(x, y, z, r);
            }
            return y <= top + 2 ? shell(x, y, z) : null;
        }
        return r <= SHELL && y <= EAVES + 2 ? shell(x, y, z) : null;
    }

    /** Стены: ниши доков, остальное кирпич. */
    private static Cell shell(int x, int y, int z) {
        if (Math.abs(z) <= 1 && Math.abs(x) == RADIUS && y >= 1 && y <= 3) {
            return Cell.AIR;
        }
        return Cell.BRICK;
    }

    private static Cell furniture(int x, int y, int z, double r) {
        for (int[] at : PYLON_AT) {
            int dx = Math.abs(x - at[0]);
            int dz = Math.abs(z - at[1]);
            if (dx == 0 && dz == 0) {
                return y == 1 ? Cell.PYLON_BASE : y == CORE_Y ? Cell.AIR
                        : y == 3 ? Cell.PYLON_CAP : y == 4 ? Cell.LAMP : Cell.AIR;
            }
            // Два столба поперёк луча к центру: за ними прячутся от тяги.
            boolean across = dx == 1 && dz == 1
                    && (x - at[0]) * (z - at[1]) * at[0] * at[1] < 0;
            if (across) {
                return y <= 4 ? Cell.PILLAR : Cell.AIR;
            }
        }
        if (x == 0 && z == PEDESTAL_Z && y == 1) {
            return Cell.PEDESTAL;
        }
        if (r >= SCRAP_HOLLOW && r <= SCRAP_EDGE && y <= heap(x, z, r)) {
            return Cell.SCRAP;
        }
        if (r > WALL - 1.0 && pilaster(x, z)) {
            return y == 4 ? Cell.LAMP : Cell.PILLAR;
        }
        return Cell.AIR;
    }

    /** Курган: выше у центра, к краю сходит на нет, со стороны пьедестала прогал. */
    private static int heap(int x, int z, double r) {
        if (z > 1 && Math.abs(x) <= 1) {
            return 0;
        }
        int noise = Math.floorMod(x * 734287 + z * 912931 + x * z * 7919, 10);
        double height = (SCRAP_EDGE - r) * 0.75;
        return noise < 3 ? (int) height : (int) (height + 0.75);
    }

    /** Двенадцать пилястр; против входа, хранилища и доков их нет. */
    private static boolean pilaster(int x, int z) {
        double turn = Math.toDegrees(Math.atan2(z, x));
        double from = Math.abs(turn - Math.round(turn / 22.5) * 22.5);
        boolean axis = Math.floorMod((int) Math.round(turn / 22.5), 4) == 0;
        return from <= 1.6 && !axis;
    }

    /** Проход к арене, преддверие, ворота и хранилище. */
    private static Cell passage(int x, int y, int z) {
        if (z >= 19 && z <= 23) {
            return Math.abs(x) > 3 || y > 5 || z < 21 && y < 1 ? null
                    : box(x, y, 0, 2, 4, z >= 21);
        }
        if (z >= 24 && z <= 33) {
            if (z == 33 || z == 24) {
                if (Math.abs(x) > 6 || y > 6) {
                    return null;
                }
                boolean door = y >= 1 && (z == 33 ? Math.abs(x) <= 1 && y <= 3
                        : Math.abs(x) <= 2 && y <= 4);
                return door ? Cell.AIR : y == 0 ? Cell.TILE
                        : x == 0 && y == 5 && z == 24 ? Cell.EMBLEM : Cell.BRICK;
            }
            if (Math.abs(x) > 6 || y > 6) {
                return null;
            }
            if (Math.abs(x) == -CHEST_X && z == CHEST_Z && y == 1) {
                return x == CHEST_X ? Cell.CHEST : Cell.STORE;
            }
            if (Math.abs(x) == 5 && (z == 25 || z == 32) && y >= 1 && y <= 5) {
                return y == 3 ? Cell.LAMP : Cell.PILLAR;
            }
            return box(x, y, 0, 5, 5, true);
        }
        if (z == GATE_Z || z == GATE_Z - 1) {
            return Math.abs(x) <= 1 && y >= 1 && y <= 3 ? Cell.GATE : null;
        }
        if (z >= NORTH && z < GATE_Z - 1) {
            if (Math.abs(x) > 5 || y > 6) {
                return null;
            }
            if (z == NORTH || z == GATE_Z - 2) {
                boolean door = z != NORTH && Math.abs(x) <= 1 && y >= 1 && y <= 3;
                return door ? Cell.AIR : Cell.BRICK;
            }
            if (x == 0 && z == ARCHIVE_Z && y == 1) {
                return Cell.ARCHIVE;
            }
            if (Math.abs(x) == 2 && z == ARCHIVE_Z) {
                return y == 1 ? Cell.PILLAR : y == 2 ? x > 0 ? Cell.CORE : Cell.LAMP
                        : box(x, y, 0, 4, 5, true);
            }
            if (Math.abs(x) == 4 && (z == -23 || z == -30) && y >= 1 && y <= 5) {
                return y == 3 ? Cell.LAMP : Cell.PILLAR;
            }
            return box(x, y, 0, 4, 5, true);
        }
        return null;
    }

    /** Комната: плиты на полу, воздух внутри, кирпич вокруг. */
    private static Cell box(int x, int y, int floor, int half, int height, boolean walls) {
        if (Math.abs(x) <= half && y > floor && y <= floor + height) {
            return Cell.AIR;
        }
        if (Math.abs(x) <= half && y == floor) {
            return Cell.TILE;
        }
        return walls ? Cell.BRICK : null;
    }

    // ================= жилы =================

    private static List<int[][]> veins() {
        List<int[][]> all = new ArrayList<>();
        for (int[] at : PYLON_AT) {
            int sx = Integer.signum(at[0]);
            int sz = Integer.signum(at[1]);
            List<int[]> down = new ArrayList<>();
            down.add(new int[]{at[0], sz * 11});   // к внешнему кольцу
            for (int i = 9; i >= 3; i--) {
                down.add(new int[]{at[0], sz * i});
            }
            all.add(down.toArray(new int[0][]));
            List<int[]> along = new ArrayList<>();
            for (int i = 9; i >= 7; i--) {
                along.add(new int[]{sx * i, sz * 3});
            }
            all.add(along.toArray(new int[0][]));
        }
        ring(all, 6.5, 8);
        ring(all, 15.5, 16);
        return Collections.unmodifiableList(all);
    }

    /** Кольцо, разрезанное на равные доли. */
    private static void ring(List<int[][]> all, double radius, int parts) {
        List<List<int[]>> cut = new ArrayList<>();
        for (int i = 0; i < parts; i++) {
            cut.add(new ArrayList<>());
        }
        int edge = (int) radius + 1;
        for (int x = -edge; x <= edge; x++) {
            for (int z = -edge; z <= edge; z++) {
                if (Math.abs(Math.sqrt(x * x + z * z) - radius) < 0.5) {
                    double turn = (Math.atan2(z, x) + Math.PI) / (2.0 * Math.PI);
                    cut.get(Math.min(parts - 1, (int) (turn * parts))).add(new int[]{x, z});
                }
            }
        }
        for (List<int[]> part : cut) {
            all.add(part.toArray(new int[0][]));
        }
    }

    private static final int SPAN = 17;
    private static final byte[][] VEIN_MAP = map();

    private static byte[][] map() {
        byte[][] map = new byte[SPAN * 2 + 1][SPAN * 2 + 1];
        for (byte[] row : map) {
            java.util.Arrays.fill(row, (byte) -1);
        }
        for (int i = 0; i < VEINS.size(); i++) {
            for (int[] at : VEINS.get(i)) {
                map[at[0] + SPAN][at[1] + SPAN] = (byte) i;
            }
        }
        return map;
    }

    /** Номер куска жилы в этой клетке пола или −1. */
    public static int veinAt(int x, int z) {
        return Math.abs(x) > SPAN || Math.abs(z) > SPAN ? -1 : VEIN_MAP[x + SPAN][z + SPAN];
    }

    // ================= винтовой спуск =================

    /** Ступеней по полблока на оборот: восемь блоков, под ними проходят в рост. */
    static final int STEPS = 16;
    private static final int WALL_OFF = 4;
    /** Оборот начинается сразу за дверью в преддверие. */
    private static final double START = Math.toRadians(-68.0);
    private static final int HEADROOM = 6;

    /** Номер ступени 0..15 для клетки кольца. */
    static int step(int x, int dz) {
        double turn = Math.atan2(dz, x) - START;
        turn -= Math.floor(turn / (2.0 * Math.PI)) * 2.0 * Math.PI;
        return Math.min(STEPS - 1, (int) (turn / (2.0 * Math.PI) * STEPS));
    }

    /** На сколько полублоков верхняя ступень этой клетки ниже площадки. */
    static int belowLanding(int x, int dz, int exit) {
        return Math.floorMod(exit * 2 - 1 - step(x, dz), STEPS);
    }

    /** Можно ли сделать дверь наверху с этой стороны: под ней должна быть площадка. */
    public static boolean canExit(int sideX, int sideZ, int exit) {
        for (int along = -1; along <= 1; along++) {
            for (int out = 2; out <= 3; out++) {
                int x = sideX != 0 ? sideX * out : along;
                int dz = sideX != 0 ? along : sideZ * out;
                if (belowLanding(x, dz, exit) <= HEADROOM) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Спуск: от пола преддверия до площадки у выхода.
     *
     * @param dz   от оси спуска
     * @param exit высота плит площадки наверху
     */
    public static Cell shaft(int x, int y, int dz, int exit, int sideX, int sideZ) {
        int off = Math.max(Math.abs(x), Math.abs(dz));
        if (off > WALL_OFF || y < BOTTOM || y > exit + 5) {
            return null;
        }
        if (off == WALL_OFF) {
            if (dz == -WALL_OFF && Math.abs(x) <= 1 && y >= 1 && y <= 3) {
                return Cell.AIR;   // дверь в преддверие
            }
            boolean door = y > exit && y <= exit + 3 && (sideX != 0
                    ? x == sideX * WALL_OFF && Math.abs(dz) <= 1
                    : dz == sideZ * WALL_OFF && Math.abs(x) <= 1);
            return door ? Cell.AIR : Cell.BRICK;
        }
        if (y <= 0 || y == exit + 5) {
            return y == 0 ? Cell.TILE : Cell.BRICK;
        }
        if (off <= 1) {   // столб, на котором держится лестница
            boolean face = x == 0 || dz == 0;
            return y > exit + 1 ? Cell.AIR
                    : y == exit + 1 ? off == 0 ? Cell.LAMP : Cell.AIR
                    : off == 1 && face && Math.floorMod(y, 8) == 3 ? Cell.LAMP
                    : off == 1 && !face ? Cell.PILLAR : Cell.BRICK;
        }
        if (y > exit) {
            return Cell.AIR;
        }
        if (y == exit && belowLanding(x, dz, exit) > HEADROOM) {
            return Cell.TILE;
        }
        // Чётный полублок — плита снизу клетки, нечётный — клетка целиком.
        int step = step(x, dz);
        int low = (y - 1) * 2;
        if (Math.floorMod(low - step, STEPS) == 0) {
            return Cell.STEP;
        }
        return Math.floorMod(low + 1 - step, STEPS) == 0 ? Cell.TILE : Cell.AIR;
    }
}
