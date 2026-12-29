package unboundtech.common.entities;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import unboundtech.common.rift.RiftKind;

/** Числа из `mechanist_artisan.md` §4: замах видно, а от удара можно уйти. */
public class ArtisanToolTest {

    @Test
    public void everyKindHasItsToolWithAVisibleSwing() {
        assertEquals(RiftKind.values().length, ArtisanTool.values().length);
        for (ArtisanTool tool : ArtisanTool.values()) {
            assertTrue(tool + " без замаха", tool.hit >= 12 && tool.hit < tool.end);
            assertTrue(tool.hit > ArtisanTool.LOCK + 6);
        }
        assertEquals(60, ArtisanTool.WAND.end + ArtisanTool.WAND.rest);
        assertEquals(80, ArtisanTool.SHOTGUN.end + ArtisanTool.SHOTGUN.rest);
    }

    @Test
    public void sideStepOrStepBackSavesFromTheHit() {
        assertTrue(ArtisanTool.IRON.reaches(2.5, 0.2, 0.6));
        assertFalse("шаг в сторону", ArtisanTool.IRON.reaches(2.5, 0.8, 0.6));
        assertFalse("шаг назад", ArtisanTool.IRON.reaches(3.4, 0.0, 0.6));
        assertFalse("за спиной", ArtisanTool.IRON.reaches(-1.0, 0.0, 0.6));
        assertTrue(ArtisanTool.DRILL.reaches(2.0, 1.5, 0.6));
        assertFalse(ArtisanTool.DRILL.reaches(1.0, 2.0, 0.6));
        assertTrue(ArtisanTool.LADLE.reaches(2.0, -2.0, 0.6));
        assertFalse(ArtisanTool.LADLE.reaches(-2.0, 0.0, 0.6));
        assertTrue("вплотную", ArtisanTool.DRILL.reaches(-0.1, 0.3, 0.6));
    }
}
