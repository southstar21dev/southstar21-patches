package app.southstar21.extension.youtubemusic.liquidglass;

import android.animation.ValueAnimator;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.animation.OvershootInterpolator;

import app.southstar21.extension.shared.bar.BarLook;
import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.youtubemusic.player.SeekBarColor;

/** What the mini player is drawn with beside a solid or an Expressive bar ({@link KitBar}), in its colors. */
final class FlatPaint {
    private FlatPaint() {
    }

    private static int withAlpha(int color, float alpha) {
        return (color & 0x00FFFFFF) | (Math.round((color >>> 24) * alpha) << 24);
    }

    /** The song bar: the bar's own color, corners and shadow. Its view has to let it draw past its edges. */
    static final class Song extends Drawable {
        private final BarLook look;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Song(BarLook look, float density) {
            this.look = look;
            paint.setColor(look.surface);
            if (look.shadow > 0f) {
                paint.setShadowLayer(BarLook.SHADOW_BLUR_DP * density, 0f, BarLook.SHADOW_DOWN_DP * density,
                        Color.argb(Math.round(255 * look.shadow), 0, 0, 0));
            }
        }

        @Override
        protected void onBoundsChange(Rect b) {
            if (look.surface == look.surfaceEnd) return;
            paint.setShader(new LinearGradient(0, b.top, 0, b.bottom, look.surface, look.surfaceEnd, Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float radius = b.height() / 2f * look.round;
            canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, radius, radius, paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** Under play: a circle while paused, squarer while the song plays, with a spring in between. */
    static final class Play extends Drawable {
        private static final float SIZE_DP = 40f, PLAYING = 0.6f;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;
        private float round = 1f;
        private Boolean playing;
        private ValueAnimator morph;

        Play(int color, float density) {
            this.density = density;
            paint.setColor(color);
        }

        void set(boolean playing) {
            if (this.playing != null && this.playing == playing) return;
            boolean first = this.playing == null;
            this.playing = playing;
            float to = playing ? PLAYING : 1f;
            if (morph != null) morph.cancel();
            if (first || !isVisible()) {
                round = to;
                invalidateSelf();
                return;
            }
            morph = ValueAnimator.ofFloat(round, to).setDuration(320);
            morph.setInterpolator(new OvershootInterpolator(2.5f));
            morph.addUpdateListener(a -> {
                round = Math.max(0.3f, Math.min(1f, (float) a.getAnimatedValue()));
                invalidateSelf();
            });
            morph.start();
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float half = Math.min(SIZE_DP * density, Math.min(b.width(), b.height())) / 2f;
            float x = b.exactCenterX(), y = b.exactCenterY();
            canvas.drawRoundRect(x - half, y - half, x + half, y + half, half * round, half * round, paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** How far the ring's wave swings to each side, and about how long one is. */
    private static final float WAVE_DP = 1f, WAVE_LENGTH_DP = 14f;
    /** From the album art's edge to the end of what's under the ring. */
    static final float UNDER_DP = 5f;
    private static final int STEP = 3;

    /** The done part of the ring, made again only when it moved on. */
    private static final Path wave = new Path();
    private static float waveX, waveY, waveR, waveTo = -1f;
    private static boolean waving;

    /**
     * The progress around the docked album art: a wave in the Expressive bars while the song plays, as Material
     * draws it, and the rest of the song as a plain ring after a gap. It only moves on, so it asks for no frames.
     *
     * @param ring the middle of its line
     */
    static void ring(Canvas canvas, Paint paint, RectF ring, float density, BarLook look, float progress,
                     boolean playing, float alpha) {
        float cx = ring.centerX(), cy = ring.centerY(), r = ring.width() / 2f;
        float width = MiniPlayerGlass.RING_WIDTH_DP * density;
        float from = r - MiniPlayerGlass.RING_GAP_DP * density, to = from + UNDER_DP * density;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(to - from);
        paint.setColor(withAlpha(look.under, alpha));
        canvas.drawCircle(cx, cy, (from + to) / 2f, paint);

        paint.setStrokeWidth(width);
        // The line's ends are round: a gap as wide as the line shows between the two parts.
        float gap = (float) Math.toDegrees(2f * width / r);
        float done = 360f * progress, rest = 360f - done - 2f * gap;
        if (progress <= 0f) {
            paint.setColor(withAlpha(look.track, alpha));
            canvas.drawCircle(cx, cy, r, paint);
            return;
        }
        if (rest > 0f) {
            paint.setColor(withAlpha(look.track, alpha));
            canvas.drawArc(ring, -90f + done + gap, rest, false, paint);
        }
        paint.setColor(withAlpha(SeekBarColor.or(look.progress), alpha));
        if (look.style != BarMenu.EXPRESSIVE || !playing) {
            canvas.drawArc(ring, -90f, done, false, paint);
            return;
        }
        if (cx != waveX || cy != waveY || r != waveR || done != waveTo || !waving) {
            waveX = cx;
            waveY = cy;
            waveR = r;
            waveTo = done;
            waving = true;
            wave.rewind();
            int waves = Math.max(6, Math.round((float) (2 * Math.PI * r / (WAVE_LENGTH_DP * density))));
            for (float at = 0f; ; at = Math.min(done, at + STEP)) {
                double angle = Math.toRadians(at - 90f);
                // Flat at both ends, so they meet the track's line.
                float calm = Math.min(1f, Math.min(at, done - at) / 12f);
                float far = r + WAVE_DP * density * calm * (float) Math.sin(Math.toRadians(at) * waves);
                float x = cx + far * (float) Math.cos(angle), y = cy + far * (float) Math.sin(angle);
                if (at == 0f) wave.moveTo(x, y);
                else wave.lineTo(x, y);
                if (at >= done) break;
            }
        }
        paint.setStrokeJoin(Paint.Join.ROUND);
        canvas.drawPath(wave, paint);
    }
}
