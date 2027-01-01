package app.southstar21.extension.youtube.bar;

import android.app.Activity;
import android.graphics.Outline;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;

import app.southstar21.extension.shared.bar.BarPane;
import app.southstar21.extension.shared.bar.BooleanSetting;
import app.southstar21.extension.youtube.Res;
import app.southstar21.extension.youtube.YouTubeApp;
import app.southstar21.extension.youtube.YouTubeHooks;

/**
 * The miniplayer in our bar's material: the one in the shape of a bar, with the video at its start and the title
 * and the buttons after it, which is Morphe Patches' Minimal. Only the background of its words is another one, and
 * its corners are round. Where it is, its words and its buttons stay YouTube's and Morphe Patches'. All the others
 * are nothing but video, and are left alone.
 */
final class MiniplayerGlass {
    static final BooleanSetting ON = new BooleanSetting("youtube_glass_miniplayer",
            "Glass miniplayer", "The Minimal miniplayer gets the style and the corners of your bar.", false, false)
            .help("Liquid Glass, Solid or Material 3 Expressive, as your bar is set. It's for the miniplayer that looks "
                    + "like a bar: choose Minimal under Miniplayer type in Morphe's settings. The other miniplayers "
                    + "are all video, so nothing changes on them.")
            .preview(MiniplayerDemo::new);

    /** As high as it is at rest, in dp. */
    static final int HEIGHT_DP = 56;

    private final Activity activity;
    private final float density;
    /** What holds the title and the buttons and has the black behind them, the video over it, and the line of the time. */
    private View words, player, timeLine;
    private BarPane pane;
    /** The background {@link #words} came with. */
    private Drawable plain;
    private boolean dressed, failed, laidOut = true;

    private final int[] at = new int[2], from = new int[2];
    private final Rect place = new Rect(), video = new Rect(), line = new Rect(), lineWas = new Rect();

    /** Around the whole player: of the video, which is only its start, the outer corners get round. */
    private final Corners ofWords = new Corners(), ofPlayer = new Corners();

    MiniplayerGlass(Activity activity) {
        this.activity = activity;
        density = activity.getResources().getDisplayMetrics().density;
    }

    /** Something in the window was laid out. */
    void laidOut() {
        laidOut = true;
        if (dressed) pane.laidOut();
    }

    /** Before every frame. {@code bar} is whether ours is up: without it there is nothing to match. */
    void follow(boolean bar) {
        if (failed) return;
        try {
            if (bar && ON.get() && find() && isBar()) dress();
            else undress();
        } catch (Throwable t) {
            failed = true;
            Log.e(YouTubeHooks.TAG, "The miniplayer stays as it is", t);
            takeOff();
        }
    }

    /** Puts it back as it was. */
    void takeOff() {
        try {
            undress();
        } catch (Throwable t) {
            Log.e(YouTubeHooks.TAG, "The miniplayer can't be put back", t);
        }
    }

    /** The views are made when a video is first opened. */
    private boolean find() {
        if (words != null && words.isAttachedToWindow() && player != null && player.isAttachedToWindow()) return true;
        undress();
        if (!laidOut) return false;
        laidOut = false;
        words = view("floaty_bar_controls_view");
        player = words == null ? null : view("watch_player");
        pane = null;
        plain = null;
        timeLine = null;
        return player != null && words.getParent() instanceof View;
    }

    private View view(String name) {
        int id = Res.id(activity, name);
        return id == 0 ? null : activity.findViewById(id);
    }

    /** Whether the miniplayer shows, and more of it than the video: the video is cut to its part then. */
    private boolean isBar() {
        if (!words.isShown() || words.getAlpha() == 0f || !player.isShown() || player.getHeight() == 0) return false;
        if (!player.getClipBounds(video) || video.width() >= player.getWidth()) return false;
        // Morphe Patches' own glass is on it.
        Drawable now = words.getBackground();
        return now == null || now == pane || !now.getClass().getName().contains("Glass");
    }

