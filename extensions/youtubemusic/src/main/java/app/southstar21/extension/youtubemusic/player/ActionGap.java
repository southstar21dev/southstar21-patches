package app.southstar21.extension.youtubemusic.player;

import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: closes the row of buttons under the song when there's nothing in it, as when Morphe
 * Patches hides them all. YouTube Music puts the seek bar as far under the title as the row is tall,
 * and the row is as tall with nothing in it, so its height is what closes the space.
 */
final class ActionGap {
    private static final long LOOK_MS = 250;
    /** The row is empty for a moment with each new song, until its buttons are built. */
    private static final long EMPTY_MS = 1200;
    /** Not 0: the row's list builds no buttons without any room, and they'd never be seen coming back. */
    private static final int CLOSED_PX = 1;
    /** Morphe Patches' view count, which it draws in the row's place. */
    private static final String MORPHE_COUNT = ".PlayerViewCountView";

    private static WeakReference<View> closed = new WeakReference<>(null);
    private static int ownHeight;
    private static long nextLook, emptySince;
    private static boolean lookPending;

    private ActionGap() {
    }

    /** Before each frame. */
    static void apply(View bar, float open) {
        View was = closed.get();
        if (was != null && (was != bar || !Settings.closeButtonGap())) {
            height(was, ownHeight);
            closed.clear();
            was = null;
        }
        if (bar == null || open < 1f || !Settings.closeButtonGap()) return;
        long now = SystemClock.uptimeMillis();
        if (now < nextLook) {
            // A paused player draws nothing more: this frame may be the last for a while.
            if (!lookPending) lookLater(bar, nextLook - now);
            return;
        }
        lookPending = false;
        nextLook = now + LOOK_MS;
        if (bar.getVisibility() != View.VISIBLE || !(bar instanceof ViewGroup) || PlayingSong.id() == null) {
            emptySince = 0;
            return;
        }
        if (hasButton((ViewGroup) bar, 0) || countShown(bar)) {
            emptySince = 0;
            if (was != null) {
                height(bar, ownHeight);
                closed.clear();
            }
            return;
        }
        if (was != null) return;
        if (emptySince == 0) emptySince = now;
        if (now - emptySince < EMPTY_MS) {
            lookLater(bar, LOOK_MS);
            return;
        }
        ownHeight = bar.getLayoutParams().height;
        height(bar, CLOSED_PX);
        closed = new WeakReference<>(bar);
    }

    private static void lookLater(View bar, long ms) {
        lookPending = true;
        bar.postInvalidateDelayed(ms + 1);
    }

    private static void height(View bar, int height) {
        ViewGroup.LayoutParams params = bar.getLayoutParams();
        if (params == null || params.height == height) return;
        params.height = height;
        bar.setLayoutParams(params);
        AlbumArt.layOutAgain(bar);
    }

    /** Whether there's something to tap in the row; by its width alone, as a closed row has no height. */
    private static boolean hasButton(ViewGroup group, int depth) {
        if (depth > 10) return false;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() == 0) continue;
            if (child.isClickable() || child instanceof ViewGroup && hasButton((ViewGroup) child, depth + 1)) return true;
        }
        return false;
    }

    private static boolean countShown(View bar) {
        if (!(bar.getParent() instanceof ViewGroup)) return false;
        ViewGroup around = (ViewGroup) bar.getParent();
        for (int i = 0; i < around.getChildCount(); i++) {
            View view = around.getChildAt(i);
            if (view.getVisibility() == View.VISIBLE && view.getWidth() > 0 && view.getHeight() > 0
                    && view.getClass().getName().endsWith(MORPHE_COUNT)) return true;
        }
        return false;
    }
}
