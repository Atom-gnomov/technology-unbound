package unboundtech;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import unboundtech.energy.EnergyCanon;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/**
 * Числа канона (docs/design/02_world_model.md §3.1) и закон 2 — чистая Java,
 * без Forge: запускается обычным javac + JUnit.
 */
public class EnergyCanonLawTest {

    private int sell, buy, vis, back, flux;

    @Before
    public void save() {
        sell = EnergyCanon.EU_PER_NODE_ASPECT_SELL;
        buy = EnergyCanon.EU_PER_NODE_ASPECT_BUY;
        vis = EnergyCanon.EU_PER_VIS;
        back = EnergyCanon.EU_PER_WAND_VIS_BACK;
        flux = EnergyCanon.EU_PER_FLUX_ESSENTIA;
    }

    @After
    public void restore() {
        EnergyCanon.EU_PER_NODE_ASPECT_SELL = sell;
        EnergyCanon.EU_PER_NODE_ASPECT_BUY = buy;
        EnergyCanon.EU_PER_VIS = vis;
        EnergyCanon.EU_PER_WAND_VIS_BACK = back;
        EnergyCanon.EU_PER_FLUX_ESSENTIA = flux;
    }

    @Test
    public void defaultsMatchCanonTable() {
        assertEquals(2_000, EnergyCanon.EU_PER_NODE_ASPECT_SELL);
        assertEquals(8_000, EnergyCanon.EU_PER_NODE_ASPECT_BUY);
        assertEquals(10_000, EnergyCanon.EU_PER_VIS);
        assertEquals(1_000, EnergyCanon.EU_PER_WAND_VIS_BACK);
        assertEquals(2_000, EnergyCanon.EU_PER_FLUX_ESSENTIA);
    }

    @Test
    public void nodeLoopLosesAtLeastThreeQuarters() {
        // узел -> EU -> узел: 2000 / 8000 = 25 % возврата
        assertTrue(EnergyCanon.EU_PER_NODE_ASPECT_SELL * 4 <= EnergyCanon.EU_PER_NODE_ASPECT_BUY);
    }

    @Test
    public void wandLoopReturnsTenPercent() {
        // EU -> вис в жезле -> EU: 1000 / 10000
        assertEquals(10, EnergyCanon.EU_PER_WAND_VIS_BACK * 100 / EnergyCanon.EU_PER_VIS);
        assertTrue(EnergyCanon.EU_PER_WAND_VIS_BACK * 4 <= EnergyCanon.EU_PER_VIS);
    }

    @Test
    public void focusOfChargeNeverPaysMoreThanSellingToGenerator() {
        assertTrue(EnergyCanon.EU_PER_WAND_VIS_BACK <= EnergyCanon.EU_PER_NODE_ASPECT_SELL);
    }

    @Test
    public void fullWandCostsMatchCanonRodTable() {
        // §3.1: серебряное дерево 100 на примал -> 600 вис -> 6 000 000 EU;
        // иридиевый стержень 150 -> 900 вис -> 9 000 000 EU
        assertEquals(6_000_000L, 6L * 100 * EnergyCanon.EU_PER_VIS);
        assertEquals(9_000_000L, 6L * 150 * EnergyCanon.EU_PER_VIS);
    }

    @Test
    public void validateSecondLawDoesNotThrowOnDefaultsOrBrokenConfig() {
        EnergyCanon.validateSecondLaw();
        EnergyCanon.EU_PER_VIS = 1_000;          // бесплатный жезл: проверка обязана ругнуться, не падать
        EnergyCanon.EU_PER_WAND_VIS_BACK = 5_000;
        EnergyCanon.validateSecondLaw();
    }
}
