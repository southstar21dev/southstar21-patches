package app.southstar21.extension.instagram.compat;

import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;

/**
 * HushGram's frosted bands (Frosted edges on Home, Search and Activity, and the one See-through top
 * bar puts under Messages' and a profile's bar): where they are drawn and what they blur.
 * <p>
 * They are drawn on the page, which the glass records, and record every view under a bar. Mostly
 * that's the tab bar, but on Activity it can be Instagram's top bar, which lies over the tab bar too:
 * the tab bar and its glass are then in the bands' recording, and each draws the other. Read from
 * HushGram's own fields before a frame is drawn, as its bands come and go between two frames.
 */
public final class HushGramBands {
    private static final String CLASS = "app.hushgram.extension.instagram.misc.GlassScreens";

    private static boolean looked;
    /** The bands, null while there are none, and weak references to the page and the bar. */
    private static Field bands, page, bar;

    private HushGramBands() {
    }

    private static boolean known() {
        if (!looked) {
            looked = true;
            try {
                if (!HushGram.installed()) return false;
                Class<?> c = Class.forName(CLASS, false, HushGramBands.class.getClassLoader());
                bands = field(c, "bands");
                page = field(c, "bandsHost");
                bar = field(c, "bandsBar");
            } catch (Throwable t) {
                // Another version of it: only the settings say something then (see Yields).
                bands = null;
            }
        }
        return bands != null && page != null && bar != null;
    }

    private static Field field(Class<?> c, String name) throws NoSuchFieldException {
        Field f = c.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    /** The page the bands are drawn on right now, or null. Never throws. */
    public static View host() {
        if (!known()) return null;
        try {
            return bands.get(null) == null ? null : view(page);
        } catch (Throwable t) {
            return null;
        }
    }

    /** The bar whose siblings before it the bands blur, or null. Never throws. */
    public static View above() {
        try {
            View over = known() ? view(bar) : null;
            return over != null && over.getParent() instanceof ViewGroup ? over : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static View view(Field f) throws IllegalAccessException {
        Object reference = f.get(null);
        Object v = reference instanceof WeakReference ? ((WeakReference<?>) reference).get() : null;
        return v instanceof View ? (View) v : null;
    }
}
