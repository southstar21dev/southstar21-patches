package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class HeldMessageBlurTest {
    @Test
    public void sharedAreaIsWhatBothCover() {
        assertEquals(50, HeldMessageBlur.shared(0, 0, 10, 10, 5, 0, 20, 10));
        assertEquals(100, HeldMessageBlur.shared(0, 0, 10, 10, -5, -5, 20, 20));
        assertEquals(0, HeldMessageBlur.shared(0, 0, 10, 10, 10, 0, 20, 10));
        // Apart both ways: two negative sides don't make an area.
        assertEquals(0, HeldMessageBlur.shared(0, 0, 10, 10, 20, 20, 30, 30));
    }

    @Test
    public void fadeEndsWhereItGoesAndCanTurnBack() {
        assertEquals(0f, HeldMessageBlur.faded(0f, 1f, 0), 0f);
        assertEquals(1f, HeldMessageBlur.faded(0f, 1f, 180), 0f);
        assertEquals(1f, HeldMessageBlur.faded(0f, 1f, 100_000_000L), 0f);
        float half = HeldMessageBlur.faded(0f, 1f, 90);
        assertTrue(half > 0.5f && half < 1f);
        assertEquals(half, HeldMessageBlur.faded(half, 0f, 0), 0f);
        assertEquals(0f, HeldMessageBlur.faded(half, 0f, 180), 0f);
    }
}
