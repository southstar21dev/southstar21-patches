package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

/** A bar of buttons only has no selection: the pressed button gives instead. One tab, and it's as ever. */
public class ButtonsOnlyTest {
    private static final long FRAME = 8_333_333L;

    private final BarTab home = new BarTab("home", "Home", null), menu = new BarTab("menu", "Menu", null).button(),
            create = new BarTab("create", "Create", null).button();
    private final ButtonGive give = new ButtonGive(new android.view.View(null));
    private long now = 1;

    @Test
    public void onlyWithoutASingleTab() {
        assertTrue(BarTab.areButtons(Arrays.asList(menu, create)));
        assertFalse(BarTab.areButtons(Arrays.asList(menu, home, create)));
        assertFalse(BarTab.areButtons(Arrays.asList(menu, create, home)));
        assertFalse(BarTab.areButtons(Collections.singletonList(home)));
        assertFalse(BarTab.areButtons(Collections.emptyList()));
    }

    @Test
    public void whatChangesAboutAButtonLeavesItOne() {
        assertTrue(BarTab.areButtons(Collections.singletonList(menu.badge(3).progress(0.5f).spoken("More"))));
        assertFalse(BarTab.areButtons(Collections.singletonList(home.badge(3).progress(0.5f).spoken("Start"))));
    }

    @Test
    public void restsUntilPressed() {
        steps(5);
        assertEquals(1f, give.iconScale(), 0f);
        assertEquals(0f, give.lightRadius(3f), 0f);
    }

    @Test
    public void dipsUnderTheFingerAndGoesBackToWhereItWas() {
        give.press(true, 300f);
        steps(120);
        assertTrue(give.iconScale() < 0.9f);
        assertTrue(give.lightRadius(3f) > 50f);
        give.press(false, 0f);
        steps(240);
        assertEquals(1f, give.iconScale(), 0.001f);
        assertEquals(0f, give.lightRadius(3f), 0f);
    }

    @Test
    public void aTapShorterThanAFrameStillShows() {
        give.press(true, 300f);
        give.press(false, 0f);
        float least = 1f;
        for (int i = 0; i < 240; i++) {
            steps(1);
            least = Math.min(least, give.iconScale());
        }
        assertTrue(least < 0.9f);
        assertEquals(1f, give.iconScale(), 0.001f);
    }

    /** The most a spring swings past where it goes, on the lowest bar there is. */
    @Test
    public void theLightNeverReachesTheEdges() {
        float density = 3f, bar = 48 * density;
        give.press(true, bar);
        for (int i = 0; i < 240; i++) {
            steps(1);
            assertTrue(give.lightRadius(density) <= bar / 2f - 3 * density);
            assertTrue(give.lightRadius(density) <= 24 * density);
        }
    }

    @Test
    public void noMotionWithAnimationsOff() {
        give.press(true, 300f);
        give.step(now += FRAME, false);
        assertEquals(0.86f, give.iconScale(), 0.001f);
        give.press(false, 0f);
        give.step(now += FRAME, false);
        assertEquals(1f, give.iconScale(), 0f);
    }

    /** Pressed, and the bar went away under the finger (the tab switcher). */
    @Test
    public void isAtRestWhenItComesBack() {
        give.press(true, 300f);
        steps(60);
        give.press(false, 0f);
        steps(1);
        now += 1_000_000_000L;
        steps(1);
        assertEquals(1f, give.iconScale(), 0f);
    }

    private void steps(int n) {
        for (int i = 0; i < n; i++) give.step(now += FRAME, true);
    }
}
