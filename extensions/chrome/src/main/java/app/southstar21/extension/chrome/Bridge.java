package app.southstar21.extension.chrome;

import android.app.Activity;
import android.graphics.Rect;

/**
 * Chrome's own code, whose names differ from build to build: the patch fills each of these in with a
 * call to what it found. As they stand here they do nothing. Whoever calls one catches what it throws.
 */
@SuppressWarnings({"unused", "SameReturnValue"})
public final class Bridge {
    private Bridge() {
    }

    /** The open tab, or null while there is none. */
    public static Object tab(Activity activity) {
        return null;
    }

    public static boolean isIncognito(Object tab) {
        return false;
    }

    /** Whether the tab shows a page Chrome draws with views (the new tab page), not a web page. */
    public static boolean isNativePage(Object tab) {
        return false;
    }

    public static boolean canGoBack(Object tab) {
        return false;
    }

    public static boolean canGoForward(Object tab) {
        return false;
    }

    /** What shows the tab's web page, or null. */
    public static Object web(Object tab) {
        return null;
    }

    /** The address of the tab's page. */
    public static String address(Object tab) {
        return null;
    }

    /** Which web page Chrome's listener for its scrolling, as {@link ChromeHooks#onScrollInfo} gets it, is for. */
    public static Object webOf(Object listener) {
        return null;
    }

    /** Has the page tell of every step it scrolls. By itself it only tells once in a while. */
    public static void watchScroll(Object listener) {
    }

    /** Tells the page how far in from its edges it is safe to put something, in its own pixels. */
    public static void safeArea(Object web, Rect insets) {
    }

    /** Whether something of Chrome's stands in place {@code type} of the stack at the bottom. */
    public static boolean layerVisible(Object stacker, int type) {
        return false;
    }

    /** Whether the stack at the bottom is on its way to another height, or the address bar to the bottom. */
    public static boolean layersMove(Object stacker) {
        return false;
    }

    /** Does what the menu item {@code id} of Chrome's own menu does, and says whether it did. */
    public static boolean command(Activity activity, int id) {
        return false;
    }

    /** Puts a layer into the stack Chrome keeps room at the bottom for. */
    public static void addLayer(Object stacker, BottomLayer layer) {
    }

    /** Has Chrome ask all layers again how high they are. */
    public static void updateLayers(Object stacker, boolean animate) {
    }
}
