package unboundtech.common.items;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DisintegratorTest {

    @Test
    public void onlyWeakCommonMobsVanish() {
        assertTrue(ItemDisintegrator.vanishes(20.0F, true, true));
        assertFalse(ItemDisintegrator.vanishes(20.5F, true, true));
        assertFalse("игрок", ItemDisintegrator.vanishes(1.0F, false, true));
        assertFalse("босс", ItemDisintegrator.vanishes(1.0F, true, false));
        assertFalse("уже мёртв", ItemDisintegrator.vanishes(0.0F, true, true));
    }

    @Test
    public void reloadTakesTenSeconds() {
        assertEquals(1.0F, ItemDisintegrator.reload(0L, 5.0), 0.0F);
        assertEquals(0.5F, ItemDisintegrator.reload(1000L, 1100.0), 1.0E-6F);
        assertEquals(1.0F, ItemDisintegrator.reload(1000L, 1200.0), 0.0F);
    }
}
