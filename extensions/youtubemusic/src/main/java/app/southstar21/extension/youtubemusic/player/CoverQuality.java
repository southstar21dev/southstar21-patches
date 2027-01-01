package app.southstar21.extension.youtubemusic.player;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: the playing song's codec, sample rate, bitrate and channels near the bottom of the full
 * player's album art, as the player itself picked them (see {@link AudioQuality}). Nothing is drawn while
 * they aren't known.
 */
final class CoverQuality {
    /** How often the song that's on is looked at again: its format can be there before the song is. */
    private static final long LOOK_MS = 500;

    /** The layer with the title and the controls: over the album art, its other pages and their shade. */
    private static volatile WeakReference<ViewGroup> on = new WeakReference<>(null);
    private static WeakReference<View> song = new WeakReference<>(null);
    private static final RectF rect = new RectF();
    private static final Line LINE = new Line();
    private static AudioQuality.Audio audio;
    private static String language;
    private static volatile long nextLook;
    private static boolean lookPending;

    static {
        AudioQuality.onChange(() -> {
            nextLook = 0;
            // From the player's thread. A paused player draws no frames of its own.
            ViewGroup layer = on.get();
            if (layer != null) layer.postInvalidate();
        });
    }

    private CoverQuality() {
    }

    /**
     * Before each frame.
     *
     * @param cover the album art's card, whose place and size the line follows
     * @param shown how much of the line shows, 0 for a video, a hidden cover or the mini player
     */
    static void apply(View root, View cover, float shown) {
        ViewGroup was = on.get();
        if (!Settings.coverQuality() || cover == null || shown <= 0f) {
            if (was != null) {
                was.getOverlay().remove(LINE);
                on.clear();
            }
            return;
        }
        if (was == null || !was.isAttachedToWindow()) {
            View title = AlbumArt.find(root, PlayerTweaksPatch.currentSongId);
            if (title == null || !(title.getParent() instanceof ViewGroup)) return;
            if (was != null) was.getOverlay().remove(LINE);
            was = (ViewGroup) title.getParent();
            was.getOverlay().add(LINE);
            on = new WeakReference<>(was);
            song = new WeakReference<>(title);
        }
        long now = SystemClock.uptimeMillis();
        if (now < nextLook) {
            if (!lookPending) was.postInvalidateDelayed(nextLook - now + 1);
            lookPending = true;
        } else {
            lookPending = false;
            nextLook = now + LOOK_MS;
            AudioQuality.Audio playing = AudioQuality.playing();
            if (playing != audio || !Tr.code().equals(language)) {
                audio = playing;
                language = Tr.code();
                LINE.say(playing == null ? null : playing.line());
            }
        }
        // The card and the layer are in the same view; YouTube Music moves both by their translation.
        rect.set(0f, 0f, cover.getWidth(), cover.getHeight());
        cover.getMatrix().mapRect(rect);
        float bottom = cover.getTop() + rect.bottom - was.getY() - 16f * AlbumArt.density;
        View title = song.get();
        // Full-screen art goes on behind the title.
        if (title != null) bottom = Math.min(bottom, title.getY() - 14f * AlbumArt.density);
        LINE.place(Math.round(cover.getLeft() + rect.left - was.getX()),
                Math.round(cover.getLeft() + rect.right - was.getX()), Math.round(bottom), shown);
    }

    private static final class Line extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private String words;
        private float shown;

        Line() {
            paint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            paint.setTextAlign(Paint.Align.CENTER);
        }

        void say(String next) {
            words = next;
            invalidateSelf();
        }

        void place(int left, int right, int bottom, float next) {
            Rect now = getBounds();
            int top = bottom - Math.round(24f * AlbumArt.density);
            if (now.left != left || now.top != top || now.right != right || now.bottom != bottom) {
                setBounds(left, top, right, bottom);
                invalidateSelf();
            }
            if (shown == next) return;
            shown = next;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            if (words == null) return;
            float density = AlbumArt.density;
            paint.setTextSize(13f * density);
            float room = getBounds().width() - 32f * density, wide = paint.measureText(words);
            if (room <= 0f) return;
            if (wide > room) paint.setTextSize(13f * density * room / wide);
            // On any cover: white, with a soft dark edge.
            paint.setColor(Math.round(0xE0 * shown) << 24 | 0xFFFFFF);
            paint.setShadowLayer(4f * density, 0f, density, Math.round(0xB0 * shown) << 24);
            canvas.drawText(words, getBounds().exactCenterX(), getBounds().bottom - 4f * density, paint);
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
