package app.southstar21.extension.youtubemusic.player;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.media.session.MediaController;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.View;
import android.widget.ImageView;

import java.lang.ref.WeakReference;

import app.southstar21.extension.shared.liquidglass.Jelly;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.youtubemusic.settings.Settings;
import app.southstar21.extension.youtubemusic.settings.SettingsMenu;

/**
 * Player tweaks: a soft light behind the full player's album art, in the art's colors, that drifts
 * slowly while a song plays.
 * <p>
 * It's one small picture made once for each song, drawn twice and stretched, right over the player's
 * background: YouTube Music's own, or the blurred album art of Full Liquid Glass, which draws it itself
 * ({@link #draw}). The order of the views above that changes with the art's look.
 * Paused, in battery saver, or out of sight nothing moves and nothing is drawn again.
 */
final class CoverLight {
    /** How wide the light is against the album art. */
    private static final float WIDTH = 1.75f;
    /** How much of it shows: two of them lie over each other. */
    private static final float STRENGTH = 0.8f;
    /** 30 steps a second are plenty for something this slow. */
    private static final long STEP_NS = 1_000_000_000L / 30 - 2_000_000L;
    private static final long FADE_MS = 700, PRESENCE_MS = 600, LOOK_MS = 500;
    /** The cover is looked at in this size. */
    private static final int LOOK_AT = 40;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LightDrift drift = new LightDrift();
    private static final Light light = new Light();
    private static final int[] location = new int[2];

    private static WeakReference<View> backgroundRef = new WeakReference<>(null);
    /** The page it's on, while Liquid Glass draws the player's background. */
    private static WeakReference<View> pageRef = new WeakReference<>(null);
    /** The cover the light was last made from. */
    private static WeakReference<Drawable> madeFrom = new WeakReference<>(null);
    private static MediaController controller;
    private static long nextLook;
    private static boolean playing, moves, looping, inSight;
    private static long lastStep;

    private CoverLight() {
    }

    /**
     * Before each frame is drawn.
     *
     * @param cover     the album art's card
     * @param thumbnail the picture in it
     * @param song      a song's cover is on, not a video or what another patch draws there
     * @param open      how much of the light shows: none for a closed player, or art across the screen
     */
    static void apply(Activity activity, View root, View cover, View thumbnail, boolean song, float open) {
        if (!Settings.coverLight() || cover == null || !(thumbnail instanceof ImageView)) {
            release();
            return;
        }
        View background = backgroundRef.get();
        if (background == null || !background.isAttachedToWindow()) {
            background = AlbumArt.find(root, PlayerTweaksPatch.playerBackgroundId);
            backgroundRef = new WeakReference<>(background);
        }
        if (background == null || !(background.getParent() instanceof View)) return;
        long now = SystemClock.uptimeMillis();
        float amount = open * light.grown(cover.getWidth(), page(background)) * light.presence(song, open > 0f, now);
        inSight = amount > 0f && cover.getWidth() > 0 && background.isShown() && !SettingsMenu.isShowing();
        if (!inSight) {
            light.show(0f);
            return;
        }
        View page = (View) background.getParent();
        if (LiquidGlassNavBarPatch.blurredPlayer()) {
            if (background.getForeground() == light) background.setForeground(null);
            pageRef = new WeakReference<>(page);
        } else {
            pageRef.clear();
            if (background.getForeground() != light) {
                // Something else's: the light stays away.
                if (background.getForeground() != null) return;
                background.setForeground(light);
            }
        }
        if (song) look(((ImageView) thumbnail).getDrawable());
        // The art's middle as drawn, on the page.
        page.getLocationInWindow(location);
        int left = location[0], top = location[1];
        cover.getLocationInWindow(location);
        light.place(location[0] - left + cover.getWidth() * cover.getScaleX() / 2f,
                location[1] - top + cover.getHeight() * cover.getScaleY() / 2f, cover.getWidth());
        light.show(amount);
        if (now >= nextLook) {
            nextLook = now + LOOK_MS;
            moves = Jelly.animates(activity) && !Jelly.saving(activity);
            controller = Playback.controller(activity);
            playing = isPlaying();
        }
        start();
    }

    private static int page(View background) {
        return ((View) background.getParent()).getWidth();
    }

    /** Draws it on the player's blurred album art, for Liquid Glass. */
    static void draw(Canvas canvas) {
        if (pageRef.get() != null) light.draw(canvas);
    }

    private static boolean isPlaying() {
        PlaybackState state = controller == null ? null : controller.getPlaybackState();
        int now = state == null ? PlaybackState.STATE_NONE : state.getState();
        // Loading the next song isn't a pause.
        if (now == PlaybackState.STATE_BUFFERING || now == PlaybackState.STATE_CONNECTING) return playing;
        return now == PlaybackState.STATE_PLAYING;
    }

    // region Moving

    /** Whether the next frame looks different. */
    private static boolean busy() {
        return moves && (playing || drift.moving()) || light.fading();
    }

    private static void start() {
        if (looping || !busy()) return;
        looping = true;
        lastStep = System.nanoTime();
        Choreographer.getInstance().postFrameCallback(FRAME);
    }

