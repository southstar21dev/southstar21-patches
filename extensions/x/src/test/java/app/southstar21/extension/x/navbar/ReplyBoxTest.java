package app.southstar21.extension.x.navbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ReplyBoxTest {
    private static final float NEAR = 0.001f;

    @Test
    public void isAsSmallAsTheBar() {
        ReplyBox.Size size = ReplyBox.size(0.8f, 1f, 200);
        assertEquals(0.8f, size.scale, NEAR);
        // The bar's top came down by a fifth of its height.
        assertEquals(40f, size.down, NEAR);
    }

    @Test
    public void staysWholeWithoutAShare() {
        ReplyBox.Size size = ReplyBox.size(0.8f, 0f, 200);
        assertEquals(1f, size.scale, NEAR);
        assertEquals(0f, size.down, NEAR);
    }

    @Test
    public void keepsItsDistanceFromTheBar() {
        // Drawn around its middle at 0.8, a box 100 px high ends 10 px higher than it did. The bar is 40 px lower.
        assertEquals(50f, ReplyBox.lowered(ReplyBox.size(0.8f, 1f, 200), 100), NEAR);
    }

    @Test
    public void beginsWhereItBelongs() {
        assertEquals(0f, ReplyBox.step(-1f, 0f, 5), NEAR);
        assertEquals(1f, ReplyBox.step(-1f, 1f, 5), NEAR);
    }

    @Test
    public void growsAndShrinksInSteps() {
        float once = ReplyBox.step(1f, 0f, 16);
        assertTrue(once > 0.8f && once < 1f);
        assertEquals(0f, ReplyBox.step(0.05f, 0f, 16), NEAR);
        assertEquals(1f, ReplyBox.step(0.95f, 1f, 16), NEAR);
    }
}
