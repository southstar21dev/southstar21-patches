package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HideOutTest {
    @Test
    public void isOutOnlyWithWhatSwellsAboveItToo() {
        assertTrue(LiquidGlassLens.clears(2434, 84, 2340));
        assertFalse(LiquidGlassLens.clears(2400, 84, 2340));
        assertFalse(LiquidGlassLens.clears(2100, 84, 2340));
    }

    @Test
    public void isNotOutOfAWindowWithoutASize() {
        assertFalse(LiquidGlassLens.clears(0, 0, 0));
    }
}
