package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** How much larger a reel shown as a card gets to fill the screen. */
public class ReelCoverTest {
    @Test
    public void fillsAnUnfoldedPhone() {
        // Galaxy Z Fold 8: the card is 1061 x 1889 on 1248 x 1972.
        assertEquals(1248f / 1061f, ReelsBlur.cover(1061, 1889, 1248, 1972), 0.0001f);
    }

    @Test
    public void goesByTheHeightWhereThatIsMore() {
        assertEquals(1.1f, ReelsBlur.cover(900, 1600, 950, 1760), 0.0001f);
    }

    @Test
    public void leavesACardThatWouldLoseTooMuch() {
        // The same phone turned: a third of the reel would be left.
        assertEquals(1f, ReelsBlur.cover(655, 1165, 1972, 1248), 0f);
    }

    @Test
    public void leavesWhatIsNotPortrait() {
        assertEquals(1f, ReelsBlur.cover(1000, 1250, 1248, 1972), 0f);
        assertEquals(1f, ReelsBlur.cover(0, 0, 1248, 1972), 0f);
    }
}
