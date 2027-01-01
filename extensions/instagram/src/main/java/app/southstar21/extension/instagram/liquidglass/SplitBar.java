package app.southstar21.extension.instagram.liquidglass;

/**
 * The bar with Search on its own ("Search on its own"): where its two pieces are. The other tabs share
 * the bar, and Search has a round piece at the bar's end, as wide as the bar is high. Shrunk, the bar
 * closes over its open tab at its own end and Search stays at the other. Plain numbers in px.
 */
final class SplitBar {
    static final float GAP_DP = 8;
    /** Tabs narrower than this would be too close together: Search stays in the bar then. */
    static final float LEAST_TAB_DP = 40;

    /** The bar with the other tabs, and Search's piece. Both stand on {@link #bottom}. */
    float left, right, top, bottom, searchLeft, searchRight;
    /** How shut the bar is over its open tab, 0 to 1. */
    float shut;
    private float restLeft, restRight;

    /** What Search takes of the room for both, {@code height} high. */
    static float taken(float height, float gap) {
        return height + gap;
    }

    /**
     * @param l      the room for both, from here to {@code r}
     * @param across how shrunk it is, 0 to 1 and a little past either in Jelly mode
     * @param down   the same for the height
     * @param least  the height's share that is left of it when shrunk
     * @param onLeft Search is at the left end, in right to left languages
     */
    void set(float l, float t, float r, float b, float gap, float across, float down, float least, boolean onLeft) {
        float full = b - t, height = full * (1f - (1f - least) * down);
        float rest = Math.max(full, r - l - taken(full, gap));
        // Swinging past full size it never reaches Search, nor past shut is it less than round.
        float width = Math.max(height, Math.min(rest + gap / 2f, rest + (full * least - rest) * across));
        bottom = b;
        top = b - height;
        restLeft = onLeft ? r - rest : l;
        restRight = restLeft + rest;
        left = onLeft ? r - width : l;
        right = left + width;
        searchLeft = onLeft ? l : r - height;
        searchRight = searchLeft + height;
        shut = Math.max(0f, Math.min(1f, across));
    }

    float middle() {
        return (left + right) / 2f;
    }

    float searchMiddle() {
        return (searchLeft + searchRight) / 2f;
    }

    /** The room each of {@code n} tabs has in the bar at rest. */
    float slot(int n, float inset) {
        return (restRight - restLeft - 2 * inset) / Math.max(1, n);
    }

    /** The middle of tab {@code i} of {@code n} from the left: all of them go to the bar's as it shuts. */
    float tab(int i, int n, float inset) {
        float open = restLeft + inset + (i + 0.5f) * slot(n, inset);
        return open + (middle() - open) * shut;
    }

    /** How far {@code x} is on its way from the bar's last tab, the one beside Search, to Search: 0 to 1. */
    float toSearch(float x, int n, float inset) {
        boolean onLeft = searchLeft < left;
        float from = tab(onLeft ? 0 : n - 1, n, inset), way = searchMiddle() - from;
        return way == 0f ? 0f : Math.max(0f, Math.min(1f, (x - from) / way));
    }

    /** How much shows of a tab that isn't the open one: gone halfway, before the bar closes over it. */
    float others() {
        return Math.max(0f, 1f - 2f * shut);
    }
}
