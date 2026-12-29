package unboundtech.aspects;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import thaumcraft.api.aspects.Aspect;

public class SynthesisTest {

    @Test
    public void countsPrimalsWithRepeats() {
        assertEquals(1, Synthesis.primals(Aspect.FIRE, 16));
        assertEquals(2, Synthesis.primals(Aspect.ENERGY, 16));
        assertEquals(13, Synthesis.primals(Aspect.MECHANISM, 16));
    }

    @Test
    public void refusesTooComplexAndUnknown() {
        assertEquals(9, Synthesis.primals(Aspect.MECHANISM, 8));
        assertEquals(Synthesis.UNKNOWN, Synthesis.primals(null, 16));
    }

    @Test
    public void lightAndTaintAreForbidden() {
        assertTrue(Synthesis.forbidden(Aspect.LIGHT));
        assertTrue(Synthesis.forbidden(Aspect.TAINT));
        assertTrue(Synthesis.forbidden(Aspect.FLUX));
        assertFalse(Synthesis.forbidden(Aspect.MAGIC));
    }
}
