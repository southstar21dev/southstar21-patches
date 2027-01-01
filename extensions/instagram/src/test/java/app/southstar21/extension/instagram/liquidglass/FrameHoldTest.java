package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class FrameHoldTest {
    @Test
    public void aLayoutThatSettlesIsHeldUntilItHas() {
        FrameHold hold = new FrameHold();
        assertTrue(hold.hold(true, 1));
        assertTrue(hold.hold(true, 2));
        assertFalse(hold.hold(false, 3));
    }

    @Test
    public void aFightOnEveryFrameStopsBeingHeld() {
        FrameHold hold = new FrameHold();
        int held = 0, row = 0, longest = 0;
        for (int frame = 0; frame < 1000; frame++) {
            boolean now = hold.hold(true, frame);
            if (now) held++;
            row = now ? row + 1 : 0;
            longest = Math.max(longest, row);
        }
        assertEquals(FrameHold.IN_ALL, held);
        assertEquals(FrameHold.IN_A_ROW, longest);
    }

    /** The listener registered twice: the second call finds nothing changed (#188). */
    @Test
    public void aSecondCallInTheFrameDoesNotStartOver() {
        FrameHold hold = new FrameHold();
        int held = 0;
        for (int frame = 0; frame < 1000; frame++) {
            boolean first = hold.hold(true, frame);
            // The frame's draw is already off, or on: the second call agrees.
            assertEquals(first, hold.hold(false, frame));
            if (first) held++;
        }
        assertEquals(FrameHold.IN_ALL, held);
    }

    @Test
    public void aSecondCallThatMovesSomethingCountsOnce() {
        FrameHold hold = new FrameHold();
        assertFalse(hold.hold(false, 1));
        assertTrue(hold.hold(true, 1));
        assertTrue(hold.hold(true, 1));
        assertTrue(hold.hold(true, 2));
        assertFalse(hold.hold(true, 3));
    }

    @Test
    public void aFightEveryOtherFrameStopsBeingHeldToo() {
        FrameHold hold = new FrameHold();
        int held = 0;
        for (int frame = 0; frame < 1000; frame++) if (hold.hold(frame % 2 == 0, frame)) held++;
        assertEquals(FrameHold.IN_ALL, held);
    }

    @Test
    public void aCalmLayoutIsHeldAgainNextTime() {
        FrameHold hold = new FrameHold();
        int frame = 0;
        while (frame < 50) hold.hold(true, frame++);
        assertFalse(hold.hold(true, frame++));
        for (int i = 0; i < FrameHold.CALM; i++) assertFalse(hold.hold(false, frame++));
        assertTrue(hold.hold(true, frame));
    }
}
