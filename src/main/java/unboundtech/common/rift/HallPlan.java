package unboundtech.common.rift;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.util.EnumFacing;
import unboundtech.common.rift.RiftPlan.Cell;

/**
 * Ярусы 1 и 2 большого Разлома (`docs/design/rift_halls.md`). Комнаты стоят сеткой
 * 9×9 по обе стороны от лестницы; какая где и куда ведут двери, решает зерно Разлома.
 * Координаты те же, что у {@link RiftPlan}: ноль в центре арены, y = 0 — плиты пола.
 */
public final class HallPlan {

    /** Дальше этого от оси комнат нет. */
    static final int REACH = 34;
    static final int SOUTH = 51;
    private static final int NORTH = 22;
    private static final int TOP = 17;

    /** Пол верхнего яруса; на этой высоте лестница проходит мимо восточной стены. */
    static final int UPPER = 10;
    /** Затвор: где стоит и сколько в нём рядов. */
    static final int SHUTTER_Z = 24;
    static final int SHUTTER_TOP = 4;
    /** Середина зала стража. */
    static final int GUARD_Z = 27;
    private static final int HEIGHT = 5;
    private static final int CELL = 9;
    private static final int COLUMNS = 3;
    private static final int ROWS = 3;

    public enum Room {
        VESTIBULE, GUARD, STORE, DRAFTING, FOUNDRY, BARRACKS, PUMP, COLLAPSE, TRAP,
        WORKSHOP, GENERATOR, ARCHIVE, SWITCHES, DEAD_GENERATOR, MACHINES,
        /** Есть только во второй раскладке. */
        LIBRARY, LABORATORY, GREENHOUSE, CAGE, REACTOR
    }

    /** Вещь, которой мало знать своё место: ещё сторона, номер или имя. */
    public static final class Piece {
        public final Cell cell;
        public final EnumFacing side;
        /** Знак рубильника или схемы, состояние генератора. */
        public final int index;
        /** Машина IC2 или таблица добычи. */
        public final String name;
        public final int x;
        public final int y;
        public final int z;

        private Piece(Cell cell, int x, int y, int z, EnumFacing side, int index, String name) {
            this.cell = cell;
            this.x = x;
            this.y = y;
            this.z = z;
            this.side = side;
            this.index = index;
            this.name = name;
        }
    }

    public enum Dweller { SERVITOR, GUARD, TURRET, ARTISAN, SPIRIT }

    public static final class Spawn {
        final Dweller who;
        final int x;
        final int y;
        final int z;
        final EnumFacing side;

        private Spawn(Dweller who, int x, int y, int z, EnumFacing side) {
            this.who = who;
            this.x = x;
            this.y = y;
            this.z = z;
            this.side = side;
        }
    }

    /** Комната: место в сетке, пол и двери. Зал стража в сетку не входит. */
    static final class Place {
        final int column;
        final int row;
        final int floor;
        Room room;
        final Map<EnumFacing, Place> doors = new EnumMap<>(EnumFacing.class);

        Place(int column, int row, int floor) {
            this.column = column;
            this.row = row;
            this.floor = floor;
        }

        int x() {
            return Integer.signum(this.column) * (11 + CELL * (Math.abs(this.column) - 1));
        }

        int z() {
            return 28 + CELL * this.row;
        }

        /** Стена без двери; лучше та, что напротив двери. */
        EnumFacing back() {
            for (EnumFacing door : this.doors.keySet()) {
                if (!this.doors.containsKey(door.getOpposite())) {
                    return door.getOpposite();
                }
            }
            for (EnumFacing side : EnumFacing.HORIZONTALS) {
                if (!this.doors.containsKey(side)) {
                    return side;
                }
            }
            return EnumFacing.NORTH;
        }
    }

    /** Знаки схемы после четырёх рубильников: провод, генератор, затвор. */
    public static final int WIRE = 4;
    public static final int SOURCE = 5;
    public static final int SEAL = 6;

    /** Сколько видов растений в оранжерее. */
    static final int PLANTS = 5;

    private static final int WIDE = REACH * 2 + 1;
    private static final int LONG = SOUTH - NORTH + 1;
    private static final int TALL = TOP - RiftPlan.BOTTOM + 1;
    private static final Cell[] CELLS = Cell.values();

