package unboundtech.common.entities;

import static org.junit.Assert.assertEquals;

import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Bootstrap;
import org.junit.BeforeClass;
import org.junit.Test;

/** Эффект ленты копится по одной цели и забывается без попаданий. */
public class BeltFireTest {

    @BeforeClass
    public static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    public void hitsAreCountedPerTargetAndForgotten() {
        Entity first = new EntityItem(null);
        Entity second = new EntityItem(null);
        assertEquals(1, BeltFire.count(first, 100));
        assertEquals(2, BeltFire.count(first, 105));
        assertEquals("у каждой цели свой счёт", 1, BeltFire.count(second, 105));
        assertEquals(3, BeltFire.count(first, 105 + BeltFire.FORGET_TICKS));
        assertEquals(1, BeltFire.count(first, 106 + 2 * BeltFire.FORGET_TICKS));
    }

    @Test
    public void fireIsProlongedWithoutExtraBurns() {
        // Полсекунды до ожога остаются полсекундой, сколько бы ни добавили.
        assertEquals(10, BeltFire.burnTicks(30, 100) % 20);
        assertEquals(90, BeltFire.burnTicks(30, 100));
        int left = 20;
        int burns = 0;
        for (int tick = 1; tick <= 200; tick++) {
            if (left % 20 == 0) {
                burns++;
            }
            left--;
            if (tick % 5 == 0) {
                left = BeltFire.burnTicks(left, 20 * Math.min(1 + tick / 5, 10));
            }
        }
        assertEquals("десять секунд огня это десять ожогов", 10, burns);
    }

    @Test
    public void cloudGrowsUpToItsLimit() {
        assertEquals(1.2F, BeltFire.cloudRadius(1), 1e-6F);
        assertEquals(4.0F, BeltFire.cloudRadius(15), 1e-5F);
        assertEquals(4.0F, BeltFire.cloudRadius(60), 1e-6F);
    }
}
