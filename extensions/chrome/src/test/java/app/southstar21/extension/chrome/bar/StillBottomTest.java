package app.southstar21.extension.chrome.bar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Random;

public class StillBottomTest {
    private static final int WIDTH = 100, HEIGHT = 60, FROM = 20, WHITE = 0xFFFFFFFF, INK = 0xFF222222;
    private final StillBottom still = new StillBottom();
    /** A page with lines of something like text. */
    private final boolean[][] page = new boolean[4000][WIDTH];

    public StillBottomTest() {
        Random random = new Random(7);
        for (int y = 0; y < page.length; y++) {
            if (y % 8 < 4) for (int x = 5; x < 95; x++) page[y][x] = random.nextInt(3) == 0;
        }
    }

    private int[] copy(int scroll) {
        int[] out = new int[WIDTH * HEIGHT];
        for (int y = 0; y < HEIGHT; y++) for (int x = 0; x < WIDTH; x++) out[y * WIDTH + x] = page[y + scroll][x] ? INK : WHITE;
        return out;
    }

    /** A site's bar from {@code top} down, with words in it. */
    private static int[] withBar(int[] copy, int top) {
        for (int y = top; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) copy[y * WIDTH + x] = (y - top) % 20 > 5 && (y - top) % 20 < 12 && x % 25 > 8 && x % 25 < 17 ? INK : WHITE;
        }
        return copy;
    }

    private int found(int copies, int step, int bar, long every) {
        int found = 0;
        for (int i = 0; i < copies; i++) {
            int[] copy = copy(i * step);
            if (bar >= 0) withBar(copy, bar);
            if (still.look(copy, WIDTH, FROM, i * step, i * every)) found++;
        }
        return found;
    }

    @Test
    public void aPageThatOnlyScrollsHasNothingThatStays() {
        assertEquals(0, found(200, 13, -1, 16));
    }

    @Test
    public void linesThatComeByAgainDoNotStay() {
        assertEquals(0, found(200, 16, -1, 16));
    }

    @Test
    public void aSitesOwnBarIsFoundWithinAFewCopies() {
        assertEquals(1, found(StillBottom.STEPS + 1, 13, 30, 16));
    }

    @Test
    public void soIsOneHigherThanTheCopyWithTimeAsTheWitness() {
        assertEquals(0, found(StillBottom.STEPS + 1, 13, 0, 16));
        still.forget();
        assertEquals(1, found(StillBottom.STEPS + 1, 13, 0, StillBottom.LATER_MS));
    }

    @Test
    public void whileThePageRestsNothingCounts() {
        assertEquals(0, found(100, 0, 30, 500));
    }

    /** The copies lag behind on a busy phone: the same picture again, though the page has moved. */
    @Test
    public void anOldCopyIsNoProof() {
        int found = 0;
        for (int i = 0; i < 9; i++) if (still.look(copy(0), WIDTH, FROM, i * 13, i * 16L)) found++;
        assertEquals(0, found);
    }

    @Test
    public void plainGroundIsNothing() {
        for (boolean[] row : page) java.util.Arrays.fill(row, false);
        assertEquals(0, found(100, 13, -1, 200));
    }
}
