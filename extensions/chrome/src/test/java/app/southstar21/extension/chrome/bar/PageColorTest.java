package app.southstar21.extension.chrome.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class PageColorTest {
    private final PageColor page = new PageColor();

    private static int[] all(int color) {
        int[] pixels = new int[4000];
        Arrays.fill(pixels, color);
        return pixels;
    }

    @Test
    public void startsWithThePagesColor() {
        assertEquals(0, page.get());
        assertFalse(page.look(all(0xFFFAFAFA)));
        assertEquals(0xFFFAFAFA, page.get());
    }

    @Test
    public void textDoesNotChangeIt() {
        int[] pixels = all(0xFFFFFFFF);
        for (int i = 0; i < pixels.length; i += 3) pixels[i] = 0xFF202122;
        page.look(pixels);
        assertEquals(0xFFFFFFFF, page.get());
    }

    @Test
    public void easesToAnotherColorAndArrives() {
        page.look(all(0xFFFFFFFF));
        assertTrue(page.look(all(0xFF101010)));
        int first = page.get() & 0xFF;
        assertTrue(first < 0xFF && first > 0x10);
        for (int i = 0; i < 40 && page.look(all(0xFF101010)); i++) assertEquals(0xFF, page.get() >>> 24);
        assertEquals(0xFF101010, page.get());
    }

    @Test
    public void nothingToLookAt() {
        assertFalse(page.look(new int[0]));
        assertEquals(0, page.get());
    }
}