    private static final Choreographer.FrameCallback FRAME = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long nanos) {
            try {
                View background = backgroundRef.get();
                boolean seen = inSight && background != null && background.isShown()
                        && background.getWindowVisibility() == View.VISIBLE && !SettingsMenu.isShowing();
                if (!seen || !busy()) {
                    looping = false;
                    if (!seen || !moves) drift.halt();
                    return;
                }
                Choreographer.getInstance().postFrameCallback(this);
                if (nanos - lastStep < STEP_NS) return;
                if (moves) drift.step(playing, (nanos - lastStep) / 1e9f);
                lastStep = nanos;
                light.changed();
            } catch (Throwable t) {
                looping = false;
                Log.e(YouTubeMusicHooks.TAG, "Light behind the album art", t);
            }
        }
    };

    // endregion

    // region Its picture

    /** Makes the light from a new cover, off the main thread; the last one stays until it's there. */
    private static void look(Drawable cover) {
        if (!(cover instanceof BitmapDrawable) || cover == madeFrom.get()) return;
        Bitmap bitmap = ((BitmapDrawable) cover).getBitmap();
        if (bitmap == null || bitmap.isRecycled()) return;
        WeakReference<Drawable> asked = madeFrom = new WeakReference<>(cover);
        new Thread(() -> {
            try {
                Bitmap picture = make(bitmap);
                MAIN.post(() -> {
                    if (asked == madeFrom) light.change(picture);
                });
            } catch (Throwable t) {
                // YouTube Music let go of the cover in between: the next one is looked at again.
                Log.w(YouTubeMusicHooks.TAG, "Light behind the album art", t);
            }
        }, "CoverLight").start();
    }

    private static Bitmap make(Bitmap cover) {
        // One in the graphics memory can't be read.
        Bitmap readable = cover.getConfig() == Bitmap.Config.ARGB_8888 ? cover : cover.copy(Bitmap.Config.ARGB_8888, false);
        int side = Math.min(readable.getWidth(), readable.getHeight());
        Bitmap square = Bitmap.createBitmap(readable, (readable.getWidth() - side) / 2, (readable.getHeight() - side) / 2, side, side);
        Bitmap small = Bitmap.createScaledBitmap(square, LOOK_AT, LOOK_AT, true);
        int[] pixels = new int[LOOK_AT * LOOK_AT];
        small.getPixels(pixels, 0, LOOK_AT, 0, 0, LOOK_AT, LOOK_AT);
        return Bitmap.createBitmap(LightDrift.picture(LightDrift.colors(pixels, LOOK_AT)), LightDrift.SIZE, LightDrift.SIZE,
                Bitmap.Config.ARGB_8888);
    }

    // endregion

    private static void release() {
        inSight = false;
        View background = backgroundRef.get();
        if (background == null) return;
        if (background.getForeground() == light) background.setForeground(null);
        light.changed();
        pageRef.clear();
        backgroundRef = new WeakReference<>(null);
        madeFrom = new WeakReference<>(null);
        drift.halt();
        controller = null;
        nextLook = 0;
        light.clear();
    }

    private static final class Light extends Drawable {
        private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
        private final RectF at = new RectF();
        private Bitmap picture, before;
        private long since;
        private float x, y, width, shown;

        private float presence;
        private long stepped;
        /** The widest the album art has been on a page of {@link #pageWidth}: its size in the open player. */
        private int widest, pageWidth;

        /** How far the album art has grown to its size in the open player, so the light goes as evenly as it closes. */
        float grown(int cover, int page) {
            if (page != pageWidth) widest = 0;
            pageWidth = page;
            widest = Math.max(widest, cover);
            return LightDrift.ease(cover / (float) Math.max(1, widest));
        }

        /**
         * Comes up each time the player opens, and comes and goes with the song, as one follows a video or the
         * other way round. Gone at once out of sight.
         */
        float presence(boolean song, boolean seen, long now) {
            float target = song ? 1f : 0f, step = (now - stepped) / (float) PRESENCE_MS;
            stepped = now;
            if (!seen) presence = 0f;
            else if (presence < target) presence = Math.min(target, presence + Math.min(0.1f, step));
            else presence = Math.max(target, presence - Math.min(0.1f, step));
            // Drawn again until it's there, which comes by here again.
            if (seen && presence != target) changed();
            return LightDrift.ease(presence);
        }

        /** Drawn again, wherever it is. */
        void changed() {
            View page = pageRef.get();
            if (page != null && page.getBackground() != null) page.getBackground().invalidateSelf();
            else invalidateSelf();
        }

        void place(float x, float y, float width) {
            if (this.x == x && this.y == y && this.width == width) return;
            this.x = x;
            this.y = y;
            this.width = width;
            changed();
        }

        void show(float amount) {
            if (shown == amount) return;
            shown = amount;
            changed();
        }

        void change(Bitmap picture) {
            before = this.picture;
            this.picture = picture;
            since = SystemClock.uptimeMillis();
            changed();
            start();
        }

        void clear() {
            picture = before = null;
            shown = 0f;
        }

        /** A new song's light is coming in; a little longer, for its last frame. */
        boolean fading() {
            return picture != null && SystemClock.uptimeMillis() - since < FADE_MS + 100;
        }

        @Override
        public void draw(Canvas canvas) {
            if (shown <= 0f || picture == null) return;
            float t = Math.min(1f, (SystemClock.uptimeMillis() - since) / (float) FADE_MS);
            if (t >= 1f) before = null;
            if (before != null) draw(canvas, before, 1f - t);
            draw(canvas, picture, t);
        }

        private void draw(Canvas canvas, Bitmap bitmap, float amount) {
            paint.setAlpha(Math.round(255 * STRENGTH * shown * amount));
            for (int i = 0; i < 2; i++) {
                float half = width * WIDTH / 2f * drift.scale(i);
                float cx = x + width * drift.x(i), cy = y + width * drift.y(i);
                canvas.save();
                canvas.rotate(drift.angle(i), cx, cy);
                at.set(cx - half, cy - half, cx + half, cy + half);
                canvas.drawBitmap(bitmap, null, at, paint);
                canvas.restore();
            }
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
