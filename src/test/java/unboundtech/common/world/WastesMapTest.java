package unboundtech.common.world;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class WastesMapTest {

    private static final int SPACING = 2400;

    /** Пятно не вылезает из своего квадрата, не лежит у начала мира и всегда одно и то же. */
    @Test
    public void spotStaysInsideItsSquare() {
        int found = 0;
        for (long seed = 1; seed <= 40; seed++) {
            for (int sx = -3; sx <= 3; sx++) {
                for (int sz = -3; sz <= 3; sz++) {
                    WastesMap.Spot spot = WastesMap.spot(seed, SPACING, sx, sz);
                    if (spot == null) {
                        continue;
                    }
                    found++;
                    assertEquals(0, Math.floorMod(spot.x, 16));
                    assertEquals(0, Math.floorMod(spot.z, 16));
                    assertTrue(Math.hypot(spot.x, spot.z) >= WastesMap.CLEAR);
                    assertTrue(spot.radius >= 110 && spot.radius <= 180);
                    assertTrue(spot.x - 244 >= sx * SPACING - 16 && spot.x + 244 <= (sx + 1) * SPACING + 16);
                    assertTrue(spot.z - 244 >= sz * SPACING - 16 && spot.z + 244 <= (sz + 1) * SPACING + 16);
                    assertEquals(spot.x, WastesMap.spot(seed, SPACING, sx, sz).x);
                }
            }
        }
        assertTrue(found > 40 * 49 * 0.9);
    }

    @Test
    public void edgeIsRaggedButKeepsTheCrater() {
        WastesMap.Spot spot = WastesMap.spot(7L, SPACING, 2, -2);
        int area = 0;
        for (int dx = -260; dx <= 260; dx++) {
            for (int dz = -260; dz <= 260; dz++) {
                boolean in = spot.holds(spot.x + dx, spot.z + dz);
                area += in ? 1 : 0;
                assertTrue(!in || spot.near(spot.x + dx, spot.z + dz, spot.x + dx, spot.z + dz));
                assertTrue(in || Math.hypot(dx, dz) > 40);
            }
        }
        double circle = Math.PI * spot.radius * spot.radius;
        assertTrue(area > circle * 0.85 && area < circle * 1.25);
        assertFalse(spot.near(spot.x + 300, spot.z, spot.x + 400, spot.z));
    }

    @Test
    public void zeroSpacingTurnsTheBiomeOff() {
        assertEquals(null, WastesMap.spot(1L, 0, 0, 0));
    }
}
