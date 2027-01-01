package app.southstar21.extension.youtubemusic.player;

import android.graphics.Rect;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: holding the mini player opens YouTube Music's Save to playlist list for the song that's
 * on (see {@link SaveButton}). Its buttons keep their own long press, and a finger that moves before the
 * long press is a swipe or a drag, as ever.
 * <p>
 * On the glass bar's title a hold is also how a drag through the song starts: with that on, the list
 * opens as the finger leaves the title without having moved (see {@link MiniPlayerSeek}).
 */
final class HoldToSave {
    private static WeakReference<View> holding = new WeakReference<>(null);
    private static final Runnable HELD = HoldToSave::held;
    private static float downX, downY;
    /** The list is open: what's left of this touch isn't the mini player's. */
    private static boolean opened, cancelled;
    private static final Rect bounds = new Rect();

    private HoldToSave() {
    }

    /** Each touch on the main layout, before YouTube Music sees it. True for the ones this keeps. */
    static boolean onMiniPlayer(MotionEvent event) {
        View mini = null;
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && Settings.miniHoldSave()) {
            mini = AlbumArt.miniPlayer();
            if (mini != null && (!mini.isShown() || mini.getAlpha() < 0.5f || !PlayerTweaksPatch.playerClosed()
                    || !on(mini, event) || onButton(mini, event))) mini = null;
        }
        return onTouch(event, mini);
    }

    /** @param held for a finger that comes down: what it's on, or null where a hold does nothing */
    static boolean onTouch(MotionEvent event, View held) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            forget();
            opened = cancelled = false;
            if (held == null) return false;
            holding = new WeakReference<>(held);
            downX = event.getRawX();
            downY = event.getRawY();
            held.postDelayed(HELD, ViewConfiguration.getLongPressTimeout());
            return false;
        }
        if (opened) {
            boolean over = action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL;
            if (over) opened = false;
            if (cancelled) return true;
            // What was under the finger gets a cancel: no tap, no swipe.
            cancelled = true;
            event.setAction(MotionEvent.ACTION_CANCEL);
            return false;
        }
        View view = holding.get();
        if (view == null) return false;
        if (action == MotionEvent.ACTION_MOVE) {
            int slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
            if (Math.abs(event.getRawX() - downX) > slop || Math.abs(event.getRawY() - downY) > slop) forget();
        } else {
            // Lifted, or a second finger.
            forget();
        }
        return false;
    }

    private static void held() {
        View view = holding.get();
        holding.clear();
        if (view == null || !view.isShown()) return;
        opened = true;
        SaveButton.open(view, HapticFeedbackConstants.LONG_PRESS);
    }

    static void forget() {
        View view = holding.get();
        holding.clear();
        if (view != null) view.removeCallbacks(HELD);
    }

    /** Whether the finger is on one of the mini player's buttons: each has a tap of its own, and some a long press. */
    private static boolean onButton(View view, MotionEvent event) {
        if (!(view instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !on(child, event)) continue;
            if (!(child instanceof ViewGroup) && child.isClickable() || onButton(child, event)) return true;
        }
        return false;
    }

    static boolean on(View view, MotionEvent event) {
        if (view == null || view.getWidth() == 0) return false;
        try {
            view.getLocationOnScreen(PlayerTweaksPatch.location);
            bounds.set(0, 0, view.getWidth(), view.getHeight());
            bounds.offset(PlayerTweaksPatch.location[0], PlayerTweaksPatch.location[1]);
            return bounds.contains((int) event.getRawX(), (int) event.getRawY());
        } catch (Throwable t) {
            Log.w(YouTubeMusicHooks.TAG, "Hold to save", t);
            return false;
        }
    }
}
