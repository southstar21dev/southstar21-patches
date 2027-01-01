package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Letting go of the mini player on its way down: closed, or back in its place. */
public class ClosePlayerTest {
    private static final float DENSITY = 3f;

    private static boolean closes(float dp, float dpPerSecond) {
        return ClosePlayer.closes(dp * DENSITY, dpPerSecond * DENSITY, DENSITY);
    }

    @Test
    public void farEnoughOrFlungCloses() {
        assertTrue(closes(41, 0));
        assertTrue(closes(5, 600));
    }

    @Test
    public void aShortSlowPullStays() {
        assertFalse(closes(39, 100));
        assertFalse(closes(0, 600));
    }

    @Test
    public void flungBackUpStays() {
        assertFalse(closes(90, -600));
    }
}
