package unboundtech.common.rift;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import org.junit.Test;

public class RiftHillTest {

    /** Обычная равнина, суперплоский мир и всё, что между ними, во все стороны. */
    private static List<Rift> rifts() {
        List<Rift> all = new ArrayList<>();
        for (int land : new int[]{3, 9, 30, 64, 80}) {
            for (int at = 0; at < 5; at++) {
                for (EnumFacing side : EnumFacing.HORIZONTALS) {
                    for (int small = 0; small < 2; small++) {
                        all.add(Rift.hill(new BlockPos(at * 911 - 1700, land, at * 377 + 40), side,
                                RiftKind.WANDS, small == 1));
                    }
                }
            }
        }
        return all;
    }

    private static RiftPlan.Cell cell(Rift rift, int x, int y, int z) {
        int dz = z - rift.shaftZ();
        return Math.max(Math.abs(x), Math.abs(dz)) <= 4 ? RiftPlan.shaft(x, y, dz, rift.exit,
                rift.side.getXOffset(), rift.side.getZOffset()) : rift.at(x, y, z);
    }

    private static String name(Rift rift, int x, int z) {
        return (rift.small ? "малый " : "большой ") + rift.side + " земля " + rift.ground()
                + " выход " + rift.exit + " в " + x + "," + z;
    }

    @Test
    public void hillHidesEveryHallAndLeavesTheGateOpen() {
        for (Rift rift : rifts()) {
            RiftHill hill = new RiftHill(rift);
            assertTrue(rift.origin.getY() >= Rift.LOWEST);
            int half = rift.small ? DenPlan.SHELL : RiftPlan.REACH;
            for (int x = -half; x <= half; x++) {
                for (int z = rift.small ? DenPlan.NORTH : RiftPlan.NORTH; z <= rift.shaftZ() + 4; z++) {
                    int roof = rift.exit + 5;
                    while (roof > 0 && cell(rift, x, roof, z) == null) {
                        roof--;
                    }
                    if (roof <= Math.max(0, rift.ground()) || hill.out(x, z) == 4) {
                        continue;
                    }
                    double top = Math.min(hill.top(x, z), hill.path(x, z));
                    assertTrue(name(rift, x, z) + " крыша " + roof + " гора " + top, top >= roof);
                }
            }
            for (int out = 5; out <= RiftBuilder.PORCH_TO; out++) {
                for (int along = -4; along <= 4; along++) {
                    int x = rift.side.getXOffset() * out + rift.side.getZOffset() * along;
                    int z = rift.shaftZ() + rift.side.getZOffset() * out + rift.side.getXOffset() * along;
                    assertTrue(name(rift, x, z), hill.path(x, z) <= rift.exit);
                }
            }
        }
    }

    /** От ворот до земли идут полублоками, без прыжков, и лестница доходит до низа. */
    @Test
    public void stairRunsFromTheGateToTheGround() {
        for (Rift rift : rifts()) {
            RiftHill hill = new RiftHill(rift);
            int level = rift.exit * 2;
            int out = RiftBuilder.PORCH_TO + 1;
            for (; out < 400; out++) {
                int x = rift.side.getXOffset() * out;
                int z = rift.shaftZ() + rift.side.getZOffset() * out;
                int next = hill.stair(x, z);
                if (next < 0) {
                    break;
                }
                assertEquals(name(rift, x, z), level - 1, next);
                level = next;
            }
            assertTrue(level - rift.ground() * 2 <= 1);
            assertTrue(out <= RiftHill.reach(rift));
        }
    }

    @Test
    public void nothingIsLeftBeyondTheReach() {
        for (Rift rift : rifts()) {
            RiftHill hill = new RiftHill(rift);
            int reach = RiftHill.reach(rift);
            for (int i = -reach; i <= reach; i++) {
                for (int[] at : new int[][]{{i, -reach - 1}, {i, reach + 1}, {-reach - 1, i},
                        {reach + 1, i}}) {
                    assertEquals(name(rift, at[0], at[1]), Integer.MIN_VALUE,
                            hill.top(at[0], rift.shaftZ() + at[1]));
                }
            }
            assertTrue("радиус " + reach + " " + name(rift, 0, 0), reach <= 143);
        }
    }

    @Test
    public void savedRiftComesBackTheSame() {
        for (Rift rift : rifts()) {
            rift.visited = true;
            Rift same = Rift.read(rift.write());
            assertEquals(rift.origin, same.origin);
            assertEquals(rift.entrance(), same.entrance());
            assertEquals(rift.kind, same.kind);
            assertEquals(rift.ground(), same.ground());
            assertTrue(same.visited && !same.cleared && same.small == rift.small);
        }
    }
}
