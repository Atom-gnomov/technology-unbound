package unboundtech.common.radiation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class RadRulesTest {

    @Test
    public void waveAndChanceGrowWithTier() {
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(2 + 2 * tier, RadRules.wave(tier));
            assertEquals(0.05F * tier, RadRules.chance(tier, 0.05F), 1e-6F);
        }
        assertEquals(4, RadRules.wave(0));
        assertEquals(12, RadRules.wave(9));
        assertEquals(1.0F, RadRules.chance(5, 0.9F), 0.0F);
    }

    /** Под дождём эффект не прерывается, но и не копится до смерти под крышей. */
    @Test
    public void doseHoldsWithoutGaps() {
        int left = 0;
        for (int i = 0; i < 12; i++) {
            left = RadRules.dose(left, RadRules.DOSE, RadRules.DOSE_CAP);
            left -= RadRules.DOSE_EVERY;
            assertTrue(left > 0);
        }
        assertTrue(left <= 300);
        assertEquals(5_000, RadRules.dose(5_000, 100, 200));
    }

    /** Очаг не ближе края и всегда внутри зоны, иначе идущий к нему выйдет из-под грозы. */
    @Test
    public void focusStaysInsideZone() {
        assertTrue(RadRules.FOCUS_FAR < RadRules.ZONE);
        assertTrue(RadRules.FOCUS_NEAR > RadRules.FOCUS_CLEAR);
    }

    @Test
    public void headings() {
        assertEquals(0, RadRules.heading(0, -10));
        assertEquals(1, RadRules.heading(10, -10));
        assertEquals(2, RadRules.heading(10, 0));
        assertEquals(4, RadRules.heading(0, 10));
        assertEquals(6, RadRules.heading(-10, 0));
        assertEquals(7, RadRules.heading(-10, -10));
    }

    @Test
    public void skyFadesInLastMinute() {
        assertEquals(1.0F, RadRules.strength(RadRules.STORM), 0.0F);
        assertEquals(0.5F, RadRules.strength(RadRules.CALM / 2), 1e-6F);
        assertEquals(0.0F, RadRules.strength(0), 0.0F);
    }
}
