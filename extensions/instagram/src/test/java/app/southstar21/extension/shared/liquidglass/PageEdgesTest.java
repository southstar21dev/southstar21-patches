package app.southstar21.extension.shared.liquidglass;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.RectF;

import org.junit.Test;

public class PageEdgesTest {
    /** The page as a recording sees it, {@code side} px of room at each side of the bar and {@code pad} recorded. */
    private static RectF page(float side, float pad, float w) {
        RectF page = new RectF();
        page.left = pad - side;
        page.right = w - pad + side;
        page.top = -1000f;
        page.bottom = 1000f;
        return page;
    }

    @Test
    public void nothingToDoWhileTheGlassStaysOnThePage() {
        assertFalse(PageEdges.past(page(66f, 102f, 1000f), 1000, 400, 102f - 24f));
        assertFalse(PageEdges.past(page(24f, 24f, 1000f), 1000, 400, 0f));
    }

    @Test
    public void aBarAtTheScreensEdgeReachesPastIt() {
        assertTrue(PageEdges.past(page(0f, 24f, 1000f), 1000, 400, 0f));
        assertTrue(PageEdges.past(page(10f, 102f, 1000f), 1000, 400, 102f - 24f));
    }

    @Test
    public void roundingDoesnt() {
        assertFalse(PageEdges.past(page(23.4f, 24f, 1000f), 1000, 400, 0f));
    }
}
