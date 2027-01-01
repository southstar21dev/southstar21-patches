package app.southstar21.extension.youtubemusic.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** How wide the bar is when it fits its buttons, on a 420 dpi phone. */
public class FitWidthTest {
    private static final float DENSITY = 2.625f;

    @Test
    public void growsWithEachButton() {
        assertEquals(3 * 210 + 2 * 11, LiquidGlassController.fitWidth(3, 11, 0, DENSITY));
        assertEquals(4 * 210 + 2 * 11, LiquidGlassController.fitWidth(4, 11, 0, DENSITY));
        assertEquals(5 * 210 + 2 * 11, LiquidGlassController.fitWidth(5, 11, 0, DENSITY));
    }

    @Test
    public void keepsRoomForTheDockedPlayer() {
        assertEquals(3 * 210 + 2 * 11 + 180, LiquidGlassController.fitWidth(3, 11, 180, DENSITY));
    }

    @Test
    public void isLeftAloneWithoutButtons() {
        assertEquals(0, LiquidGlassController.fitWidth(0, 11, 180, DENSITY));
    }
}
