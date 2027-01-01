package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class MenuGlassTest {
    private static int[] span(int at, int size, float blur, float scale, int pixels) {
        int[] out = new int[2];
        MenuGlass.span(at, size, blur, scale, pixels, out);
        return out;
    }

    @Test
    public void coversTheMenuAndWhatTheBlurReaches() {
        // 600 to 1200 px of a 3000 px window, with 60 px of blur around it: 540 to 1260.
        assertArrayEquals(new int[]{90, 210}, span(600, 600, 60, 6, 500));
        assertArrayEquals("whole pixels, outwards", new int[]{89, 211}, span(599, 602, 60, 6, 500));
    }

    @Test
    public void staysInThePicture() {
        assertArrayEquals(new int[]{0, 110}, span(0, 600, 60, 6, 500));
        assertArrayEquals(new int[]{390, 500}, span(2400, 600, 60, 6, 500));
    }

    @Test
    public void alwaysHasAPixel() {
        assertArrayEquals("off the end", new int[]{499, 500}, span(9000, 600, 60, 6, 500));
        assertArrayEquals("off the start", new int[]{0, 1}, span(-9000, 600, 60, 6, 500));
    }
}
