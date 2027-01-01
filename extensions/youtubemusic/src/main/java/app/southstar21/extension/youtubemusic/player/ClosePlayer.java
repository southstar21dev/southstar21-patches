package app.southstar21.extension.youtubemusic.player;

import android.app.Activity;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.animation.DecelerateInterpolator;

import java.lang.ref.WeakReference;

import app.southstar21.extension.shared.settings.Motion;
import app.southstar21.extension.youtubemusic.Res;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.compat.Compatibility;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Swiping the mini player down closes it, the way YouTube Music closes its player: the song stops. On
 * with Player tweaks' own switch, or on the Liquid Glass song bar with Morphe Patches' Enable swipe to
 * dismiss miniplayer, whose swipe never reaches that bar.
 * <p>
 * YouTube Music brings an empty mini player right back after closing it. Morphe Patches keeps it away
 * while its setting is on; otherwise this does, until something plays.
 */
public final class ClosePlayer {
    private static final String MORPHE_KEY = "morphe_music_enable_swipe_to_dismiss_miniplayer"; // i18n: skip
    /** Past this, or flung, letting go closes the player. */
    private static final int FAR_DP = 40, FLING_DP = 500;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ClosePlayer() {
    }

    // The patch replaces these three.

    /** Whether the patch found how YouTube Music closes its player. */
    public static boolean possible() {
        return false;
    }

    /**
     * Lets the player's sheet hide, and moves it there: YouTube Music then closes the player.
     * {@code spare} is a register for the patch's code, {@code hideable} always true.
     */
    static void close(Object layout, Object spare, boolean hideable) {
    }

    /** Moves the player to {@code state}. */
    static void request(Object layout, Object state) {
    }

    private static boolean morphe() {
        return Compatibility.morpheOn(MORPHE_KEY);
    }

    private static boolean ours() {
        return PlayerTweaksPatch.isIncluded() && Settings.miniSwipeClose();
    }

    // region The swipe

    /** The player's page being dragged, from the finger coming down until it's let go. */
    private static WeakReference<View> dragged = new WeakReference<>(null);
    private static float downX, downY;
    private static boolean closing;
    private static VelocityTracker velocity;

    /**
     * Each touch on the Liquid Glass song bar: true from where it's a swipe down, which then moves the
     * player along.
     */
    public static boolean onSongBar(MotionEvent event, View bar) {
        try {
            return onTouch(event, bar, event.getActionMasked() == MotionEvent.ACTION_DOWN && possible() && (ours() || morphe()));
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Closing the player", t);
            end();
            return false;
        }
    }