    private final byte[] cells = new byte[WIDE * LONG * TALL];
    private final Map<Integer, Piece> pieces = new HashMap<>();
    private final List<Spawn> spawns = new ArrayList<>();
    final List<Place> places = new ArrayList<>();
    /** В каком порядке опускать рубильники. */
    private final int[] order = {0, 1, 2, 3};
    private final RiftKind kind;
    private final Random random;
    /** Номер раскладки: у старых Разломов нулевая, и она не меняется. */
    private final int version;
    /** Комнаты, которым не хватило места наверху; одна-две попадают вниз. */
    private final List<Room> spare = new ArrayList<>();

    HallPlan(long seed, RiftKind kind, int version) {
        this.kind = kind;
        this.version = version;
        this.random = new Random(seed * 6364136223846793005L + 1442695040888963407L);
        for (int i = 3; i > 0; i--) {
            int j = this.random.nextInt(i + 1);
            int swap = this.order[i];
            this.order[i] = this.order[j];
            this.order[j] = swap;
        }
        this.upper();
        this.lower();
        this.antechamber();
        for (Place place : this.places) {
            this.shell(place);
        }
        for (Place place : this.places) {
            this.doors(place);
        }
        this.landing();
        for (Place place : this.places) {
            this.furnish(place);
        }
    }

    // ================= что где стоит =================

    private static int key(int x, int y, int z) {
        return x < -REACH || x > REACH || y < RiftPlan.BOTTOM || y > TOP || z < NORTH || z > SOUTH ? -1
                : ((x + REACH) * LONG + z - NORTH) * TALL + y - RiftPlan.BOTTOM;
    }

    /** Клетка ярусов или {@code null}, если их тут нет. */
    @Nullable
    public Cell at(int x, int y, int z) {
        int key = key(x, y, z);
        return key < 0 || this.cells[key] == 0 ? null : CELLS[this.cells[key] - 1];
    }

    @Nullable
    public Piece piece(int x, int y, int z) {
        return this.pieces.get(key(x, y, z));
    }

    public Iterable<Piece> pieces() {
        return this.pieces.values();
    }

    public List<Spawn> spawns() {
        return Collections.unmodifiableList(this.spawns);
    }

    /** Знак рубильника, который опускают в свою очередь. */
    public int turn(int step) {
        return this.order[step];
    }

    private void set(int x, int y, int z, Cell cell) {
        int key = key(x, y, z);
        this.cells[key] = (byte) (cell.ordinal() + 1);
        this.pieces.remove(key);
    }

    private void set(int x, int y, int z, Cell cell, EnumFacing side, int index, String name) {
        this.set(x, y, z, cell);
        this.pieces.put(key(x, y, z), new Piece(cell, x, y, z, side, index, name));
    }

    // ================= раскладка =================

    private static boolean adjacent(Place a, Place b) {
        return a.floor == b.floor && (a.row == b.row && a.column * b.column > 0
                && Math.abs(a.column - b.column) == 1
                || a.column == b.column && Math.abs(a.row - b.row) == 1);
    }

    private static void join(Place a, Place b) {
        EnumFacing side = a.row != b.row ? b.row > a.row ? EnumFacing.SOUTH : EnumFacing.NORTH
                : b.x() > a.x() ? EnumFacing.EAST : EnumFacing.WEST;
        a.doors.put(side, b);
        b.doors.put(side.getOpposite(), a);
    }

    private Place add(int column, int row, int floor, @Nullable Room room) {
        Place place = new Place(column, row, floor);
        place.room = room;
        this.places.add(place);
        return place;
    }

    /** Верхний ярус растёт от лестницы случайным деревом, зал стража соединяет крылья. */
    private void upper() {
        Place first = this.add(1, 1, UPPER, Room.VESTIBULE);
        Place guard = new Place(0, 0, UPPER);
        guard.room = Room.GUARD;
        Place east = this.add(1, 0, UPPER, null);
        Place west = this.add(-1, 0, UPPER, null);
        join(first, east);
        join(east, guard);
        join(guard, west);
        first.doors.put(EnumFacing.WEST, first);   // за этой дверью лестница
        List<Place> grown = new ArrayList<>(Arrays.asList(first, east, west));
        for (int i = 0; i < 5; i++) {
            List<Place[]> frontier = new ArrayList<>();
            // Крылья растут по очереди: иначе за стражем могло бы ничего не оказаться.
            int wing = i % 2 == 0 ? -1 : 1;
            for (Place from : grown) {
                if (from.doors.size() < 3 && Integer.signum(from.column) == wing) {
                    for (int side = 0; side < 4; side++) {
                        EnumFacing to = EnumFacing.byHorizontalIndex(side);
                        int column = from.column + to.getXOffset();
                        int row = from.row + to.getZOffset();
                        if (row >= 0 && row < ROWS && Math.abs(column) <= COLUMNS && column != 0
                                && this.find(column, row, UPPER) == null) {
                            frontier.add(new Place[]{from, new Place(column, row, UPPER)});
                        }
                    }
                }
            }
            Place[] next = frontier.get(this.random.nextInt(frontier.size()));
            this.places.add(next[1]);
            grown.add(next[1]);
            join(next[0], next[1]);
        }
        this.assign(grown);
        this.places.add(guard);
        this.loops(grown);
    }

