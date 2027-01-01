package app.southstar21.extension.youtubemusic.home;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** How many items are above the first one on screen, from what a list says. */
public class TopShelfSpaceTest {
    /** What a list says with this many items above. */
    private static int says(int before, int height, int shown) {
        return Math.round(before * ((float) height / shown));
    }

    @Test
    public void theListsGuessGivesTheItemsAboveBack() {
        for (int before = 0; before <= 40; before++) {
            for (int shown = 1; shown <= 8; shown++) {
                for (int height = 500; height <= 6000; height += 137) {
                    assertEquals(before, TopShelfSpace.itemsBefore(says(before, height, shown), height, shown));
                }
            }
        }
    }

    @Test
    public void nothingOnScreenSaysNothing() {
        assertEquals(-1, TopShelfSpace.itemsBefore(100, 0, 2));
        assertEquals(-1, TopShelfSpace.itemsBefore(100, 500, 0));
    }
}
