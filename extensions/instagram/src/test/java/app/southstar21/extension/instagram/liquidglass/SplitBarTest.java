package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SplitBarTest {
    private static final float E = 0.01f, GAP = 8, INSET = 10, LEAST = 0.8f;
    private static final int TABS = 4;

    private static SplitBar at(float across, float down, boolean onLeft) {
        SplitBar bar = new SplitBar();
        bar.set(20, 0, 380, 64, GAP, across, down, LEAST, onLeft);
        return bar;
    }

    @Test
    public void restsAsBarGapAndCircle() {
        SplitBar bar = at(0, 0, false);
        assertEquals(20, bar.left, E);
        assertEquals(380, bar.searchRight, E);
        assertEquals(64, bar.searchRight - bar.searchLeft, E);
        assertEquals(GAP, bar.searchLeft - bar.right, E);
        assertEquals(1, bar.others(), E);
    }

    @Test
    public void shutsToACircleAtEachEnd() {
        SplitBar bar = at(1, 1, false);
        assertEquals(20, bar.left, E);
        assertEquals(380, bar.searchRight, E);
        assertEquals(64 * LEAST, bar.right - bar.left, E);
        assertEquals(64 * LEAST, bar.searchRight - bar.searchLeft, E);
        assertEquals(64 * LEAST, bar.bottom - bar.top, E);
        assertEquals(64, bar.bottom, E);
        assertEquals(0, bar.others(), E);
        for (int i = 0; i < TABS; i++) assertEquals(bar.middle(), bar.tab(i, TABS, INSET), E);
    }

    @Test
    public void rightToLeftIsTheMirror() {
        for (float t : new float[]{0f, 0.4f, 1f}) {
            SplitBar one = at(t, t, false), other = at(t, t, true);
            assertEquals(400 - one.left, other.right, E);
            assertEquals(400 - one.right, other.left, E);
            assertEquals(400 - one.searchLeft, other.searchRight, E);
            for (int i = 0; i < TABS; i++) {
                assertEquals(400 - one.tab(i, TABS, INSET), other.tab(TABS - 1 - i, TABS, INSET), E);
            }
        }
    }

    /** Jelly mode swings past both ends, and has a width and a height of its own. */
    @Test
    public void piecesNeverTouchNorTurnInsideOut() {
        for (float across = -0.25f; across <= 1.25f; across += 0.05f) {
            for (float down = -0.25f; down <= 1.25f; down += 0.05f) {
                for (boolean onLeft : new boolean[]{false, true}) {
                    SplitBar bar = at(across, down, onLeft);
                    float gap = onLeft ? bar.left - bar.searchRight : bar.searchLeft - bar.right;
                    assertTrue("gap " + gap + " at " + across + ", " + down, gap > 0);
                    assertTrue(bar.right - bar.left >= bar.bottom - bar.top - E);
                }
            }
        }
    }

    @Test
    public void tabsStayInTheBar() {
        for (float t = 0; t <= 1; t += 0.1f) {
            SplitBar bar = at(t, t, false);
            for (int i = 0; i < TABS; i++) {
                float x = bar.tab(i, TABS, INSET);
                assertTrue(x > bar.left && x < bar.right);
            }
        }
    }

    @Test
    public void selectionGoesRoundOnItsWayToSearch() {
        for (boolean onLeft : new boolean[]{false, true}) {
            for (float t : new float[]{0f, 1f}) {
                SplitBar bar = at(t, t, onLeft);
                int last = onLeft ? 0 : TABS - 1, first = TABS - 1 - last;
                assertEquals(0, bar.toSearch(bar.tab(first, TABS, INSET), TABS, INSET), E);
                assertEquals(0, bar.toSearch(bar.tab(last, TABS, INSET), TABS, INSET), E);
                assertEquals(1, bar.toSearch(bar.searchMiddle(), TABS, INSET), E);
            }
        }
    }
}
