package app.southstar21.extension.chrome;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Rect;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;

import app.southstar21.extension.chrome.bar.ChromeBar;
import app.southstar21.extension.chrome.bar.PageScroll;

/** What the patches call from Chrome's own code. None of it may take the browser down. */
@SuppressWarnings("unused")
public final class ChromeHooks {
    public static final String TAG = "southstar21";

    private ChromeHooks() {
    }

    /** Whether this is the browser's own process, with the bar on. */
    private static boolean oneLayer;

    /** Chrome starts, in whichever of its processes: before it has read its switches. */
    public static void onStart(Context application) {
        try {
            oneLayer = application.getPackageName().equals(Application.getProcessName()) && ChromeBar.on(application);
        } catch (Throwable t) {
            Log.e(TAG, "Start hook failed", t);
        }
    }

    /** The switches Chrome is about to start with. Its other processes get them from the browser's. */
    public static String[] switches(String[] theirs) {
        return oneLayer ? Switches.withoutLayers(theirs) : theirs;
    }

    /** The browser's window comes to the front. */
    public static void onResume(Activity activity) {
        try {
            ChromeBar.onResume(activity);
        } catch (Throwable t) {
            Log.e(TAG, "Window hook failed", t);
        }
    }

    /** The stack of bottom controls of one window is about to be measured. */
    public static void onStacker(Object stacker, Context context) {
        try {
            ChromeBar.onStacker(stacker, Res.activity(context));
        } catch (Throwable t) {
            Log.e(TAG, "Bottom controls hook failed", t);
        }
    }

    /** Chrome is about to look whether Google switched its own bottom bar on. */
    public static void beforeOwnBar(Context context) {
        try {
            ChromeBar.on(context);
        } catch (Throwable t) {
            Log.e(TAG, "Bottom bar hook failed", t);
        }
    }

    /** What it found: no while ours is on, which stands in the same place. */
    public static boolean ownBar(boolean on) {
        return on && !ChromeBar.isOn();
    }

    /** Whether Chrome's strip under the page, behind the gesture handle, goes: {@code stacker} is the stack it is in. */
    public static boolean noStrip(Object stacker) {
        try {
            return ChromeBar.noStrip(stacker);
        } catch (Throwable t) {
            Log.e(TAG, "Gesture strip hook failed", t);
            return false;
        }
    }

    /** What Chrome is about to tell a web page about the edges of the screen. */
    public static Rect safeArea(Object web, Rect insets) {
        try {
            return SafeArea.with(web, insets);
        } catch (Throwable t) {
            Log.e(TAG, "Safe area hook failed", t);
            return insets;
        }
    }

    /** A web page has another size, or was scrolled. In the page's own pixels, before zooming in. */
    public static void onScrollInfo(Object listener, float x, float y, float scale, float minScale, float maxScale,
                                    float contentWidth, float contentHeight, float width, float height, float top, boolean topChanged) {
        try {
            ChromeBar.onScroll(listener, new PageScroll(y, scale, contentHeight, height));
        } catch (Throwable t) {
            Log.e(TAG, "Page size hook failed", t);
        }
    }

    /** A web page was scrolled. */
    public static void onScroll(Object listener, float x, float y) {
        try {
            ChromeBar.onScroll(listener, y);
        } catch (Throwable t) {
            Log.e(TAG, "Scroll hook failed", t);
        }
    }

    /** A touch on a page. */
    public static void onPageTouch(View holder, MotionEvent event) {
        try {
            ChromeBar.onPageTouch(holder, event);
        } catch (Throwable t) {
            Log.e(TAG, "Touch hook failed", t);
        }
    }

    /** Chrome's main settings page has its views. */
    public static void onSettingsPage(View page) {
        try {
            SettingsRow.add(page);
        } catch (Throwable t) {
            Log.e(TAG, "Settings hook failed", t);
        }
    }
}
