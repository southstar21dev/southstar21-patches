package app.southstar21.extension.youtubemusic.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SoftShadowTest {
    /** How dark each band is, from the closest one out. */
    private static float[] bands(int steps, int alpha) {
        float[] dark = new float[steps + 1];
        for (int i = steps; i >= 1; i--) {
            float a = SoftShadow.alpha(i, steps, alpha) / 255f;
            dark[i - 1] = a + dark[i] * (1f - a);
        }
        return dark;
    }

    @Test
    public void theNormalShadowStaysAsItWas() {
        for (float strength : new float[]{0.01f, 0.25f, 0.5f}) assertEquals(3, SoftShadow.steps(strength));
        for (int i = 1; i <= 3; i++) {
            assertEquals(i, SoftShadow.offset(i, 3), 0f);
            assertEquals(26 / i, SoftShadow.alpha(i, 3, 26));
        }
    }

    @Test
    public void aStrongShadowHasNoRings() {
        for (int alpha : new int[]{13, 26, 51}) { // light at 51 and 100, dark at 100
            int steps = SoftShadow.steps(1f);
            float[] fine = bands(steps, alpha), coarse = bands(3, alpha);
            float worst = 0f, before = 0f;
            for (int i = 0; i < steps; i++) {
                assertTrue("gets lighter outwards", fine[i] >= fine[i + 1]);
                worst = Math.max(worst, fine[i] - fine[i + 1]);
            }
            for (int i = 0; i < 3; i++) before = Math.max(before, coarse[i] - coarse[i + 1]);
            assertTrue(worst + " against " + before, worst < before / 2f);
        }
    }

    @Test
    public void itReachesAsFarAndIsAsDark() {
        assertEquals(3f, SoftShadow.offset(9, 9), 0f);
        float fine = 0f, coarse = 0f;
        for (float band : bands(9, 51)) fine += band / 3f;
        for (float band : bands(3, 51)) coarse += band;
        assertEquals(coarse, fine, coarse * 0.1f);
    }
}
