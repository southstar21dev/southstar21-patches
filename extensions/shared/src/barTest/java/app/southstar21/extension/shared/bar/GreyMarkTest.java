package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The glow bar is white in light mode: which colors of its open tab's circle stay as they are there. */
public class GreyMarkTest {
    @Test
    public void onlyGreysCountAsGrey() {
        assertTrue(ExpressiveColors.grey(0xFFC6C6C6));
        assertTrue(ExpressiveColors.grey(0xFF000000));
        for (int color : new int[]{0xFF9CD49F, 0xFFADC6FF, 0xFFD6BBFB, 0xFFFFB0CF, 0xFFFFB77D}) assertFalse(ExpressiveColors.grey(color));
        // What the circle is made from when Grey is chosen, and for any color without a hue.
        for (int seed : new int[]{0xFF8E8E93, 0xFFFFFFFF, 0xFF000000}) {
            assertTrue(Tones.lch(seed)[1] < 8);
            int mark = Tones.tone(80, 0, Tones.lch(seed)[2]);
            assertTrue(ExpressiveColors.grey(mark));
            // Clearly darker than the white bar.
            assertTrue((mark & 0xff) < 0xd0);
        }
        // The other colors somebody can choose.
        for (int seed = 0; seed < 0xFFFFFF; seed += 0x10F1F) {
            double[] lch = Tones.lch(0xFF000000 | seed);
            if (lch[1] >= 8) assertFalse(Integer.toHexString(seed), ExpressiveColors.grey(Tones.tone(80, Math.max(38, Math.min(66, lch[1])), lch[2])));
        }
    }
}