    @Nullable
    private Place find(int column, int row, int floor) {
        for (Place place : this.places) {
            if (place.column == column && place.row == row && place.floor == floor) {
                return place;
            }
        }
        return null;
    }

    private void assign(List<Place> grown) {
        List<Room> rooms = new ArrayList<>(Arrays.asList(Room.STORE, Room.DRAFTING, Room.FOUNDRY,
                Room.BARRACKS, Room.PUMP, Room.TRAP));
        if (this.version > 0) {
            rooms.remove(Room.DRAFTING);   // без схемы затвор не открыть, её вернём ниже
            rooms.addAll(Arrays.asList(Room.LIBRARY, Room.LABORATORY, Room.GREENHOUSE,
                    Room.CAGE, Room.REACTOR));
            Collections.shuffle(rooms, this.random);
            while (rooms.size() > 5) {
                this.spare.add(rooms.remove(rooms.size() - 1));
            }
            rooms.add(Room.DRAFTING);
        }
        Collections.shuffle(rooms, this.random);
        List<Place> free = new ArrayList<>(grown);
        free.removeIf(place -> place.room != null);
        Collections.shuffle(free, this.random);
        for (Place place : free) {   // завал бывает только в тупике
            if (place.doors.size() == 1) {
                place.room = Room.COLLAPSE;
                break;
            }
        }
        for (Place place : free) {
            if (place.room == null) {
                place.room = rooms.isEmpty() ? this.spare.remove(0) : rooms.remove(rooms.size() - 1);
            }
        }
    }

    /** Кое-где вторая дверь, чтобы ярус не был чистым деревом. */
    private void loops(List<Place> grown) {
        for (Place a : grown) {
            for (Place b : grown) {
                if (a != b && adjacent(a, b) && !a.doors.containsValue(b) && a.doors.size() < 3
                        && b.doors.size() < 3 && a.room != Room.COLLAPSE && b.room != Room.COLLAPSE
                        && this.random.nextInt(4) == 0) {
                    join(a, b);
                }
            }
        }
    }

    /** Нижний ярус всегда из шести комнат, меняются стороны и повороты. */
    private void lower() {
        int side = this.random.nextBoolean() ? 1 : -1;
        this.wing(side, Room.WORKSHOP, Room.GENERATOR, Room.ARCHIVE);
        this.wing(-side, Room.SWITCHES, Room.MACHINES, Room.DEAD_GENERATOR);
    }

    private void wing(int side, Room near, Room far, Room last) {
        Place first = this.add(side, 0, 0, near);
        Place second = this.add(side * 2, 0, 0, far);
        first.doors.put(side > 0 ? EnumFacing.WEST : EnumFacing.EAST, first);   // к преддверию
        join(first, second);
        boolean corner = this.random.nextBoolean();
        join(corner ? first : second, this.add(corner ? side : side * 2, 1, 0, last));
        if (this.version > 0 && this.random.nextInt(5) < 3) {   // свободный угол крыла
            join(corner ? second : first, this.add(corner ? side * 2 : side, 1, 0, this.spare.remove(0)));
        }
    }

    // ================= стены и двери =================

    private void shell(Place place) {
        if (place.room == Room.GUARD) {
            this.box(-6, 6, NORTH, 32, UPPER, HEIGHT + 1);
        } else {
            this.box(place.x() - 4, place.x() + 4, place.z() - 4, place.z() + 4, place.floor, HEIGHT);
        }
    }

