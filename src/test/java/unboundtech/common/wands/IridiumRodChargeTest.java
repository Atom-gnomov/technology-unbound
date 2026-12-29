package unboundtech.common.wands;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Arrays;
import org.junit.Test;

public class IridiumRodChargeTest {

    private static Integer pick(int max, int... stored) {
        return IridiumRodCharge.emptiest(Arrays.asList(0, 1, 2), index -> stored[index], max);
    }

    @Test
    public void takesTheEmptiest() {
        assertEquals(Integer.valueOf(1), pick(15000, 500, 100, 300));
    }

    @Test
    public void tiesGoToTheFirst() {
        assertEquals(Integer.valueOf(0), pick(15000, 0, 0, 0));
    }

    @Test
    public void needsRoomForAWholeVis() {
        assertEquals(Integer.valueOf(2), pick(15000, 15000, 14950, 14900));
        assertNull(pick(15000, 15000, 14950, 14901));
    }
}
