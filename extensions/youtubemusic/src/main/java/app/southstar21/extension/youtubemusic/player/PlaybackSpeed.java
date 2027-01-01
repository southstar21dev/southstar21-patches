package app.southstar21.extension.youtubemusic.player;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.Space;
import android.widget.TextView;

import java.lang.ref.WeakReference;

import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.compat.Compatibility;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: a playback speed button at the top of the player, and the speed remembered, for
 * every song or for each song on its own.
 * <p>
 * The speed is set through YouTube Music's playback service, as its own speed button for podcasts
 * does it. It goes back to normal with each song, so the chosen speed is handed back whenever one is
 * set, and checked as playback changes. Podcasts keep YouTube Music's own button and speed.
 */
@SuppressWarnings("unused")
public final class PlaybackSpeed {
    /** What the speed is remembered for, in the menu's order. */
    public static final String[] MEMORY_NAMES = {"Every song", "Each song"};
    private static final int[] CHOICES = {50, 75, 90, 100, 110, 125, 150, 175, 200};
    /** Morphe Patches' Playback speed sets the player's speed itself, under this app's controls. */
    private static final String MORPHE_KEY = "morphe_music_playback_speed_enabled";
    /** The speed picked there. At normal speed theirs passes on whatever the player is given. */
    private static final String MORPHE_SPEED_KEY = "morphe_music_playback_speed_factor";
    /** A speed that doesn't take (while casting, say) isn't set again sooner than this. */
    private static final long RETRY_MS = 1000;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile boolean checkPending;
    private static SpeedMemory songs;
    private static long triedAt;
    /** What was set by this, so switching it off puts the normal speed back. */
    private static boolean changed;

    private static WeakReference<TextView> button = new WeakReference<>(null);
    private static WeakReference<View> gap = new WeakReference<>(null);
    /** The gap's own width, for when it gets its room back. */
    private static int gapWidth;
    private static WeakReference<View> podcastButton = new WeakReference<>(null), podcastText = new WeakReference<>(null);

    private PlaybackSpeed() {
    }

    // region The playback service

    /** Replaced by the patch: the service's speed. */
    public static float speed(Object service) {
        return 1f;
    }

    /** Replaced by the patch: sets the service's speed. */
    public static void setSpeed(Object service, float speed) {
    }

    /** Called by the patch with each speed the service is given: gives back the one to use. */
    public static float requested(float speed) {
        try {
            return on() && !podcast() ? wanted() / 100f : speed;
        } catch (Throwable t) {
            return speed;
        }
    }

    /** Called with each change of playback, on any thread: a new song may have reset the speed. */
    static void playbackChanged() {
        if (checkPending || !on()) return;
        checkPending = true;
        MAIN.post(() -> {
            checkPending = false;
            check();
        });
    }

    // endregion

    /**
     * Whether Morphe Patches' own speed is in the app and in use: this one stands down for it. Theirs is
     * on from the start, so on alone says nothing, and its speed can change at any time.
     */
    public static boolean morpheOn() {
        return Compatibility.morpheOn(MORPHE_KEY)
                && SpeedMemory.otherThanNormal(Compatibility.morpheText(MORPHE_SPEED_KEY, "1.0"));
    }

    private static boolean on() {
        return PlayerTweaksPatch.isIncluded() && Settings.speedButton() && !morpheOn();
    }

    /** YouTube Music shows its own speed button, as it does for podcasts. */
    private static boolean podcast() {
        return visible(podcastButton.get()) || visible(podcastText.get());
    }

    private static boolean visible(View view) {
        return view != null && view.getVisibility() == View.VISIBLE;
    }

    /** The speed for the song that's on, in percent. */
    private static int wanted() {
        return Settings.speedMemory() == 0 ? Settings.speed() : memory().get(PlayingSong.id());
    }

    private static synchronized SpeedMemory memory() {
        if (songs == null) songs = SpeedMemory.of(Settings.songSpeeds());
        return songs;
    }

    private static void check() {
        try {
            Object playback = PlayingSong.service();
            if (playback == null || !on() || podcast()) return;
            int wanted = wanted();
            show(wanted);
            if (Math.abs(speed(playback) - wanted / 100f) < 0.005f) return;
            long now = SystemClock.elapsedRealtime();
            if (triedAt != 0 && now - triedAt < RETRY_MS) return;
            triedAt = now;
            changed = true;
            setSpeed(playback, wanted / 100f);
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Playback speed", t);
        }
    }

    private static void pick(int percent) {
        if (Settings.speedMemory() == 0) {
            Settings.setSpeed(percent);
        } else {
            SpeedMemory memory = memory();
            memory.put(PlayingSong.id(), percent);
            Settings.setSongSpeeds(memory.stored());
        }
        triedAt = 0;
        check();
    }

