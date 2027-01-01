package app.southstar21.extension.instagram.look;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Your bubbles in a chat with Instagram's default theme, from pink over violet to indigo (#263). */
public class ChatBubblesTest {
    private static final List<String> DEFAULT = Arrays.asList("D300C5", "7638FA", "4A5DF9");
    private static final ResourceScan SCAN = new ResourceScan("color",
            new String[]{"igds_prism_indigo_05", "igds_prism_lavender_05"}, new int[]{0x7f060001, 0x7f060002},
            new int[]{0xFF4A5DF9, 0xFFD300C5}, new int[]{0xFF4A5DF9, 0xFFD300C5});

    private static LookSettings.Values values(int style, int accent, boolean bubbles) {
        return new LookSettings.Values(style, accent, LookSettings.SURFACE_INSTAGRAM,
                LookSettings.LIGHT_WHITE, 7, true, bubbles, true, false, false, LookSettings.CORNERS_INSTAGRAM, 100,
                LookSettings.BUTTONS_INSTAGRAM, LookSettings.DENSITY_INSTAGRAM, false, false);
    }

    private static int[][] codes(int style, int accent, boolean bubbles) {
        LookSettings.Values values = values(style, accent, bubbles);
        return Palette.codeColors(values, SCAN, Palette.compute(values, SCAN));
    }

    @Test
    public void everyStopTakesTheAccentsHue() {
        int accent = 0xFF2E7D32;
        int[][] codes = codes(LookSettings.STYLE_WALLPAPER, accent, true);
        int[] bubbles = LookCodeColors.bubbles(codes[0], codes[1]);
        assertEquals(3, bubbles.length);
        for (int stop : bubbles) {
            assertEquals(ToneMath.lch(accent)[2], ToneMath.lch(stop)[2], 6);
            assertTrue("white text reads on it", ToneMath.contrast(stop, 0xFFFFFFFF) >= 4.5);
        }
    }

    @Test
    public void theMiddleStopIsTheStudiosBubble() {
        LookSettings.Values values = values(LookSettings.STYLE_WALLPAPER, 0xFF8B5CF6, true);
        int[][] codes = codes(LookSettings.STYLE_WALLPAPER, 0xFF8B5CF6, true);
        int middle = LookCodeColors.bubbles(codes[0], codes[1])[1], shown = Palette.preview(values, true).bubble;
        assertEquals(Integer.toHexString(shown) + " " + Integer.toHexString(middle),
                ToneMath.lch(shown)[0], ToneMath.lch(middle)[0], 0.05);
    }

    @Test
    public void offKeepsInstagramsThreeColors() {
        int[][] codes = codes(LookSettings.STYLE_WALLPAPER, 0xFF2E7D32, false);
        assertArrayEquals(new int[]{0xFFD300C5, 0xFF7638FA, 0xFF4A5DF9}, LookCodeColors.bubbles(codes[0], codes[1]));
    }

    @Test
    public void instagramsStyleLeavesThemToInstagram() {
        int[][] codes = codes(LookSettings.STYLE_INSTAGRAM, 0xFF4A5DF9, true);
        assertNull(LookCodeColors.bubbles(codes[0], codes[1]));
    }

    @Test
    public void theBubblesStopsAreNoColorsOfLiterals() {
        int[][] codes = codes(LookSettings.STYLE_WALLPAPER, 0xFF2E7D32, true);
        assertTrue("a pink literal elsewhere stays pink", Arrays.binarySearch(codes[0], 0xD300C5) < 0);
    }

    @Test
    public void onlyTheDefaultThemeCounts() {
        assertTrue(LookCodeColors.isDefaultGradient(DEFAULT));
        assertTrue(LookCodeColors.isDefaultGradient(Arrays.asList("#d300c5", "#7638fa", "#4a5df9")));
        assertFalse(LookCodeColors.isDefaultGradient(Arrays.asList("648FEB", "9B73F2", "2FA9E4")));
        assertFalse(LookCodeColors.isDefaultGradient(Arrays.asList("D300C5", null, "4A5DF9")));
        assertFalse(LookCodeColors.isDefaultGradient(Collections.singletonList("4A5DF9")));
        assertFalse(LookCodeColors.isDefaultGradient(null));
    }
}
