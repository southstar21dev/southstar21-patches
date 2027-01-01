package app.southstar21.extension.reddit.bar;

import android.app.Activity;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import app.southstar21.extension.reddit.Bridge;
import app.southstar21.extension.reddit.RedditHooks;
import app.southstar21.extension.shared.bar.BooleanSetting;

/**
 * Opens Reddit's sidebar out of the bar, by the code behind Reddit's own menu button. Each of its screens has a
 * helper for that, which opens the sidebar only while its screen is the one on top: all of them are asked.
 */
public final class SidebarOpener {
    static final BooleanSetting HOLD_HOME = new BooleanSetting("reddit_hold_home_sidebar",
            "Hold Home for the sidebar", "Holding Home opens Reddit's sidebar instead of this menu. This menu is at the top of it.",
            false, false)
            .preview(HoldDemo::new);

    private static final Set<Object> HELPERS = Collections.newSetFromMap(new WeakHashMap<>());

    private SidebarOpener() {
    }

    /** A screen of Reddit's has made its helper. */
    @SuppressWarnings("unused")
    public static void made(Object helper) {
        synchronized (HELPERS) {
            HELPERS.add(helper);
        }
    }

    /** Whether there was anything to ask. */
    static boolean open(Activity activity) {
        ArrayList<Object> all;
        synchronized (HELPERS) {
            all = new ArrayList<>(HELPERS);
        }
        try {
            for (Object helper : all) Bridge.openSidebar(helper, activity);
        } catch (Throwable t) {
            Log.e(RedditHooks.TAG, "The sidebar can't be opened", t);
            return false;
        }
        return !all.isEmpty();
    }
}
