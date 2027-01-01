package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The recording behind a sheet's glass, which came out with a black last row at some heights (issue #250). */
public class SheetBackdropTest {
    @Test
    public void theLastRowIsCoveredAtEveryHeight() {
        for (float blur : new float[]{44f * 2.625f, 44f * 3.5f, 0f}) {
            for (int h = 1; h < 3200; h++) {
                float length = h + blur;
                int pixels = ShareGlassDrawable.pixels(length);
                float covered = length * (pixels / length);
                assertEquals("height " + h, pixels, covered, 0.01f);
            }
        }
    }

    @Test
    public void theRecordingKeepsItsSize() {
        for (int h = 200; h < 3200; h++) {
            float scale = ShareGlassDrawable.pixels(h) / (float) h;
            assertTrue("height " + h, scale >= 0.4f - 1e-6f && scale < 0.4f + 1f / h);
        }
    }
}
