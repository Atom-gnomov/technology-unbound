package unboundtech.common.rift;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ColossusRulesTest {

    private static final float MAX = ColossusRules.HEALTH;

    @Test
    public void phasesFollowThePylons() {
        assertEquals(1, ColossusRules.phase(4));
        assertEquals(1, ColossusRules.phase(3));
        assertEquals(2, ColossusRules.phase(2));
        assertEquals(2, ColossusRules.phase(1));
        assertEquals(3, ColossusRules.phase(0));
    }

    /** Приёмка 2: в лоб, не трогая пилоны, ниже 80 % не опустить ничем. */
    @Test
    public void headOnFightStopsAtEightyPercent() {
        float health = MAX;
        for (int i = 0; i < 200; i++) {
            health -= ColossusRules.take(500.0F, 0.0F, 4, health, MAX)[1];
        }
        assertEquals(MAX * 0.8F, health, 0.01F);
        assertEquals(MAX * 0.2F, MAX * ColossusRules.floor(1), 0.01F);
        assertArrayEquals(new float[]{0.0F, 700.0F},
                ColossusRules.take(700.0F, 0.0F, 0, 30.0F, MAX), 0.0F);
    }

    /** Приёмка 5а и 5б: волна даёт 20 очков, больше шестидесяти не копится. */
    @Test
    public void pulseFeedsTheShieldUpToItsLimit() {
        float shield = 0.0F;
        shield = ColossusRules.shieldAfterPulse(shield, ColossusRules.PULSE_EU);
        assertEquals(20.0F, shield, 0.0F);
        for (int i = 0; i < 4; i++) {
            shield = ColossusRules.shieldAfterPulse(shield, ColossusRules.PULSE_EU);
        }
        assertEquals(60.0F, shield, 0.0F);
        assertEquals(0.0F, ColossusRules.shieldAfterPulse(0.0F, 0.0), 0.0F);
    }

    @Test
    public void shieldSoaksWhatPylonsLetThrough() {
        // Один пилон гасит 15 %, из оставшихся 17 щит берёт 10.
        assertArrayEquals(new float[]{0.0F, 7.0F},
                ColossusRules.take(20.0F, 10.0F, 1, MAX, MAX), 0.001F);
        assertArrayEquals(new float[]{43.0F, 0.0F},
                ColossusRules.take(20.0F, 60.0F, 1, MAX, MAX), 0.001F);
    }

    @Test
    public void reinforcementsGrowWithPlayersButNotPastSix() {
        assertEquals(2, ColossusRules.reinforcements(1, 0));
        assertEquals(4, ColossusRules.reinforcements(2, 0));
        assertEquals(1, ColossusRules.reinforcements(2, 5));
        assertEquals(0, ColossusRules.reinforcements(4, 6));
    }
}
