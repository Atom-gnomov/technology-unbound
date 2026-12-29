package unboundtech.common.rift;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import org.junit.Test;
import unboundtech.common.rift.RiftPlan.Cell;

public class RiftPlanTest {

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static Cell cell(int x, int y, int z, int exit, int[] side) {
        Cell shaft = RiftPlan.shaft(x, y, z - RiftPlan.SHAFT_Z, exit, side[0], side[1]);
        return shaft != null ? shaft : RiftPlan.at(x, y, z);
    }

    private static boolean open(Cell cell) {
        return cell == Cell.AIR;
    }

    /** Высота, на которой стоят в этой клетке (в полублоках), или −1. */
    private static int stand(int x, int y, int z, int exit, int[] side) {
        Cell here = cell(x, y, z, exit, side);
        if (here == Cell.STEP) {
            return open(cell(x, y + 1, z, exit, side)) && open(cell(x, y + 2, z, exit, side))
                    ? y * 2 + 1 : -1;
        }
        Cell under = cell(x, y - 1, z, exit, side);
        return open(here) && open(cell(x, y + 1, z, exit, side)) && under != null
                && !open(under) && under != Cell.STEP ? y * 2 : -1;
    }

    /** Идёт пешком, без прыжков: ступень не выше полублока, вниз не больше блока. */
    private static Map<String, Integer> walk(int x, int y, int z, int exit, int[] side) {
        Map<String, Integer> seen = new HashMap<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x, y, z});
        seen.put(x + "," + y + "," + z, stand(x, y, z, exit, side));
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            int from = stand(at[0], at[1], at[2], exit, side);
            for (int[] go : SIDES) {
                for (int up = 1; up >= -1; up--) {
                    int[] to = {at[0] + go[0], at[1] + up, at[2] + go[1]};
                    int level = stand(to[0], to[1], to[2], exit, side);
                    if (level >= 0 && level - from <= 1 && from - level <= 2
                            && seen.putIfAbsent(to[0] + "," + to[1] + "," + to[2], level) == null) {
                        queue.add(to);
                    }
                }
            }
        }
        return seen;
    }

    @Test
    public void playerWalksFromTheSurfaceToTheArenaAndBack() {
        for (int exit = 40; exit < 56; exit++) {
            int doors = 0;
            for (int[] side : SIDES) {
                if (!RiftPlan.canExit(side[0], side[1], exit)) {
                    continue;
                }
                doors++;
                String top = side[0] * 4 + "," + (exit + 1) + "," + (RiftPlan.SHAFT_Z + side[1] * 4);
                assertTrue("подъём " + exit, walk(0, 1, 16, exit, side).containsKey(top));
                assertTrue("спуск " + exit, walk(side[0] * 4, exit + 1,
                        RiftPlan.SHAFT_Z + side[1] * 4, exit, side).containsKey("0,1,16"));
            }
            assertTrue("выход с высоты " + exit, doors >= 1);
        }
        for (int[] side : SIDES) {   // подбирая высоту, выйти можно в любую сторону
            int fits = 0;
            for (int exit = 40; exit < 48; exit++) {
                fits += RiftPlan.canExit(side[0], side[1], exit) ? 1 : 0;
            }
            assertTrue(fits >= 3);
        }
    }

    /** Воздух внутри нигде не касается породы, иначе в арену потечёт лава. */
    @Test
    public void nothingInsideTouchesTheRock() {
        int exit = 62;
        int[] side = {1, 0};
        assertTrue(RiftPlan.canExit(1, 0, exit));
        for (int x = -24; x <= 24; x++) {
            for (int z = RiftPlan.NORTH - 2; z <= RiftPlan.SOUTH; z++) {
                for (int y = -2; y <= exit; y++) {
                    if (!open(cell(x, y, z, exit, side))) {
                        continue;
                    }
                    for (int[] go : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0},
                            {0, 0, 1}, {0, 0, -1}}) {
                        assertNotNull(x + "," + y + "," + z, cell(x + go[0], y + go[1],
                                z + go[2], exit, side));
                    }
                }
            }
        }
    }

    @Test
    public void vaultOpensOnlyThroughTheGate() {
        Map<String, Integer> seen = walk(0, 1, 16, 48, SIDES[0]);
        assertFalse(seen.containsKey("0,1,-26"));
        assertSame(Cell.GATE, RiftPlan.at(0, 1, RiftPlan.GATE_Z));
        assertSame(Cell.GATE, RiftPlan.at(1, 3, RiftPlan.GATE_Z - 1));
        assertSame(Cell.ARCHIVE, RiftPlan.at(0, 1, RiftPlan.ARCHIVE_Z));
        assertSame(Cell.AIR, RiftPlan.at(0, 1, -26));
    }

    @Test
    public void everythingTheFightNeedsIsInPlace() {
        assertSame(Cell.PEDESTAL, RiftPlan.at(0, 1, RiftPlan.PEDESTAL_Z));
        assertSame(Cell.CHEST, RiftPlan.at(RiftPlan.CHEST_X, 1, RiftPlan.CHEST_Z));
        for (int i = 0; i < ColossusRules.PYLONS; i++) {
            int[] at = RiftPlan.pylon(i);
            assertSame(Cell.PYLON_BASE, RiftPlan.at(at[0], 1, at[1]));
            assertSame(Cell.AIR, RiftPlan.at(at[0], RiftPlan.CORE_Y, at[1]));
            assertSame(Cell.PYLON_CAP, RiftPlan.at(at[0], 3, at[1]));
            int pillars = 0;
            for (int dx = -1; dx <= 1; dx += 2) {
                for (int dz = -1; dz <= 1; dz += 2) {
                    if (RiftPlan.at(at[0] + dx, 2, at[1] + dz) == Cell.PILLAR) {
                        pillars++;
                        // столбы стоят поперёк луча к центру, а не вдоль
                        assertEquals(0, dx * at[0] + dz * at[1]);
                    }
                }
            }
            assertEquals(2, pillars);
        }
        for (int y = 1; y <= 7; y++) {   // Колоссу хватает места встать
            assertSame(Cell.AIR, RiftPlan.at(1, y, 1));
        }
        for (int k = -1; k <= 1; k += 2) {
            assertSame(Cell.AIR, RiftPlan.at(k * RiftPlan.DOCK_X, 1, 0));
        }
    }

    @Test
    public void veinsLieInTheFloorAndReachEveryPylon() {
        int cells = 0;
        for (int[][] part : RiftPlan.VEINS) {
            assertTrue(part.length >= 3);
            for (int[] at : part) {
                cells++;
                assertSame(Cell.VEIN, RiftPlan.at(at[0], 0, at[1]));
            }
        }
        assertTrue("жил " + cells, cells > 120);
        for (int i = 0; i < ColossusRules.PYLONS; i++) {
            int[] at = RiftPlan.pylon(i);
            assertTrue(RiftPlan.veinAt(at[0], at[1] - Integer.signum(at[1])) >= 0);
        }
    }
}
