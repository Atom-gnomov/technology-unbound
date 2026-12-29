package unboundtech.common.radiation;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TentacleRulesTest {

    @Test
    public void healthByTierDayAndTaint() {
        int[] full = {60, 100, 160, 240, 360};
        for (int tier = 1; tier <= 5; tier++) {
            assertEquals(full[tier - 1], TentacleRules.health(tier, 0, false), 0.0F);
        }
        assertEquals(90.0F, TentacleRules.health(1, 1, false), 0.0F);
        assertEquals(120.0F, TentacleRules.health(1, 2, false), 0.0F);
        assertEquals(150.0F, TentacleRules.health(1, 3, false), 0.0F);
        assertEquals(150.0F, TentacleRules.health(1, 9, false), 0.0F);
        assertEquals(240.0F, TentacleRules.health(3, 0, true), 0.0F);
        assertEquals(1024.0F, TentacleRules.health(5, 3, true), 0.0F);
    }

    @Test
    public void lootFadesToNothing() {
        assertEquals(1.0F, TentacleRules.share(0), 0.0F);
        assertEquals(0.5F, TentacleRules.share(1), 0.0F);
        assertEquals(0.25F, TentacleRules.share(2), 0.0F);
        assertEquals(0.0F, TentacleRules.share(3), 0.0F);
        assertEquals(0.0F, TentacleRules.share(50), 0.0F);
        assertEquals(200, TentacleRules.experience(5, 0));
        assertEquals(20, TentacleRules.experience(1, 1));
        assertEquals(0, TentacleRules.experience(5, 3));
    }

    /** Половина от одной вещи выпадает в половине случаев, а не никогда. */
    @Test
    public void oddPartIsAChance() {
        assertEquals(8, TentacleRules.portion(8, 1.0F, 0.0F));
        assertEquals(4, TentacleRules.portion(8, 0.5F, 0.0F));
        assertEquals(1, TentacleRules.portion(1, 0.5F, 0.49F));
        assertEquals(0, TentacleRules.portion(1, 0.5F, 0.51F));
        assertEquals(0, TentacleRules.portion(8, 0.0F, 0.0F));
    }

    @Test
    public void taintGivesNextTierButNotSixth() {
        assertEquals(3, TentacleRules.lootTier(3, false));
        assertEquals(4, TentacleRules.lootTier(3, true));
        assertEquals(5, TentacleRules.lootTier(5, true));
        assertFalse(TentacleRules.aura(1));
        assertTrue(TentacleRules.aura(2));
    }

    /** От хлыста можно уйти шагом назад и остаться под плевком, а не вне боя. */
    @Test
    public void rangesNest() {
        assertTrue(TentacleRules.AURA_RANGE < TentacleRules.WHIP_RANGE);
        assertTrue(TentacleRules.WHIP_RANGE < TentacleRules.SPIT_RANGE);
        assertTrue(TentacleRules.WINDUP < TentacleRules.ACT);
        assertTrue(TentacleRules.ACT < TentacleRules.SPIT_EVERY);
    }
}
