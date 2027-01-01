package app.southstar21.extension.chrome.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PageFitTest {
    private static final float BAR = 72f, SCREEN = 834f;
    private final PageFit fit = new PageFit();
    private long now = 1000;

    private void look(float y, float content, boolean room) {
        fit.look(new PageScroll(y, 1f, content, room ? SCREEN - BAR : SCREEN), BAR, room, true, now += 100);
    }

    @Test
    public void aLongPageRunsBehindTheBar() {
        for (int i = 0; i < 20; i++) look(0, 5000, false);
        assertFalse(fit.needsRoom());
        assertFalse(fit.barLeaves(false, false, false));
        look(2000, 5000, false);
        assertFalse(fit.barLeaves(true, false, false));
    }

    @Test
    public void theBarLeavesAtTheEndAndIsBackALittleUp() {
        look(5000 - SCREEN, 5000, false);
        assertTrue(fit.barLeaves(true, false, false));
        assertTrue(fit.barLeaves(false, false, false));
        look(5000 - SCREEN - 10, 5000, false);
        assertTrue(fit.barLeaves(true, false, false));
        look(5000 - SCREEN - 40, 5000, false);
        assertFalse(fit.barLeaves(true, false, false));
    }

    @Test
    public void withRoomNothingIsCoveredAtTheEnd() {
        look(5000 - SCREEN, 5000, false);
        assertFalse(fit.barLeaves(false, true, false));
        assertTrue(fit.barLeaves(true, true, false));
    }

    @Test
    public void aPageThatDoesNotScrollGetsRoomButNotWhileItLoads() {
        look(0, SCREEN, false);
        look(0, SCREEN, false);
        assertTrue(fit.waits());
        look(0, 3000, false);
        assertFalse(fit.waits());
        for (int i = 0; i < 8; i++) look(0, SCREEN, false);
        assertTrue(fit.needsRoom());
    }

    /** With the room such a page can be too high for what is left, and must not lose the room again for that. */
    @Test
    public void keepsTheRoomItNeeds() {
        for (int i = 0; i < 9; i++) look(0, SCREEN, false);
        for (int i = 0; i < 20; i++) {
            look(0, SCREEN - 10, true);
            assertTrue(fit.needsRoom());
        }
        look(0, SCREEN + 200, true);
        assertFalse(fit.needsRoom());
    }

    @Test
    public void sizesOnTheWayOfTheAddressBarDoNotCount() {
        for (int i = 0; i < 20; i++) fit.look(new PageScroll(0, 1f, SCREEN, SCREEN), BAR, false, false, now += 100);
        assertFalse(fit.needsRoom());
    }

    @Test
    public void aPageThatIsHeldStillGetsRoomUntilItMoves() {
        PageScroll page = new PageScroll(0, 1f, 5000, SCREEN);
        look(0, 5000, false);
        fit.pushed(page);
        look(0, 5000, true);
        assertTrue(fit.needsRoom());
        look(300, 5000, true);
        assertFalse(fit.needsRoom());
    }

    @Test
    public void pushingAtTheEndMeansNothing() {
        look(5000 - SCREEN, 5000, false);
        fit.pushed(new PageScroll(5000 - SCREEN, 1f, 5000, SCREEN));
        assertFalse(fit.needsRoom());
    }

    @Test
    public void forASiteWithItsOwnBarOursLeavesWithTheAddressBar() {
        look(300, 5000, false);
        fit.fixed();
        assertTrue(fit.needsRoom());
        assertFalse(fit.barLeaves(false, true, false));
        assertTrue(fit.barLeaves(true, true, false));
        fit.forget();
        assertFalse(fit.needsRoom());
    }

    @Test
    public void whereNothingIsCopiedItAlwaysLeaves() {
        look(300, 5000, false);
        assertTrue(fit.barLeaves(true, false, true));
        assertFalse(fit.barLeaves(false, false, true));
    }
}
