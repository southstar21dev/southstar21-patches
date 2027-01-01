package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SongSkipTest {
    private final SongSkip skip = new SongSkip();

    @Test
    public void staysOnPauseWhileTheNextSongLoads() {
        skip.start(true, 1000);
        assertTrue(skip.playing(true, 1100));
        assertTrue(skip.playing(false, 1400));
        assertTrue(skip.playing(true, 2300));
        // The new song plays: pausing it from elsewhere shows at once.
        assertFalse(skip.playing(false, 2400));
    }

    @Test
    public void believesTheSessionWithoutASkipOrAfterAWhile() {
        assertFalse(skip.playing(false, 1000));
        assertTrue(skip.playing(true, 1000));
        skip.start(true, 1000);
        assertFalse(skip.playing(false, 1000 + SongSkip.LOADING_MS));
    }

    @Test
    public void aSkipWhilePausedShowsWhatTheSessionSays() {
        skip.start(false, 1000);
        assertFalse(skip.playing(false, 1100));
        assertTrue(skip.playing(true, 1200));
    }

    @Test
    public void pausingWhileItLoadsShowsAtOnce() {
        skip.start(true, 1000);
        assertTrue(skip.playing(false, 1300));
        skip.toggled();
        assertFalse(skip.playing(false, 1400));
    }

    @Test
    public void readsMoreOftenUntilTheTitleIsThere() {
        assertEquals(500, skip.readIn(1000));
        skip.start(true, 1000);
        assertEquals(100, skip.readIn(1200));
        skip.titled();
        assertEquals(500, skip.readIn(1300));
        skip.start(true, 2000);
        assertEquals(500, skip.readIn(2000 + SongSkip.TITLE_MS));
    }
}
