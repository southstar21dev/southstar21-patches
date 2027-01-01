package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import app.southstar21.extension.shared.liquidglass.SideBar;

/** The quarter turn that stands the bar at the side: where its points end up. */
public class SideBarTest {
    /** Where a view's point lands, turned by 90 degrees either way around the pivot. */
    private static float[] turned(float x, float y, float[] pivot, boolean right) {
        float dx = x - pivot[0], dy = y - pivot[1];
        return right ? new float[]{pivot[0] + dy, pivot[1] - dx} : new float[]{pivot[0] - dy, pivot[1] + dx};
    }

    @Test
    public void bottomMiddleGoesToTheEdge() {
        float[] pivot = new float[2];
        for (boolean right : new boolean[]{false, true}) {
            SideBar.pivot(1038, 180, right ? 2076 : 0, -900, right, pivot);
            float[] at = turned(1038, 180, pivot, right);
            assertEquals(right ? 2076 : 0, at[0], 0.01f);
            assertEquals(-900, at[1], 0.01f);
            // The bar's top is towards the page.
            assertEquals(right ? 2076 - 180 : 180, turned(1038, 0, pivot, right)[0], 0.01f);
            // The first tab is above the last: left to right on the left, right to left on the right.
            float first = turned(right ? 1500 : 500, 90, pivot, right)[1];
            float last = turned(right ? 500 : 1500, 90, pivot, right)[1];
            assertEquals(1000, last - first, 0.01f);
        }
    }

    @Test
    public void directionsFollowTheTurn() {
        // Down the screen is along the bar clockwise, and against it the other way.
        assertEquals(1f, SideBar.alongX(0f, 1f, 90f), 0f);
        assertEquals(-1f, SideBar.alongX(0f, 1f, -90f), 0f);
        assertEquals(1f, SideBar.alongY(0f, 1f, 0f), 0f);
        // Out of the screen's left edge is the clockwise bar's bottom.
        assertEquals(1f, SideBar.alongY(-1f, 0f, 90f), 0f);
        assertEquals(1f, SideBar.alongY(1f, 0f, -90f), 0f);
    }
}