    private void box(int x0, int x1, int z0, int z1, int floor, int height) {
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = floor - 1; y <= floor + height + 1; y++) {
                    this.set(x, y, z, wall || y < floor || y > floor + height ? Cell.BRICK
                            : y == floor ? Cell.TILE : Cell.AIR);
                }
            }
        }
    }

    private void doors(Place place) {
        for (EnumFacing side : place.doors.keySet()) {
            int x = place.room == Room.GUARD ? side.getXOffset() * 6 : place.x() + side.getXOffset() * 4;
            int z = place.room == Room.GUARD ? 28 : place.z() + side.getZOffset() * 4;
            for (int along = -1; along <= 1; along++) {
                int wx = x + (side.getXOffset() == 0 ? along : 0);
                int wz = z + (side.getZOffset() == 0 ? along : 0);
                this.set(wx, place.floor, wz, along == 0 && place.floor == 0 ? Cell.VEIN : Cell.TILE);
                for (int y = 1; y <= 3; y++) {
                    this.set(wx, place.floor + y, wz, Cell.AIR);
                }
            }
        }
    }

    /** Выход с лестницы на верхний ярус. */
    private void landing() {
        int axis = RiftPlan.SHAFT_Z;
        for (int x = 4; x <= 6; x++) {
            for (int z = axis - 2; z <= axis + 2; z++) {
                boolean wall = Math.abs(z - axis) == 2;
                for (int y = UPPER - 1; y <= UPPER + 4; y++) {
                    if (x > 4 || !wall && y >= UPPER && y <= UPPER + 4) {
                        this.set(x, y, z, x == 4 && y == UPPER + 4 && z == axis ? Cell.LAMP
                                : wall || y < UPPER || y > UPPER + 3 ? Cell.BRICK
                                : y == UPPER ? Cell.TILE : Cell.AIR);
                    }
                }
            }
        }
    }

    /** Преддверие получает двери в оба крыла и затвор перед ареной. */
    private void antechamber() {
        for (int side = -1; side <= 1; side += 2) {
            for (int z = 27; z <= 29; z++) {
                this.set(side * 6, 0, z, z == 28 ? Cell.VEIN : Cell.TILE);
                for (int y = 1; y <= 3; y++) {
                    this.set(side * 6, y, z, Cell.AIR);
                }
            }
            this.set(side * 4, 1, RiftPlan.CHEST_Z, Cell.AIR);   // сундуки мешали бы проходу
            this.set(side * 4, 1, 25, side < 0 ? Cell.CHEST : Cell.STORE);
        }
        for (int x = -5; x <= 5; x++) {   // жила от щитов к затвору
            this.set(x, 0, 28, Cell.VEIN);
        }
        for (int z = 25; z <= 27; z++) {
            this.set(0, 0, z, Cell.VEIN);
        }
        for (int x = -2; x <= 2; x++) {
            for (int y = 1; y <= SHUTTER_TOP; y++) {
                this.set(x, y, SHUTTER_Z, Cell.SHUTTER);
            }
        }
    }

    // ================= обстановка =================

    /** Комната изнутри: a вдоль задней стены слева направо, b от двери к этой стене. */
    private final class Frame {
        final Place place;
        final EnumFacing back;
        final EnumFacing right;

        Frame(Place place) {
            this.place = place;
            this.back = place.back();
            this.right = this.back.rotateY();
        }

        int x(int a, int b) {
            return this.place.x() + this.right.getXOffset() * a + this.back.getXOffset() * b;
        }

        int z(int a, int b) {
            return this.place.z() + this.right.getZOffset() * a + this.back.getZOffset() * b;
        }

        /** Стоит ли клетка на проходе: две клетки перед каждой дверью свободны. */
        boolean lane(int a, int b) {
            for (EnumFacing door : this.place.doors.keySet()) {
                int across = door == this.back ? b : door == this.back.getOpposite() ? -b
                        : door == this.right ? a : -a;
                int along = door.getAxis() == this.back.getAxis() ? a : b;
                if (across >= 2 && Math.abs(along) <= 1) {
                    return true;
                }
            }
            return false;
        }

        /** Пол проходу не мешает, поэтому его менять можно везде. */
        void put(int a, int b, int y, Cell cell) {
            if (y == 0 || !this.lane(a, b)) {
                HallPlan.this.set(this.x(a, b), this.place.floor + y, this.z(a, b), cell);
            }
        }

        void put(int a, int b, int y, Cell cell, EnumFacing side, int index, String name) {
            if (y == 0 || !this.lane(a, b)) {
                HallPlan.this.set(this.x(a, b), this.place.floor + y, this.z(a, b), cell, side, index, name);
            }
        }

        /** Лицом к входящему. */
        void facing(int a, int b, int y, Cell cell, String name) {
            this.put(a, b, y, cell, this.back.getOpposite(), 0, name);
        }

        void column(int a, int b, Cell cell) {
            for (int y = 1; y <= HEIGHT; y++) {
                this.put(a, b, y, cell == Cell.PILLAR && y == 3 ? Cell.LAMP : cell);
            }
        }

        void corners() {
            for (int a = -3; a <= 3; a += 6) {
                for (int b = -3; b <= 3; b += 6) {
                    this.column(a, b, Cell.PILLAR);
                }
            }
        }

        void dweller(Dweller who, int a, int b, EnumFacing side) {
            HallPlan.this.spawns.add(new Spawn(who, this.x(a, b), this.place.floor + 1, this.z(a, b), side));
        }

        /** Жила от середины комнаты к каждой её двери. */
        void power() {
            for (EnumFacing door : this.place.doors.keySet()) {
                for (int i = 0; i <= 3; i++) {
                    HallPlan.this.set(this.place.x() + door.getXOffset() * i, this.place.floor,
                            this.place.z() + door.getZOffset() * i, Cell.VEIN);
                }
            }
        }

        /** Чужой блок: какой именно, решает строитель, номер выбирает вид. */
        void item(int a, int b, int y, Cell cell, int index) {
            this.put(a, b, y, cell, this.back.getOpposite(), index, null);
        }

        void racks(int height) {
            for (int side = -3; side <= 3; side += 6) {
                for (int b = -2; b <= 2; b++) {
                    for (int y = 1; y <= height - (HallPlan.this.random.nextInt(3) == 0 ? 1 : 0); y++) {
                        this.put(side, b, y, Cell.RACK);
                    }
                }
            }
        }
    }

    private void furnish(Place place) {
        if (place.room == Room.GUARD) {
            this.guardHall();
            return;
        }
        Frame at = new Frame(place);
        if (place.floor == 0) {
            at.power();
        }
        if (place.room != Room.COLLAPSE && place.room != Room.DRAFTING) {
            at.corners();
        }
        switch (place.room) {
            case VESTIBULE:
                at.put(0, 4, 3, Cell.EMBLEM);
                at.put(-2, 3, 1, Cell.RACK);
                at.put(2, 3, 1, Cell.RACK);
                at.put(2, 3, 2, Cell.RACK);
                break;
            case STORE:
                at.racks(3);
                for (int a = -2; a <= 2; a++) {
                    if (a != 0) {
                        at.put(a, 3, 1, Cell.RACK);
                        at.put(a, 3, 2, Cell.RACK);
                    }
                }
                at.facing(0, 3, 1, Cell.CHEST, "rift_tier");
                at.facing(-1, 0, 1, Cell.MACHINE, "sorting_machine");
                break;
            case DRAFTING:
                this.drafting(at);
                break;
            case FOUNDRY:
                at.facing(-1, 3, 1, Cell.MACHINE, "blast_furnace");
                at.facing(1, 3, 1, Cell.MACHINE, "induction_furnace");
                at.dweller(Dweller.ARTISAN, -1, 2, at.back);
                at.column(-2, 3, Cell.DUCT);
                at.column(2, 3, Cell.DUCT);
                at.facing(0, 3, 1, Cell.CHEST, "rift_tier");
                for (int b = -2; b <= 2; b++) {
                    at.put(-3, b, 1, Cell.SCRAP);
                    if (b > 0) {
                        at.put(-3, b, 2, Cell.SCRAP);
                        at.put(-2, b, 1, Cell.SCRAP);
                    }
                }
                break;
            case BARRACKS:
                for (int side = -1; side <= 1; side += 2) {
                    for (int b = -2; b <= 2; b += 2) {
                        at.put(side * 3, b, 1, Cell.PILLAR);
                        at.put(side * 3, b, 2, Cell.PILLAR);
                    }
                }
                at.facing(0, 2, 1, Cell.MACHINE, "chargepad_batbox");
                at.dweller(Dweller.SERVITOR, -2, 1, at.back.getOpposite());
                at.dweller(Dweller.SERVITOR, 2, 1, at.back.getOpposite());
                at.dweller(Dweller.SERVITOR, 1, -1, at.back.getOpposite());
                break;
            case PUMP:
                at.facing(-1, 3, 1, Cell.MACHINE, "pump");
                at.facing(1, 3, 1, Cell.MACHINE, "bronze_tank");
                at.facing(1, 3, 2, Cell.MACHINE, "bronze_tank");
                at.column(-2, 3, Cell.DUCT);
                at.column(2, 3, Cell.DUCT);
                at.column(-3, 2, Cell.DUCT);
                at.column(3, 2, Cell.DUCT);
                at.put(0, 4, 1, Cell.VENT, at.back.getOpposite(), 0, null);
                at.dweller(Dweller.SERVITOR, 0, -1, at.back.getOpposite());
                at.dweller(Dweller.ARTISAN, -1, 2, at.back);
                break;
            case COLLAPSE:
                this.collapse(at);
                break;
            case TRAP:
                at.facing(0, 3, 1, Cell.CHEST, "rift_tier");
                for (int a = -1; a <= 1; a++) {
                    at.put(a, 1, 0, Cell.STRIPES);
                    at.put(a, 1, HEIGHT + 1, Cell.PRESS);
                }
                at.put(-4, 2, 1, Cell.VENT, at.right, 0, null);
                at.put(4, 2, 1, Cell.VENT, at.right.getOpposite(), 0, null);
                at.put(-2, 3, 1, Cell.SCRAP);
                at.put(2, 3, 1, Cell.SCRAP);
                break;
            case LIBRARY:
                this.library(at);
                break;
            case LABORATORY:
                this.laboratory(at);
                break;
            case GREENHOUSE:
                this.greenhouse(at);
                break;
            case CAGE:
                this.cage(at);
                break;
            case REACTOR:
                this.reactor(at);
                break;
            case WORKSHOP:
                this.machines(at, 3);
                at.dweller(Dweller.ARTISAN, -2, 2, at.back);
                at.dweller(Dweller.ARTISAN, 1, 2, at.back);
                at.facing(0, 3, 1, Cell.CHEST, "rift_" + this.kind.key);
                for (int b = -2; b <= 2; b++) {
                    at.put(2, b, 0, Cell.BELT, at.back.getOpposite(), 0, null);
                }
                break;
            case MACHINES:
                this.machines(at, 2);
                at.facing(0, 3, 1, Cell.CHEST, "rift_workshop");
                at.racks(2);
                at.dweller(Dweller.TURRET, 2, 2, at.back.getOpposite());
                break;
            case GENERATOR:
            case DEAD_GENERATOR:
                this.generator(at, place.room == Room.GENERATOR ? 0 : 1);
                break;
            case SWITCHES:
                this.switches(at);
                break;
            case ARCHIVE:
                at.put(0, 3, 1, Cell.LOCKER, at.back.getOpposite(), 0, null);
                for (int a = -2; a <= 2; a++) {
                    for (int y = 1; y <= 3; y++) {
                        if (a != 0) {
                            at.put(a, 3, y, Math.abs(a) == 1 ? Cell.PILLAR : Cell.RACK);
                        } else if (y > 1) {
                            at.put(a, 3, y, y == 3 ? Cell.LAMP : Cell.PILLAR);
                        }
                    }
                }
                at.racks(3);
                at.dweller(Dweller.TURRET, 0, 1, at.back.getOpposite());
                break;
            default:
        }
    }

    /** На задней стене слева направо: генератор, четыре знака по порядку, затвор. */
    private void drafting(Frame at) {
        for (int i = 0; i < 4; i++) {
            at.put(i * 2 - 3, 4, 2, Cell.SCHEME, at.back.getOpposite(), this.order[i], null);
            if (i < 3) {
                at.put(i * 2 - 2, 4, 2, Cell.SCHEME, at.back.getOpposite(), WIRE, null);
            }
        }
        at.put(-3, 4, 3, Cell.SCHEME, at.back.getOpposite(), SOURCE, null);
        at.put(3, 4, 3, Cell.SCHEME, at.back.getOpposite(), SEAL, null);
        at.put(-1, 4, 4, Cell.LAMP);
        at.put(1, 4, 4, Cell.LAMP);
        at.column(-3, -3, Cell.PILLAR);
        at.column(3, -3, Cell.PILLAR);
        for (int side = -1; side <= 1; side += 2) {
            at.put(side * 2, 0, 1, Cell.TABLE, at.back, 0, null);
            at.put(side * 2, 1, 1, Cell.TABLE, at.back, 0, null);
            at.put(side * 3, -2, 1, Cell.RACK);
            at.put(side * 3, -2, 2, Cell.RACK);
        }
    }

    /** Шкафы вдоль трёх стен и два стола посередине. */
    private void library(Frame at) {
        for (int side = -1; side <= 1; side += 2) {
            for (int b = -2; b <= 2; b++) {
                for (int y = 1; y <= 3; y++) {
                    if (y < 3 || this.random.nextInt(4) > 0) {
                        at.item(side * 3, b, y, Cell.BOOKS, 0);
                    }
                }
            }
            for (int y = 1; y <= 3; y++) {
                at.item(side * 2, 3, y, Cell.BOOKS, 0);
                at.item(side, 3, y, y == 2 ? Cell.RACK : Cell.BOOKS, 0);
            }
            at.put(side, 0, 1, Cell.TABLE, at.back, 0, null);
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_library");
        at.put(0, 4, 3, Cell.LAMP);
    }

    /** Столы с банками, у дальней стены сундук. */
    private void laboratory(Frame at) {
        for (int side = -1; side <= 1; side += 2) {
            for (int b = -1; b <= 1; b++) {
                at.put(side * 3, b, 1, Cell.TABLE, side > 0 ? at.right.getOpposite() : at.right, 0, null);
                if (this.random.nextInt(4) > 0) {
                    at.item(side * 3, b, 2, Cell.JAR, 0);
                }
            }
            at.put(side * 2, 3, 1, Cell.TABLE, at.back.getOpposite(), 0, null);
            at.item(side * 2, 3, 2, Cell.JAR, 0);
            at.column(side, 3, Cell.DUCT);
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_laboratory");
        at.dweller(Dweller.SERVITOR, -1, 1, at.back.getOpposite());
        at.dweller(Dweller.SERVITOR, 1, 1, at.back.getOpposite());
    }

    /** Клумбы вдоль стен. За растениями давно никто не ухаживает. */
    private void greenhouse(Frame at) {
        for (int side = -1; side <= 1; side += 2) {
            for (int b = -2; b <= 2; b++) {
                at.item(side * 3, b, 1, Cell.SOIL, 0);
                if (this.random.nextInt(5) > 0) {
                    at.item(side * 3, b, 2, Cell.PLANT, this.random.nextInt(PLANTS));
                }
            }
            for (int a = 1; a <= 2; a++) {
                at.item(side * a, 3, 1, Cell.SOIL, 0);
                at.item(side * a, 3, 2, Cell.PLANT, this.random.nextInt(PLANTS));
            }
            at.put(side * 2, 1, HEIGHT + 1, Cell.LAMP);
            at.put(side * 2, -1, HEIGHT + 1, Cell.LAMP);
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_greenhouse");
    }

    /** Дух в клетке посреди комнаты: Механисты его изучали и забыли выпустить. */
    private void cage(Frame at) {
        for (int a = -1; a <= 1; a++) {
            for (int b = -1; b <= 1; b++) {
                at.put(a, b, 0, Cell.STRIPES);
                at.put(a, b, 4, Cell.PILLAR);
                for (int y = 1; y <= 3 && (a != 0 || b != 0); y++) {
                    at.item(a, b, y, Cell.BARS, 0);
                }
            }
        }
        for (int side = -1; side <= 1; side += 2) {
            at.column(side * 2, 3, Cell.DUCT);
            at.put(side * 3, 1, 1, Cell.TABLE, side > 0 ? at.right.getOpposite() : at.right, 0, null);
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_tier");
        at.dweller(Dweller.SPIRIT, 0, 0, at.back.getOpposite());
    }

    /** Реактор с треснувшим кожухом: у сундука рядом с ним без костюма долго не простоять. */
    private void reactor(Frame at) {
        at.facing(-1, 3, 1, Cell.MACHINE, "nuclear_reactor");
        at.facing(-2, 3, 1, Cell.MACHINE, "reactor_chamber");
        at.facing(-1, 3, 2, Cell.MACHINE, "reactor_chamber");
        at.put(0, 4, 2, Cell.LEAK, at.back.getOpposite(), 0, null);
        at.column(2, 3, Cell.DUCT);
        at.column(3, 1, Cell.DUCT);
        at.column(-3, 1, Cell.DUCT);
        for (int a = -2; a <= 2; a++) {
            at.put(a, 1, 0, Cell.STRIPES);
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_reactor");
        at.put(1, 3, 1, Cell.SCRAP);
        at.put(3, -1, 1, Cell.SCRAP);
    }

    /** Осыпь растёт к дальней стене, сундук лежит под ней. */
    private void collapse(Frame at) {
        for (int a = -3; a <= 3; a++) {
            for (int b = -3; b <= 3; b++) {
                double height = (b + 1.6) * 0.95 - Math.abs(a) * 0.15 + this.random.nextDouble() * 1.4;
                for (int y = 1; y <= Math.min(HEIGHT, (int) height); y++) {
                    at.put(a, b, y, this.random.nextInt(3) == 0 ? Cell.SCRAP : Cell.BRICK);
                }
            }
        }
        at.facing(0, 3, 1, Cell.CHEST, "rift_tier");
        at.put(0, 2, 1, Cell.AIR);
        at.put(0, 3, 2, Cell.AIR);   // с кирпичом на крышке сундук не открыть
        at.column(-3, -3, Cell.PILLAR);
        at.column(3, -3, Cell.PILLAR);
    }

    static String[] machines(RiftKind kind) {
        switch (kind) {
            case CRYSTALS: return new String[]{"macerator", "centrifuge", "ore_washing_plant"};
            case WANDS: return new String[]{"metal_former", "block_cutter", "canner"};
            case FOUNDRY: return new String[]{"induction_furnace", "blast_furnace", "compressor"};
            case ARMORY: return new String[]{"metal_former", "compressor", "solid_canner"};
            default: return new String[]{"metal_former", "extractor", "electric_furnace"};
        }
    }

    private void machines(Frame at, int count) {
        String[] all = machines(this.kind);
        int[] spot = {-2, -1, 1};
        for (int i = 0; i < count; i++) {
            at.facing(spot[i], 3, 1, Cell.MACHINE, all[i]);
        }
    }

    private void generator(Frame at, int state) {
        at.put(0, 2, 1, Cell.GENERATOR, at.back.getOpposite(), state, null);
        at.put(0, 2, 2, Cell.PYLON_CAP);
        for (int side = -1; side <= 1; side += 2) {
            at.column(side * 2, 3, Cell.DUCT);
            at.put(side, 2, 1, Cell.PILLAR);
            at.put(side, 3, 1, Cell.PILLAR);
            at.put(side * 3, 0, 1, Cell.SCRAP);
        }
        at.put(0, 3, 1, Cell.PILLAR);
        at.put(0, 1, 0, Cell.VEIN);
    }

    private void switches(Frame at) {
        int[] spot = {-2, -1, 1, 2};
        List<Integer> glyphs = new ArrayList<>(Arrays.asList(0, 1, 2, 3));
        Collections.shuffle(glyphs, this.random);
        for (int i = 0; i < 4; i++) {
            at.put(spot[i], 4, 2, Cell.BREAKER, at.back.getOpposite(), glyphs.get(i), null);
            at.put(spot[i], 4, 1, Cell.PILLAR);
            at.put(spot[i], 4, 3, Cell.VEIN);
        }
        at.put(0, 4, 2, Cell.SCHEME, at.back.getOpposite(), SEAL, null);
        at.put(0, 4, 3, Cell.LAMP);
        for (int b = 1; b <= 3; b++) {
            at.put(0, b, 0, Cell.VEIN);
        }
        at.column(-3, 1, Cell.DUCT);
        at.column(3, 1, Cell.DUCT);
    }

    /** Четыре колонны: за ними прячутся от гарпуна. */
    private void guardHall() {
        for (int x = -3; x <= 3; x += 6) {
            for (int z = 25; z <= 29; z += 4) {
                for (int y = 1; y <= HEIGHT + 1; y++) {
                    this.set(x, UPPER + y, z, y == 3 ? Cell.LAMP : Cell.PILLAR);
                }
            }
        }
        for (int x = -2; x <= 2; x++) {
            for (int z = 25; z <= 29; z++) {
                if (Math.max(Math.abs(x), Math.abs(z - 27)) == 2) {
                    this.set(x, UPPER, z, Cell.VEIN);
                }
            }
        }
        this.set(0, UPPER + 4, NORTH, Cell.EMBLEM);
        this.set(-2, UPPER + 4, NORTH, Cell.LAMP);
        this.set(2, UPPER + 4, NORTH, Cell.LAMP);
        this.spawns.add(new Spawn(Dweller.GUARD, 0, UPPER + 1, GUARD_Z, EnumFacing.SOUTH));
    }
}
