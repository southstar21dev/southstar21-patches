package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FloatingGlassTest {
    @Test
    public void aDropIsBarGlassAndASheetIsSheetGlass() {
        assertEquals(0f, FloatingGlass.calm(16f), 0f);
        assertEquals(0f, FloatingGlass.calm(56f), 0f);
        assertEquals(1f, FloatingGlass.calm(420f), 0f);
        float last = 0f;
        for (int dp = 56; dp <= 260; dp += 4) {
            float calm = FloatingGlass.calm(dp);
            assertTrue(calm >= last && calm - last < 0.05f);
            last = calm;
        }
    }

    /** The sheet's words over its material, with white or black behind it, at every Milk. */
    @Test
    public void wordsReadOverAnything() {
        for (int step = 0; step <= 20; step++) {
            float milk = step / 10f;
            // Dark: the gray words on the sheet and on the picked row's light layer.
            float dark = FloatingGlass.material(true, milk, 1f);
            double behind = 12 * dark + 255 * (1 - dark);
            assertTrue(contrast(0xD6, behind) >= 4.5);
            assertTrue(contrast(0xF2, behind + (255 - behind) * 0x1F / 255.0) >= 4.5);
            // Light: black behind.
            float light = FloatingGlass.material(false, milk, 1f);
            assertTrue(contrast(0x45, 250 * light) >= 4.5);
        }
    }

    @Test
    public void aDropIsClearer() {
        assertTrue(FloatingGlass.material(true, 1f, 0f) < 0.5f);
        assertTrue(FloatingGlass.material(false, 1f, 0f) < 0.5f);
    }

    private static double contrast(double a, double b) {
        double x = luminance(a), y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** Of a gray. */
    private static double luminance(double v) {
        double s = v / 255;
        return s <= 0.04045 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }
}