    /** Each touch on the main layout, before YouTube Music sees it. True for the ones this keeps. */
    static boolean onMiniPlayer(MotionEvent event) {
        View mini = null;
        // Morphe Patches' setting has YouTube Music's own swipe there.
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN && ours() && possible() && !morphe()) {
            mini = AlbumArt.miniPlayer();
            if (mini != null && (!mini.isShown() || mini.getAlpha() < 0.5f || !PlayerTweaksPatch.playerClosed()
                    || !HoldToSave.on(mini, event))) mini = null;
        }
        boolean was = closing;
        boolean kept = onTouch(event, mini, mini != null);
        if (kept && !was) {
            // YouTube Music's views had the touch so far: they get a cancel instead.
            event.setAction(MotionEvent.ACTION_CANCEL);
            return false;
        }
        return kept;
    }

    private static boolean onTouch(MotionEvent event, View from, boolean mayClose) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            end();
            Activity activity = mayClose ? YouTubeMusicHooks.mainOr(null) : null;
            View page = activity == null ? null : activity.findViewById(Res.id(activity, "player_page"));
            if (page == null) return false;
            dragged = new WeakReference<>(page);
            downX = event.getRawX();
            downY = event.getRawY();
            velocity = VelocityTracker.obtain();
            track(event);
            return false;
        }
        View page = dragged.get();
        if (page == null) return false;
        track(event);
        float density = page.getResources().getDisplayMetrics().density;
        float dx = event.getRawX() - downX, dy = event.getRawY() - downY;
        if (action == MotionEvent.ACTION_MOVE) {
            if (!closing) {
                int slop = ViewConfiguration.get(page.getContext()).getScaledTouchSlop();
                if (dy <= slop || dy <= Math.abs(dx) * 1.5f) {
                    // Sideways or up: another swipe.
                    if (Math.abs(dx) > slop || dy < -slop) end();
                    return false;
                }
                closing = true;
                // It starts moving from here, without a jump.
                downY += slop;
                dy -= slop;
                page.animate().cancel();
            }
            page.setTranslationY(Math.max(0f, dy));
            return true;
        }
        if (!closing) {
            end();
            return false;
        }
        if (action == MotionEvent.ACTION_UP) {
            velocity.computeCurrentVelocity(1000);
            boolean close = closes(dy, velocity.getYVelocity(), density);
            end();
            if (!close || !closeNow(page)) back(page);
        } else if (action == MotionEvent.ACTION_CANCEL) {
            end();
            back(page);
        }
        return true;
    }

    /** Whether letting go {@code dy} px down at {@code speed} px/s closes the player. */
    static boolean closes(float dy, float speed, float density) {
        // Flung back up, it stays.
        return speed > -FLING_DP * density && (dy > FAR_DP * density || dy > 0f && speed > FLING_DP * density);
    }

    private static void track(MotionEvent event) {
        // In the screen's coordinates: the bar moves under the finger.
        MotionEvent copy = MotionEvent.obtain(event);
        copy.setLocation(event.getRawX(), event.getRawY());
        velocity.addMovement(copy);
        copy.recycle();
    }

    private static void end() {
        closing = false;
        dragged.clear();
        if (velocity == null) return;
        velocity.recycle();
        velocity = null;
    }

    private static void back(View page) {
        page.animate().translationY(0f).setDuration(Motion.SHORT).setInterpolator(new DecelerateInterpolator()).start();
    }

    // endregion

    // region Closed

    /** Closed by a swipe here and not by Morphe Patches': nothing brings the mini player back before a song does. */
    private static volatile boolean closed;
    /** The music has stopped since. */
    private static volatile boolean stopped;
    private static volatile boolean playing;
    /** The player's minimized state, as YouTube Music last asked for it or from its own list of states. */
    private static Object minimized;

    private static boolean closeNow(View page) {
        Activity activity = YouTubeMusicHooks.mainOr(null);
        View layout = activity == null ? null : activity.findViewById(Res.id(activity, "watch_while_layout"));
        if (layout == null) return false;
        closed = !morphe();
        stopped = !playing;
        close(layout, null, true);
        letDown(page, 0);
        return true;
    }

    /** The finger's part of the way down goes once the page is below the screen. */
    private static void letDown(View page, int tries) {
        if (page.getTranslationY() == 0f || !(page.getParent() instanceof View)) return;
        if (page.getTop() >= ((View) page.getParent()).getHeight()) page.setTranslationY(0f);
        else if (tries >= 20) back(page);
        else page.postDelayed(() -> letDown(page, tries + 1), 50);
    }

    /** YouTube Music moves its player to {@code state}: false to leave it closed. */
    static boolean allow(Object state, String name) {
        if ("MINIMIZED".equals(name)) { // i18n: skip
            minimized = state;
            return !closed;
        }
        if ("DISMISSED".equals(name)) { // i18n: skip
            if (closed && minimized == null) minimized = minimizedOf(state);
        } else {
            closed = false;
        }
        return true;
    }

    private static Object minimizedOf(Object state) {
        for (Object other : ((Enum<?>) state).getDeclaringClass().getEnumConstants()) {
            if ("MINIMIZED".equals(((Enum<?>) other).name())) return other; // i18n: skip
        }
        return null;
    }

    /** Each playback state of the media session's (see {@link PlayerFade#state}): a song that plays brings the mini player back. */
    static void playback(int state) {
        playing = state == PlaybackState.STATE_PLAYING;
        if (!closed) return;
        if (!playing) stopped = true;
        else if (stopped) MAIN.post(ClosePlayer::open);
    }

    /** Switched off while closed: YouTube Music's mini player is back. */
    static void refresh() {
        if (closed && !ours()) open();
    }

    private static void open() {
        if (!closed) return;
        closed = false;
        try {
            Activity activity = YouTubeMusicHooks.mainOr(null);
            View layout = activity == null ? null : activity.findViewById(Res.id(activity, "watch_while_layout"));
            if (layout != null && minimized != null) request(layout, minimized);
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Showing the mini player again", t);
        }
    }

    // endregion
}
