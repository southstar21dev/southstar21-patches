package app.southstar21.extension.instagram.compat;

import android.graphics.Rect;
import android.util.Log;
import android.view.View;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;

import app.southstar21.extension.instagram.InstagramHooks;

/**
 * The black strip HushGram's Pure black dark mode paints behind the navigation bar.
 * <p>
 * It covers the strip on the window's overlay, over everything, as long as a Reels viewer shows
 * with no tab bar over it: a reel opened from Home, a post or a profile. Our full screen reel
 * runs on under the navigation bar there, and showed up to the strip only (#248). While it does,
 * HushGram stops watching that window, which takes the strip off, and it's told to watch it again
 * after. It also covers the strip while comments show: their glass is drawn over it (#249, see
 * {@link #top}).
 */
public final class HushGramNavStrip {
    private static final String STRIP_CLASS = "app.hushgram.extension.instagram.misc.PureBlackNav";

    private static boolean looked;
    private static Method release, track, cover;

    /** The window (its root view) HushGram was told to leave alone, or null. */
    private WeakReference<View> kept;

    /**
     * Call before every frame. While {@code behind}, the strip is kept off {@code decor}'s window:
     * HushGram watches it again as the comments open, so once isn't enough. Costs a look in its map.
     */
    public void keepOff(View decor, boolean behind) {
        View was = kept != null ? kept.get() : null;
        if (behind) {
            if (!found()) return;
            if (was != decor) kept = new WeakReference<>(decor);
            call(release, decor);
        } else if (kept != null) {
            kept = null;
            if (was != null && was.isAttachedToWindow()) call(track, was);
        }
    }

    /** Where the strip starts in {@code decor}, or its bottom while there is none. Never throws. */
    public static int top(View decor) {
        found();
        try {
            Object rect = cover == null ? null : cover.invoke(null, decor);
            if (rect instanceof Rect && !((Rect) rect).isEmpty()) return ((Rect) rect).top;
        } catch (Throwable t) {
            Log.w(InstagramHooks.TAG, "HushGram's navigation bar strip isn't where it was", t);
            cover = null;
        }
        return decor.getHeight();
    }

    private static boolean found() {
        if (!looked) {
            looked = true;
            if (HushGram.inBuild("pureBlack")) {
                try {
                    Class<?> strip = Class.forName(STRIP_CLASS, true, HushGramNavStrip.class.getClassLoader());
                    Method off = strip.getDeclaredMethod("release", View.class);
                    Method on = strip.getDeclaredMethod("track", View.class);
                    off.setAccessible(true);
                    on.setAccessible(true);
                    track = on;
                    release = off;
                    Method where = strip.getDeclaredMethod("cover", View.class);
                    where.setAccessible(true);
                    cover = where;
                } catch (Throwable t) {
                    Log.w(InstagramHooks.TAG, "HushGram's navigation bar strip not found", t);
                }
            }
        }
        return release != null;
    }

    private static void call(Method method, View decor) {
        try {
            method.invoke(null, decor);
        } catch (Throwable t) {
            Log.w(InstagramHooks.TAG, "HushGram's navigation bar strip stays", t);
            release = null;
        }
    }
}
