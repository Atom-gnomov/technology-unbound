package unboundtech.common.tiles;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Лента по канону: 60 патронов, 750 тиков, 30 000 EU, пять Искр. */
public class CartridgeLineTest {

    @Test
    public void beltTakesSevenAndAHalfCyclesAndFiveSparks() {
        int ticks = 0;
        int sparks = 0;
        for (int filled = 0; filled < 60; ) {
            int batch = Math.min(TileCartridgeLine.PER_CYCLE, 60 - filled);
            ticks += TileCartridgeLine.cycleTicks(batch);
            sparks += TileCartridgeLine.sparksFor(filled, batch);
            filled += batch;
        }
        assertEquals(750, ticks);
        assertEquals(30_000, ticks * TileCartridgeLine.EU_PER_TICK);
        assertEquals(5, sparks);
    }
}
