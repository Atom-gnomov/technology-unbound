package unboundtech.common.rift;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;
import unboundtech.common.rift.RiftPlan.Cell;

public class DenPlanTest {

    private static final int[][] SIDES = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private static int shape;

    private static Cell cell(int x, int y, int z, int exit, int[] side) {
        Cell shaft = RiftPlan.shaft(x, y, z - DenPlan.SHAFT_Z, exit, side[0], side[1]);
        return shaft != null ? shaft : DenPlan.at(x, y, z, shape);
    }

    private static int stand(int x, int y, int z, int exit, int[] side) {
        Cell here = cell(x, y, z, exit, side);
        if (here == Cell.STEP) {
            return cell(x, y + 1, z, exit, side) == Cell.AIR && cell(x, y + 2, z, exit, side) == Cell.AIR
                    ? y * 2 + 1 : -1;
        }
        Cell under = cell(x, y - 1, z, exit, side);
        return here == Cell.AIR && cell(x, y + 1, z, exit, side) == Cell.AIR && under != null
                && under != Cell.AIR && under != Cell.STEP ? y * 2 : -1;
    }

    private static Set<String> walk(int x, int y, int z, int exit, int[] side) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{x, y, z});
        seen.add(x + "," + y + "," + z);
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            int from = stand(at[0], at[1], at[2], exit, side);
            for (int[] go : SIDES) {
                for (int up = 1; up >= -1; up--) {
                    int[] to = {at[0] + go[0], at[1] + up, at[2] + go[1]};
                    int level = stand(to[0], to[1], to[2], exit, side);
                    if (level >= 0 && level - from <= 1 && from - level <= 2
                            && seen.add(to[0] + "," + to[1] + "," + to[2])) {
                        queue.add(to);
                    }
                }
            }
        }
        return seen;
    }

    @Test
    public void playerWalksToTheChestAndBack() {
        for (shape = 0; shape < 3; shape++) {
            this.playerWalksToTheChestAndBackIn();
        }
    }

    private void playerWalksToTheChestAndBackIn() {
        String chest = "0,1," + (DenPlan.CHEST_Z + 1);
        for (int exit = 12; exit < 24; exit++) {
            for (int[] side : SIDES) {
                if (!RiftPlan.canExit(side[0], side[1], exit)) {
                    continue;
                }
                int x = side[0] * 4;
                int z = DenPlan.SHAFT_Z + side[1] * 4;
                assertTrue("вниз " + exit, walk(x, exit + 1, z, exit, side).contains(chest));
                assertTrue("вверх " + exit, walk(0, 1, DenPlan.CHEST_Z + 1, exit, side)
                        .contains(x + "," + (exit + 1) + "," + z));
            }
        }
    }

    @Test
    public void nothingInsideTouchesTheRock() {
        for (shape = 0; shape < 3; shape++) {
            this.nothingInsideTouchesTheRockIn();
        }
    }

    private void nothingInsideTouchesTheRockIn() {
        int exit = 14;
        int[] side = SIDES[0];
        while (!RiftPlan.canExit(1, 0, exit)) {
            exit++;
        }
        for (int x = -13; x <= 13; x++) {
            for (int z = DenPlan.NORTH - 2; z <= DenPlan.SHAFT_Z + 6; z++) {
                for (int y = -2; y <= exit; y++) {
                    if (cell(x, y, z, exit, side) != Cell.AIR) {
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

    /** Машины и стеллажи бригады стоят на свободных местах и не закрывают дорогу к сундуку. */
    @Test
    public void crewFitsInAndLeavesTheWayOpen() {
        for (shape = 0; shape < 3; shape++) {
            this.crewFitsInAndLeavesTheWayOpenIn();
        }
    }

    private void crewFitsInAndLeavesTheWayOpenIn() {
        Set<String> taken = new HashSet<>();
        for (int x = -DenPlan.SHELL; x <= DenPlan.SHELL; x++) {
            for (int z = DenPlan.NORTH; z <= 8; z++) {
                if (DenPlan.manned(x, 1, z, shape) != DenPlan.at(x, 1, z, shape)) {
                    assertSame(Cell.AIR, DenPlan.at(x, 1, z, shape));
                    taken.add(x + "," + z);
                }
            }
        }
        for (DenPlan.Bench bench : DenPlan.BENCHES) {
            int mx = bench.x + bench.side.getXOffset();
            int mz = bench.z + bench.side.getZOffset();
            assertSame(Cell.AIR, DenPlan.manned(bench.x, 1, bench.z, shape));
            assertSame(Cell.AIR, DenPlan.manned(bench.x, 2, bench.z, shape));
            assertSame(Cell.AIR, DenPlan.manned(mx, 1, mz, shape));
            assertTrue(taken.add(mx + "," + mz) && taken.add(bench.x + "," + bench.z));
        }
        ArrayDeque<int[]> queue = new ArrayDeque<>();
        queue.add(new int[]{0, 8});
        while (!queue.isEmpty()) {
            int[] at = queue.poll();
            if (DenPlan.manned(at[0], 1, at[1], shape) == Cell.AIR && Math.abs(at[1]) < 13
                    && taken.add(at[0] + "," + at[1])) {
                for (int[] go : SIDES) {
                    queue.add(new int[]{at[0] + go[0], at[1] + go[1]});
                }
            }
        }
        assertTrue(taken.contains("0," + (DenPlan.CHEST_Z + 1)));
    }

    /** Надзирателю нужно место встать и место разбежаться, а сундуку и знаку — стоять в нише. */
    @Test
    public void lairAndStoreAreInPlace() {
        for (shape = 0; shape < 3; shape++) {
            this.lairAndStoreAreInPlaceIn();
        }
    }

    private void lairAndStoreAreInPlaceIn() {
        for (int x = -2; x <= 2; x++) {
            for (int z = DenPlan.LAIR_Z - 2; z <= 8; z++) {
                for (int y = 1; y <= 3; y++) {
                    assertSame(Cell.AIR, DenPlan.at(x, y, z, shape));
                }
            }
        }
        assertSame(Cell.STORE, DenPlan.at(0, 1, DenPlan.CHEST_Z, shape));
        assertSame(Cell.AIR, DenPlan.at(0, 2, DenPlan.CHEST_Z, shape));
        int emblems = 0;
        int lamps = 0;
        for (int x = -DenPlan.SHELL; x <= DenPlan.SHELL; x++) {
            for (int z = DenPlan.NORTH; z <= DenPlan.SHAFT_Z; z++) {
                assertTrue(DenPlan.at(x, DenPlan.CEILING, z, shape) != Cell.AIR);
                for (int y = 0; y <= DenPlan.TOP; y++) {
                    emblems += DenPlan.at(x, y, z, shape) == Cell.EMBLEM ? 1 : 0;
                    lamps += DenPlan.at(x, y, z, shape) == Cell.LAMP ? 1 : 0;
                }
            }
        }
        assertEquals(1, emblems);
        assertTrue("ламп " + lamps, lamps >= 8);
    }
}
