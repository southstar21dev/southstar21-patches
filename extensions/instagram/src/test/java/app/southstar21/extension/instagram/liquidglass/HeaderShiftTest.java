package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.instagram.liquidglass.HeaderBlurController.TopShift;

public class HeaderShiftTest {
    private static final int INSET = 63;

    /** The list's space above its first item, and the height up to which a first item counts as the stories. */
    private static final int PADDING = 300, LOW = 600;

    @Test
    public void overTheTopOfTheFeedTheTitleKeepsItsColor() {
        // Scrolled by a few px only, the space above the stories still behind it.
        assertTrue(HeaderBlurController.feedTop(180, 290, 0, PADDING, 10, LOW));
        // The stories themselves.
        assertTrue(HeaderBlurController.feedTop(180, 100, 440, PADDING, 200, LOW));
    }

    @Test
    public void overPostsItTurnsWhite() {
        // The first post, right under the stories.
        assertFalse(HeaderBlurController.feedTop(180, -200, 1600, PADDING, 500, LOW));
        assertFalse(HeaderBlurController.feedTop(180, 150, 1900, PADDING, 9000, LOW));
        // Between two posts, and a list that doesn't say where it is.
        assertFalse(HeaderBlurController.feedTop(180, -900, 0, PADDING, 4000, LOW));
        assertFalse(HeaderBlurController.feedTop(180, 100, 440, PADDING, -1, LOW));
    }

    @Test
    public void movingOnlyTheContainerLeavesTheScrollAlone() {
        assertFalse(TopShift.needsCorrection(0, false, true));
        assertFalse(TopShift.needsCorrection(0, false, false));
        assertFalse(TopShift.needsCorrection(0, true, false));
    }

    @Test
    public void paddingPutBackMidListLeavesTheScrollAlone() {
        assertFalse(TopShift.needsCorrection(INSET, false, false));
    }

    @Test
    public void aNewInsetAndAListAtItsTopAreCorrected() {
        assertTrue(TopShift.needsCorrection(INSET, true, false));
        assertTrue(TopShift.needsCorrection(-INSET, true, false));
        assertTrue(TopShift.needsCorrection(INSET, false, true));
    }

    @Test
    public void thePaddingsOwnDriftIsScrolledBack() {
        assertEquals(-INSET, TopShift.correction(-INSET, INSET, INSET));
        assertEquals(INSET, TopShift.correction(INSET, -INSET, 500));
        assertEquals(0, TopShift.correction(0, INSET, INSET));
    }

    @Test
    public void aSwipeMeanwhileIsNotUndone() {
        assertEquals(-INSET, TopShift.correction(-INSET - 400, INSET, 1000));
        assertEquals(0, TopShift.correction(400, INSET, 1000));
        assertEquals(INSET, TopShift.correction(INSET + 400, -INSET, 1000));
    }

    @Test
    public void theListIsNeverPulledPastItsTop() {
        assertEquals(-20, TopShift.correction(-INSET, INSET, 20));
        assertEquals(0, TopShift.correction(-INSET, INSET, 0));
        // Room that can't be read: the padding's own drift still goes back.
        assertEquals(-INSET, TopShift.correction(-INSET, INSET, -1));
    }
}
