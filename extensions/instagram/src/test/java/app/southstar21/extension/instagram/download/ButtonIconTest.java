package app.southstar21.extension.instagram.download;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ButtonIconTest {
    private static final int INK = 0xFFFFFFFF;

    /** One pixel for each letter: # the icon, r another color, + a soft edge, . nothing. */
    private static int gap(String... rows) {
        int w = rows[0].length();
        int[] pixels = new int[w * rows.length];
        for (int i = 0; i < pixels.length; i++) {
            char c = rows[i / w].charAt(i % w);
            pixels[i] = c == '#' ? INK : c == 'r' ? 0xFFFF0000 : c == '+' ? 0x50000000 : 0;
        }
        return ButtonIcon.gap(pixels, w, rows.length);
    }

    @Test
    public void theArrowAndTheLineUnderItComeApart() {
        assertEquals(4, gap("...", ".#.", ".#.", "...", "...", "###", "..."));
    }

    @Test
    public void onePieceStaysOne() {
        assertEquals(0, gap("...", ".#.", "###", "..."));
    }

    @Test
    public void softEdgesAreNoOtherColor() {
        assertEquals(0, gap("+#+", "###"));
    }

    @Test
    public void nothingOrTwoColorsIsNoIcon() {
        assertEquals(-1, gap("...", "..."));
        assertEquals(-1, gap(".#.", "...", "rrr"));
    }
}
