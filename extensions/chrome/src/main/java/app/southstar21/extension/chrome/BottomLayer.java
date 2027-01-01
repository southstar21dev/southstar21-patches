package app.southstar21.extension.chrome;

/**
 * The room for the floating bar in Chrome's stack of bottom controls. Pages run on behind the bar, down to the
 * screen's edge, so mostly it isn't there. Only a page that would hide something behind the bar for good gets
 * it: it ends above the bar then, its own fixed buttons included, until it scrolls down and the room leaves
 * together with the address bar.
 * <p>
 * The patch makes this one of Chrome's own layers, by sending that interface's calls to the methods here.
 */
@SuppressWarnings("unused")
public class BottomLayer {
    /** The place Chrome has for a bar of its own: under a bottom address bar, over the gesture area. */
    private static final int TYPE = 7;
    private static final int VISIBLE = 0, HIDDEN = 1;
    /** What a layer does while a page scrolls: leave with the address bar. 1 would stay. */
    private static final int LEAVES = 0;

    private int height;
    private boolean shown;

    /** @return whether Chrome has to be told */
    public final boolean set(int height, boolean shown) {
        if (this.height == height && this.shown == shown) return false;
        this.height = height;
        this.shown = shown;
        return true;
    }

    /** Whether the page has the room now. */
    public final boolean isShown() {
        return layerVisibility() == VISIBLE;
    }

    public final int layerType() {
        return TYPE;
    }

    public final int layerHeight() {
        return height;
    }

    public final int layerVisibility() {
        return shown && height > 0 ? VISIBLE : HIDDEN;
    }

    public final int layerScroll() {
        return LEAVES;
    }

    /** Chrome moved the layer's room. The bar itself stays where it is. */
    public final void layerMoved(int offset) {
    }
}
