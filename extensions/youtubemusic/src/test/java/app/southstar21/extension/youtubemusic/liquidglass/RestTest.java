package app.southstar21.extension.youtubemusic.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.shared.liquidglass.Spring;

/** Where the selection comes to rest doesn't depend on how long the frames took. */
public class RestTest {
    private static final float[][] FRAMES = {{4}, {7}, {16}, {33}, {4, 33, 7, 16}};

    private static Spring atRest(float[] frames) {
        Spring x = new Spring(420f, 0.68f, 0.3f);
        x.target = 216f;
        int i = 0;
        do {
            x.step(frames[i % frames.length] / 1000f);
        } while (!(x.isAtRest() && x.value == x.target) && ++i < 2000);
        return x;
    }

    /** It moves once, which is drawn once: asked again it says nothing moved. */
    @Test
    public void theSelectionEndsExactlyOnItsTab() {
        for (float[] frames : FRAMES) {
            Spring x = atRest(frames);
            // The tab was still moving by less than half a pixel when the glide was aimed.
            assertTrue(LensLayout.keepOn(x, 216.43f));
            assertEquals(216.43f, x.value, 0f);
            assertEquals(216.43f, x.target, 0f);
            assertFalse(LensLayout.keepOn(x, 216.43f));
        }
    }

    @Test
    public void aCenterThatIsNoNumberIsNeverTaken() {
        Spring x = atRest(FRAMES[0]);
        assertFalse(LensLayout.keepOn(x, Float.NaN));
        assertEquals(216f, x.value, 0f);
        assertEquals(216f, x.target, 0f);
    }

    /** The frame that sets the tabs' size from where the spring ended: asked once, then never. */
    @Test
    public void oneFrameMoreAfterTheLastStep() {
        for (float[] frames : FRAMES) {
            Spring press = new Spring(560f, 0.62f, 0.002f);
            press.value = 1f;
            int asked = 0, afterRest = 0;
            // Every draw, as long as one was asked for.
            for (boolean draw = true; draw && asked < 2000; ) {
                boolean moved = !press.isAtRest();
                press.step(frames[asked % frames.length] / 1000f);
                if (!moved) afterRest++;
                draw = LiquidGlassLens.anotherFrame(moved, !press.isAtRest(), false);
                if (draw) asked++;
            }
            assertEquals(1, afterRest);
            assertEquals(0f, press.value, 0f);
        }
    }

    @Test
    public void aGlideIsNotCutShortByLessThanHalfAPixel() {
        Spring x = new Spring(420f, 0.68f, 0.3f);
        x.value = 215.7f;
        x.target = 216f;
        x.velocity = 200f;
        assertFalse(LensLayout.keepOn(x, 216f));
        assertEquals(215.7f, x.value, 0f);
        assertEquals(200f, x.velocity, 0f);
    }
}
