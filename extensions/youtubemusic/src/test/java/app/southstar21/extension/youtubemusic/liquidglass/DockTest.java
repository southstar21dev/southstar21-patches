package app.southstar21.extension.youtubemusic.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** The docked player sits in the middle of the tab bar's pill, however tall that is. */
public class DockTest {
    @Test
    public void theDockedGlassIsInTheMiddleOfThePill() {
        for (int height = 48; height <= 96; height++) {
            float above = Dock.belowPillTopDp(height), below = height - Dock.WIDTH_DP - above;
            assertEquals(below, above, 0f);
        }
    }

    /** So the pill's top, which the song bar keeps its gap to, is above that glass on a taller pill. */
    @Test
    public void aTallerPillStartsAboveTheGlass() {
        assertEquals(0f, Dock.belowPillTopDp(64), 0f);
        assertEquals(5f, Dock.belowPillTopDp(74), 0f);
        assertEquals(-6.5f, Dock.belowPillTopDp(51), 0f);
    }

    /** 8dp to whichever is higher, the pill or the album art beside it. */
    @Test
    public void theSongBarKeepsItsGapToTheTallerOfBarAndArt() {
        for (int height = 48; height <= 96; height++) {
            float artAbovePill = Math.max(0f, (Dock.WIDTH_DP - height) / 2f);
            assertEquals(8f + artAbovePill, Dock.songGapDp(height, 1f), 0f);
            // With the art in the song bar or hidden there is only the pill.
            assertEquals(8f, Dock.songGapDp(height, 0f), 0f);
        }
    }
}
