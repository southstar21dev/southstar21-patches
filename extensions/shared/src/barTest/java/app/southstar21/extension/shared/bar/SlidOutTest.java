package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** When the slid bar needs no glass any more: only with nothing of it left on the screen. */
public class SlidOutTest {
    @Test
    public void onlyWithNothingLeftOnTheScreen() {
        assertTrue(GlassLens.clears(2440, 40, 2400));
        assertFalse(GlassLens.clears(2439, 40, 2400));
        // Its host ends well above the window's bottom: at the end of its way it still stands there.
        assertFalse(GlassLens.clears(2200, 40, 2400));
        // Not laid out yet.
        assertFalse(GlassLens.clears(0, 0, 0));
    }
}
