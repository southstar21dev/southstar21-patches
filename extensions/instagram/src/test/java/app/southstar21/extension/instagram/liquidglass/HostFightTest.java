package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.instagram.liquidglass.HeaderBlurController.TopShift;

import android.view.View;
import android.view.ViewGroup;

public class HostFightTest {
    @Test
    public void aConstantFightIsGivenUpForGood() {
        HostFight fight = new HostFight();
        int frames = 0;
        while (!fight.lost() && frames < 1000) {
            fight.look(true);
            frames++;
        }
        assertEquals(HostFight.LIMIT / HostFight.COST, frames);
        for (int i = 0; i < 1000; i++) fight.look(false);
        assertTrue(fight.lost());
    }

    /** The listener registered twice: every other look finds our value still there. */
    @Test
    public void aSecondLookInTheFrameDoesNotStartOver() {
        HostFight fight = new HostFight();
        int frames = 0;
        while (!fight.lost() && frames < 1000) {
            fight.look(true);
            fight.look(false);
            frames++;
        }
        assertTrue("gave up after " + frames, frames <= 20);
    }

    @Test
    public void theOddResetIsPutRight() {
        HostFight fight = new HostFight();
        for (int i = 0; i < 100_000; i++) fight.look(i % 10 == 0);
        assertFalse(fight.lost());
    }

    @Test
    public void onlyTheAppsOwnValueIsAFight() {
        assertTrue(HostFight.putBack(0, -63, 0));
        assertFalse(HostFight.putBack(-63, -63, 0));
        assertFalse("the topic pills moving the list", HostFight.putBack(-20, -63, 0));
        assertFalse("nothing set yet", HostFight.putBack(0, Integer.MIN_VALUE, 0));
        assertFalse("nothing to undo", HostFight.putBack(0, 0, 0));
    }

    /** A list whose app puts the padding or the container's margin back before each frame. */
    private static final class FakeView extends View {
        final ViewGroup.MarginLayoutParams params = new ViewGroup.MarginLayoutParams(0, 0);
        int top;

        FakeView() {
            super(null);
        }

        @Override
        public ViewGroup.LayoutParams getLayoutParams() {
            return params;
        }

        @Override
        public int getPaddingTop() {
            return top;
        }

        @Override
        public void setPadding(int left, int top, int right, int bottom) {
            this.top = top;
        }
    }

    @Test
    public void aListTheAppKeepsPuttingBackIsLeftAlone() {
        for (boolean margin : new boolean[]{true, false}) {
            for (int calls = 1; calls <= 2; calls++) {
                FakeView container = new FakeView(), list = new FakeView();
                container.params.topMargin = 10;
                list.top = 5;
                TopShift shift = new TopShift(container, list);
                int changed = 0;
                for (int frame = 0; frame < 1000; frame++) {
                    if (margin) container.params.topMargin = 10;
                    else list.top = 5;
                    boolean any = false;
                    for (int call = 0; call < calls; call++) any |= shift.apply(63);
                    if (any) changed++;
                }
                assertTrue("changed on " + changed + " frames", changed <= 25);
                assertEquals(10, container.params.topMargin);
                assertEquals(5, list.top);
            }
        }
    }

    @Test
    public void aListLeftAloneByTheAppStaysShifted() {
        FakeView container = new FakeView(), list = new FakeView();
        TopShift shift = new TopShift(container, list);
        assertTrue(shift.apply(63));
        for (int frame = 0; frame < 1000; frame++) {
            // Explore's topic pills: the container moves on as the page scrolls.
            if (frame < 500) container.params.topMargin = -frame - 100;
            assertEquals(frame < 500, shift.apply(63));
        }
        assertEquals(-599 - 63, container.params.topMargin);
        assertEquals(63, list.top);
    }
}