    /** The menu's reset, or the button switched off: normal speed again, right away. */
    static void refresh() {
        try {
            songs = null;
            triedAt = 0;
            if (on()) {
                check();
            } else if (changed && PlayingSong.service() != null && !podcast()) {
                changed = false;
                setSpeed(PlayingSong.service(), 1f);
            }
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Playback speed", t);
        }
    }

    // region The button

    /** For Liquid Glass, which puts its disc behind it like behind its neighbors. */
    public static final int BUTTON_ID = View.generateViewId();

    /** The button in the player's top row, in the empty space after the one that closes it, as set. */
    static void apply(Activity activity, View root) {
        podcastButton = new WeakReference<>(AlbumArt.findControl(root, PlayerTweaksPatch.podcastSpeedId));
        podcastText = new WeakReference<>(AlbumArt.findControl(root, PlayerTweaksPatch.podcastSpeedTextId));
        TextView view = button.get();
        if (!on()) {
            if (view != null && view.getParent() instanceof ViewGroup) ((ViewGroup) view.getParent()).removeView(view);
            button.clear();
            room(gap.get(), true);
            gap.clear();
            return;
        }
        // The video's own controls, on the album art, have a button with the same id.
        View top = AlbumArt.find(root, PlayerTweaksPatch.topControlsId);
        View close = top == null ? null : AlbumArt.find(top, PlayerTweaksPatch.collapseId);
        if (close == null || !(close.getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) close.getParent();
        if (view == null || view.getParent() != row) {
            view = create(activity);
            button = new WeakReference<>(view);
            int size = Dims.dp(AlbumArt.density, 48);
            row.addView(view, row.indexOfChild(close) + 1, new ViewGroup.LayoutParams(size, size));
            show(wanted());
        }
        boolean podcast = podcast();
        int shown = podcast ? View.GONE : View.VISIBLE;
        if (view.getVisibility() != shown) view.setVisibility(shown);
        View space = podcast ? null : space(row, view);
        if (space == gap.get()) {
            room(space, false);
            return;
        }
        // The space balances the row, so the button takes its place and nothing moves.
        room(gap.get(), true);
        room(space, false);
        gap = new WeakReference<>(space);
    }

    /** The space whose place the button takes, null when none is shown. */
    private static View space(ViewGroup row, View button) {
        int start = row.indexOfChild(button) + 1, count = row.getChildCount();
        boolean[] spaces = new boolean[count], shown = new boolean[count], fills = new boolean[count];
        for (int i = start; i < count; i++) {
            View child = row.getChildAt(i);
            ViewGroup.LayoutParams params = child.getLayoutParams();
            spaces[i] = child instanceof Space;
            shown[i] = child.getVisibility() != View.GONE;
            fills[i] = params instanceof LinearLayout.LayoutParams && ((LinearLayout.LayoutParams) params).weight > 0;
        }
        return row.getChildAt(slot(spaces, shown, fills, start));
    }

    /**
     * The first space that is shown, up to the song and video switch, which fills the rest of the row. -1 when
     * there is none. Not simply the next one: Morphe's Soundproof has a button of its own before the space, and
     * while that one shows, only the space that makes up for the Ask button is left.
     */
    static int slot(boolean[] spaces, boolean[] shown, boolean[] fills, int start) {
        for (int i = start; i < spaces.length && !fills[i]; i++) if (spaces[i] && shown[i]) return i;
        return -1;
    }

    /**
     * Gives the space its room in the row, or takes it. By its width: YouTube Music and Morphe show and hide the
     * spaces themselves.
     */
    private static void room(View space, boolean own) {
        if (space == null) return;
        ViewGroup.LayoutParams params = space.getLayoutParams();
        if (params == null) return;
        if (params.width > 0) gapWidth = params.width;
        int width = own ? gapWidth : 0;
        if (params.width == width) return;
        params.width = width;
        space.setLayoutParams(params);
    }

    private static TextView create(Activity activity) {
        TextView view = new TextView(activity);
        view.setId(BUTTON_ID);
        view.setTextColor(Color.WHITE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_DIP, 13f);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null));
        view.setOnClickListener(PlaybackSpeed::choose);
        return view;
    }

    private static void show(int percent) {
        TextView view = button.get();
        String label = SpeedMemory.label(percent);
        if (view == null || label.contentEquals(view.getText())) return;
        view.setText(label);
        view.setContentDescription(Tr.f("Playback speed, %s", label));
    }

    private static void choose(View anchor) {
        try {
            PopupMenu popup = new PopupMenu(anchor.getContext(), anchor);
            Menu menu = popup.getMenu();
            int wanted = wanted();
            for (int percent : CHOICES) {
                MenuItem item = menu.add(1, percent, Menu.NONE, SpeedMemory.label(percent));
                item.setCheckable(true);
                item.setChecked(percent == wanted);
            }
            menu.setGroupCheckable(1, true, true);
            popup.setOnMenuItemClickListener(item -> {
                pick(item.getItemId());
                return true;
            });
            popup.show();
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Playback speed", t);
        }
    }

    // endregion
}
