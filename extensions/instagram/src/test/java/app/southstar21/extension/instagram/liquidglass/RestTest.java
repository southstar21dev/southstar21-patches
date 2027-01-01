package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.shared.liquidglass.Spring;

/** Where things come to rest doesn't depend on how long the frames took. */
public class RestTest {
    private static final float[][] FRAMES = {{4}, {7}, {16}, {33}, {4, 33, 7, 16}};
    /** Stiffness, damping, rest limit and way of the bar's springs, from LiquidGlassLens. */
    private static final float[][] SPRINGS = {
            {420, 0.68f, 0.3f, 216}, {380, 0.55f, 0.3f, 40}, {300, 1f, 0.5f, 60},
            {520, 0.75f, 0.002f, 0.45f}, {560, 0.62f, 0.002f, 1}, {260, 0.86f, 0.002f, 1},
            {250, 0.6f, 0.001f, 0.3f}, {250, 0.7f, 0.001f, 0.3f}, {300, 0.5f, 0.0005f, 0.2f}, {300, 0.5f, 0.002f, 1}};

    @Test
    public void everySpringEndsExactlyOnItsTarget() {
        for (float[] frames : FRAMES) {
            for (float[] s : SPRINGS) {
                Spring spring = new Spring(s[0], s[1], s[2]);
                spring.target = s[3];
                run(spring, frames);
                assertEquals(s[3], spring.value, 0f);
                assertEquals(0f, spring.velocity, 0f);
            }
        }
    }

    @Test
    public void theSelectionEndsExactlyOnItsTab() {
        for (float[] frames : FRAMES) {
            Spring x = new Spring(420f, 0.68f, 0.3f);
            x.target = 216f;
            run(x, frames);
            // The tab was still moving by less than half a pixel when the glide was aimed.
            float before = x.value, center = 216.43f;
            assertTrue(LiquidGlassLens.keepOn(x, center));
            // Moved, and drawn for it, only once.
            assertFalse(LiquidGlassLens.keepOn(x, center));
            assertEquals(center, x.value, 0f);
            assertEquals(center, x.target, 0f);
            assertTrue(Math.abs(x.value - before) < 0.5f);
        }
    }

    @Test
    public void aGlideIsNotCutShortByLessThanHalfAPixel() {
        Spring x = new Spring(420f, 0.68f, 0.3f);
        x.value = 215.7f;
        x.target = 216f;
        x.velocity = 200f;
        LiquidGlassLens.keepOn(x, 216f);
        assertEquals(215.7f, x.value, 0f);
        assertEquals(200f, x.velocity, 0f);
    }

    @Test
    public void aTabWithoutAPlaceMovesNothing() {
        Spring x = new Spring(420f, 0.68f, 0.3f);
        x.snap(216f);
        assertFalse(LiquidGlassLens.keepOn(x, Float.NaN));
        assertEquals(216f, x.value, 0f);
        assertTrue(LiquidGlassLens.keepOn(x, 300f));
        assertEquals(300f, x.value, 0f);
    }

    private static void run(Spring spring, float[] frames) {
        int i = 0;
        do {
            spring.step(frames[i % frames.length] / 1000f);
        } while (!(spring.isAtRest() && spring.value == spring.target) && ++i < 2000);
    }
}
