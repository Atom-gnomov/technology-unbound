package unboundtech.common.rift;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.Test;
import unboundtech.common.rift.HallPlan.Piece;
import unboundtech.common.rift.HallPlan.Room;
import unboundtech.common.rift.RiftPlan.Cell;

/** Ярусы у любого Разлома проходимы, герметичны, а схема совпадает со щитом. */
public class HallPlanTest {

    private static final int SEEDS = 400;

    private static HallPlan plan(int seed) {
        return new HallPlan(seed * 7919L - 1000, RiftKind.byIndex(seed), seed % 3 == 0 ? 0 : Rift.LATEST);
    }

    private static Cell at(HallPlan plan, int x, int y, int z) {
        Cell cell = plan.at(x, y, z);
        return cell != null ? cell : RiftPlan.at(x, y, z);
    }

    private static boolean open(Cell cell) {
        return cell == Cell.AIR;
    }

    /** Куда можно дойти пешком, не ломая ничего; со ступенькой в один блок. */
    private static Set<Integer> walk(HallPlan plan, int x, int y, int z) {
        Set<Integer> seen = new HashSet<>();
        Deque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x, y, z});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (!seen.add(id(at[0], at[1], at[2]))) {
                continue;
            }
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                for (int rise = 1; rise >= -1; rise--) {
                    int nx = at[0] + step[0];
                    int ny = at[1] + rise;
                    int nz = at[2] + step[1];
                    Cell floor = at(plan, nx, ny - 1, nz);
                    if (open(at(plan, nx, ny, nz)) && open(at(plan, nx, ny + 1, nz))
                            && floor != null && !open(floor)
                            && (rise < 1 || open(at(plan, at[0], at[1] + 2, at[2])))) {
                        queue.add(new int[]{nx, ny, nz});
                    }
                }
            }
        }
        return seen;
    }

    private static int id(int x, int y, int z) {
        return ((x + 64) * 128 + z + 32) * 32 + y;
    }

    private static boolean beside(Set<Integer> seen, Piece piece) {
        for (int y = piece.y - 1; y <= piece.y + 1; y++) {
            int x = piece.x + piece.side.getXOffset();
            int z = piece.z + piece.side.getZOffset();
            if (seen.contains(id(x, y, z))) {
                return true;
            }
        }
        return false;
    }

    @Test
    public void everyRoomAndEveryUsefulBlockCanBeReached() {
        for (int seed = 0; seed < SEEDS; seed++) {
            HallPlan plan = plan(seed);
            Set<Integer> upper = walk(plan, 5, HallPlan.UPPER + 1, RiftPlan.SHAFT_Z);
            Set<Integer> lower = walk(plan, 0, 1, 30);
            for (HallPlan.Place place : plan.places) {
                Set<Integer> seen = place.floor == 0 ? lower : upper;
                boolean reached = false;
                int x = place.room == Room.GUARD ? 0 : place.x();
                int z = place.room == Room.GUARD ? 27 : place.z();
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        reached |= seen.contains(id(x + dx, place.floor + 1, z + dz));
                    }
                }
                assertTrue(place.room + " в " + seed, reached);
            }
            HallPlan.Place rubble = room(plan, Room.COLLAPSE);   // этот сундук надо откопать
            for (Piece piece : plan.pieces()) {
                boolean buried = piece.cell == Cell.CHEST && piece.y > HallPlan.UPPER
                        && Math.abs(piece.x - rubble.x()) < 4 && Math.abs(piece.z - rubble.z()) < 4;
                if (!buried && (piece.cell == Cell.CHEST || piece.cell == Cell.BREAKER
                        || piece.cell == Cell.GENERATOR || piece.cell == Cell.LOCKER)) {
                    assertTrue(piece.cell + " " + piece.x + " " + piece.z + " в " + seed,
                            beside(piece.y < HallPlan.UPPER ? lower : upper, piece));
                }
            }
        }
    }

    @Test
    public void lowerHallsAreSealedFromTheArenaByTheShutter() {
        for (int seed = 0; seed < SEEDS; seed++) {
            for (int step : walk(plan(seed), 0, 1, 30)) {
                assertTrue("на арену обошли затвор, " + seed, (step / 32) % 128 - 32 > 23);
            }
        }
    }

    @Test
    public void nothingIsOpenToTheRock() {
        for (int seed = 0; seed < 60; seed++) {
            HallPlan plan = plan(seed);
            for (int x = -HallPlan.REACH; x <= HallPlan.REACH; x++) {
                for (int z = 22; z <= HallPlan.SOUTH; z++) {
                    for (int y = 0; y <= 17; y++) {
                        if (plan.at(x, y, z) != Cell.AIR || Math.abs(x) <= 5 && Math.abs(z - 37) <= 4) {
                            continue;
                        }
                        for (int[] side : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
                                {0, 0, 1}, {0, 0, -1}}) {
                            int nx = x + side[0];
                            int nz = z + side[2];
                            boolean stairs = Math.abs(nx) <= 4 && Math.abs(nz - 37) <= 4;
                            assertTrue("дыра " + x + " " + y + " " + z + " в " + seed, stairs
                                    || at(plan, nx, y + side[1], nz) != null);
                        }
                    }
                }
            }
        }
    }

    @Test
    public void schemeShowsTheOrderTheSwitchboardWants() {
        for (int seed = 0; seed < SEEDS; seed++) {
            HallPlan plan = plan(seed);
            int breakers = 0;
            int seen = 0;
            int[] row = new int[4];
            for (Piece piece : plan.pieces()) {
                if (piece.cell == Cell.BREAKER) {
                    breakers++;
                    seen |= 1 << piece.index;
                } else if (piece.cell == Cell.SCHEME && piece.index < 4) {
                    // слева направо, если стоять лицом к стене
                    HallPlan.Place place = room(plan, Room.DRAFTING);
                    net.minecraft.util.EnumFacing right = piece.side.getOpposite().rotateY();
                    int along = (piece.x - place.x()) * right.getXOffset()
                            + (piece.z - place.z()) * right.getZOffset();
                    row[(along + 3) / 2] = piece.index;
                }
            }
            assertEquals(4, breakers);
            assertEquals(15, seen);
            for (int i = 0; i < 4; i++) {
                assertEquals("схема в " + seed, plan.turn(i), row[i]);
            }
        }
    }

    /** У каждого Мастерового впереди машина, а сам он стоит в полный рост на полу. */
    @Test
    public void artisansStandAtTheirMachines() {
        for (int seed = 0; seed < SEEDS; seed++) {
            HallPlan plan = plan(seed);
            int count = 0;
            for (HallPlan.Spawn spawn : plan.spawns()) {
                if (spawn.who != HallPlan.Dweller.ARTISAN) {
                    continue;
                }
                count++;
                assertEquals(Cell.AIR, at(plan, spawn.x, spawn.y, spawn.z));
                assertEquals(Cell.AIR, at(plan, spawn.x, spawn.y + 1, spawn.z));
                assertTrue(at(plan, spawn.x, spawn.y - 1, spawn.z) != Cell.AIR);
                assertEquals("машина в " + seed, Cell.MACHINE, at(plan, spawn.x + spawn.side.getXOffset(),
                        spawn.y, spawn.z + spawn.side.getZOffset()));
            }
            assertTrue("мастеровых " + count, count >= 2 && count <= 4 && (seed % 3 != 0 || count == 4));
        }
    }

    private static HallPlan.Place room(HallPlan plan, Room room) {
        for (HallPlan.Place place : plan.places) {
            if (place.room == room) {
                return place;
            }
        }
        return null;
    }

    @Test
    public void everyRoomIsThereOnceAndLayoutsDiffer() {
        Set<String> layouts = new HashSet<>();
        Map<Room, Integer> met = new EnumMap<>(Room.class);
        for (int seed = 0; seed < SEEDS; seed++) {
            HallPlan plan = plan(seed);
            Map<Room, Integer> count = new EnumMap<>(Room.class);
            StringBuilder layout = new StringBuilder();
            for (HallPlan.Place place : plan.places) {
                assertNotNull(place.room);
                count.merge(place.room, 1, Integer::sum);
                layout.append(place.room).append(place.column).append(place.row);
            }
            for (Room room : Room.values()) {
                int times = count.getOrDefault(room, 0);
                boolean always = room == Room.VESTIBULE || room == Room.GUARD || room == Room.DRAFTING
                        || room == Room.COLLAPSE || room.ordinal() >= Room.WORKSHOP.ordinal()
                        && room.ordinal() <= Room.MACHINES.ordinal();
                boolean fresh = room.ordinal() > Room.MACHINES.ordinal();
                assertTrue(room + " в " + seed, times <= 1 && (!always || times == 1)
                        && (seed % 3 != 0 || times == (fresh ? 0 : 1)));
                met.merge(room, times, Integer::sum);
            }
            layouts.add(layout.toString());
            assertEquals(1, plan.spawns().stream()
                    .filter(spawn -> spawn.who == HallPlan.Dweller.GUARD).count());
        }
        for (Room room : Room.values()) {
            assertTrue(room + " встретилась " + met.get(room), met.get(room) > SEEDS / 8);
        }
        assertTrue("раскладок " + layouts.size(), layouts.size() > SEEDS / 2);
    }

    /** Отпечаток нулевой раскладки: по ней стоят уже построенные Разломы. */
    private static final long OLD_PLAN = -3318881617165510994L;

    private static long print(HallPlan plan) {
        long hash = 7;
        for (int x = -HallPlan.REACH; x <= HallPlan.REACH; x++) {
            for (int z = 22; z <= HallPlan.SOUTH; z++) {
                for (int y = -1; y <= 17; y++) {
                    Cell cell = plan.at(x, y, z);
                    Piece piece = plan.piece(x, y, z);
                    hash = hash * 31 + (cell == null ? 0 : cell.name().hashCode())
                            + (piece == null ? 0 : piece.index * 7 + piece.side.ordinal());
                }
            }
        }
        return hash;
    }

    @Test
    public void sameSeedGivesSameHalls() {
        HallPlan first = plan(5);
        HallPlan second = plan(5);
        assertEquals("чертёж старых Разломов изменился", OLD_PLAN, print(plan(0)) ^ print(plan(3)) * 31L);
        for (int x = -HallPlan.REACH; x <= HallPlan.REACH; x++) {
            for (int z = 22; z <= HallPlan.SOUTH; z++) {
                for (int y = -1; y <= 17; y++) {
                    assertEquals(first.at(x, y, z), second.at(x, y, z));
                }
            }
        }
    }

    /** Лестница проходит мимо выхода на верхний ярус вровень с его полом. */
    @Test
    public void stairsMeetTheUpperLanding() {
        for (int exit = 40; exit < 60; exit++) {
            if (!RiftPlan.canExit(0, 1, exit)) {
                continue;
            }
            for (int along = -1; along <= 1; along++) {
                Cell step = RiftPlan.shaft(3, HallPlan.UPPER, along, exit, 0, 1);
                Cell under = RiftPlan.shaft(3, HallPlan.UPPER - 1, along, exit, 0, 1);
                assertTrue("ступень у двери: " + step + " над " + under,
                        step == Cell.TILE || step == Cell.STEP || step == Cell.AIR && under == Cell.TILE);
                assertEquals(Cell.AIR, RiftPlan.shaft(3, HallPlan.UPPER + 1, along, exit, 0, 1));
                assertEquals(Cell.AIR, RiftPlan.shaft(3, HallPlan.UPPER + 2, along, exit, 0, 1));
            }
        }
    }
}
