package app.southstar21.extension.chrome;

import android.graphics.Rect;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Counts the bar as part of what covers a web page at the bottom, next to the gesture handle. A site that is
 * made for screens without a frame ({@code viewport-fit=cover}) asks for that and keeps its own buttons above
 * it, while its background runs on behind the bar. Chrome doesn't tell other sites.
 */
public final class SafeArea {
    private static final class Edges {
        /** What Chrome told last, or null before it did. */
        Rect chrome;
        int bar;
    }

    private static final Map<Object, Edges> PAGES = new WeakHashMap<>();

    private SafeArea() {
    }

    /** @param bar how much of the page's bottom the bar covers besides, in the page's own pixels */
    public static void set(Object web, int bar) {
        Edges edges = of(web);
        if (edges.bar == bar) return;
        edges.bar = bar;
        // Comes back here, and gets the bar's part on the way (see with).
        if (edges.chrome != null) Bridge.safeArea(web, edges.chrome);
    }

    static Rect with(Object web, Rect insets) {
        if (web == null || insets == null) return insets;
        Edges edges = of(web);
        edges.chrome = insets;
        return edges.bar == 0 ? insets : new Rect(insets.left, insets.top, insets.right, insets.bottom + edges.bar);
    }

    private static Edges of(Object web) {
        Edges edges = PAGES.get(web);
        if (edges == null) PAGES.put(web, edges = new Edges());
        return edges;
    }
}