    private void dress() {
        player.getLocationInWindow(at);
        words.getLocationInWindow(from);
        int left = at[0] - from[0], top = at[1] - from[1];
        place.set(left, top, left + player.getWidth(), top + player.getHeight());
        if (pane == null) pane = new BarPane(words, pages());
        pane.update(place, round(), YouTubeApp.INSTANCE.dark(activity));
        Drawable now = words.getBackground();
        if (now != pane) {
            // On the way up Morphe Patches put one of their own there, and that one isn't to come back.
            if (plain == null && now != null && !now.getClass().getName().startsWith("app.morphe.")) plain = now; // i18n: skip
            words.setBackground(pane);
        }
        dressed = true;
        // Both have a shadow, which has to be as round as they are.
        ofWords.on(words, place, pane.radius());
        video.set(0, 0, player.getWidth(), player.getHeight());
        ofPlayer.on(player, video, pane.radius());
        cutLine(pane.radius());
    }

    /** Round as the bar while it is as high as at rest, and less so the larger the player gets on its way up. */
    private float round() {
        // Docked, it reaches from side to side.
        if (at[0] <= 0 && player.getWidth() >= player.getRootView().getWidth()) return 0f;
        float rest = HEIGHT_DP * density, open = player.getRootView().getWidth() * 9f / 16f;
        if (open <= rest) return 1f;
        return Math.max(0f, Math.min(1f, 1f - (player.getHeight() - rest) / (open - rest)));
    }

    /** The line of the time runs along the lower edge: no further than that is straight. */
    private void cutLine(float radius) {
        if (timeLine == null) timeLine = view("floaty_bar_time_bar_view");
        if (timeLine == null || timeLine.getWidth() == 0) return;
        float up = Math.max(0f, radius - 2 * density);
        int in = Math.round(radius - (float) Math.sqrt(Math.max(0f, radius * radius - up * up)));
        timeLine.getLocationInWindow(from);
        int left = at[0] - from[0];
        line.set(left + in, -timeLine.getHeight(), left + player.getWidth() - in, 2 * timeLine.getHeight());
        if (!line.equals(lineWas)) {
            lineWas.set(line);
            timeLine.setClipBounds(line);
        }
    }

    private void undress() {
        if (!dressed) return;
        dressed = false;
        if (words.getBackground() == pane) words.setBackground(plain);
        pane.release();
        ofWords.off(words);
        ofPlayer.off(player);
        if (timeLine != null) timeLine.setClipBounds(null);
        lineWas.setEmpty();
    }

    /** What is behind it: the pages without the player. Null when they hold it, and it's drawn opaque then. */
    private View pages() {
        View pages = view("watch_while_layout_coordinator_layout");
        for (ViewParent v = words.getParent(); v != null; v = v.getParent()) if (v == pages) return null;
        return pages;
    }

    /** Round corners for a view, until it gets its own back. */
    private static final class Corners extends ViewOutlineProvider {
        private final Rect place = new Rect();
        private ViewOutlineProvider theirs;
        private boolean clipped;
        private float radius;

        void on(View view, Rect place, float radius) {
            boolean ours = view.getOutlineProvider() == this;
            if (ours && this.radius == radius && this.place.equals(place)) return;
            this.radius = radius;
            this.place.set(place);
            if (ours) {
                view.invalidateOutline();
                return;
            }
            theirs = view.getOutlineProvider();
            clipped = view.getClipToOutline();
            view.setOutlineProvider(this);
            view.setClipToOutline(true);
        }

        void off(View view) {
            if (view.getOutlineProvider() != this) return;
            view.setOutlineProvider(theirs);
            view.setClipToOutline(clipped);
        }

        @Override
        public void getOutline(View view, Outline outline) {
            outline.setRoundRect(place, radius);
        }
    }
}
