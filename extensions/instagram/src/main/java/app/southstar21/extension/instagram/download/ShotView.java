package app.southstar21.extension.instagram.download;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;

import java.util.Locale;

import app.southstar21.extension.instagram.ui.PatchIcons;
import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Fluid;

/**
 * One photo or video in the sheet: its picture, and the place it lies in. Saved, the picture flies off
 * into the ring and leaves a check mark in its place.
 */
@SuppressLint("ViewConstructor")
final class ShotView extends FrameLayout {
    private static final int WARN = 0xFFC2470A;
    static final int GREEN = 0xFF35B870;

    private final float density, radius;
    private final Fluid.Palette palette;
    private final int accentInk;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Picture picture;
    /** Whether it has the round mark in its corner: with only one there's nothing to choose. */
    private final boolean choosable;

    final Job.Part part;
    /** On its way into the ring, the check mark it leaves, picked or not, a shake, and how it comes in. */
    final Springs.Spring fly, saved, chosen, shake;
    /** Dark over a video while it's saved: it draws back as more of it is there. */
    final Springs.Spring veil;
    /** How much of a video isn't there yet, and how much of it is a sound now: that's how it looks. */
    float missing, wave;
    boolean failed;

    ShotView(Context context, Springs springs, Fluid.Palette palette, int accentInk, Job.Part part, float radiusDp,
             boolean choosable) {
        super(context);
        density = Dims.density(context);
        radius = radiusDp * density;
        this.palette = palette;
        this.accentInk = accentInk;
        this.part = part;
        this.choosable = choosable;
        fly = springs.add(0f);
        saved = springs.add(0f);
        chosen = springs.add(part.picked ? 1f : 0f);
        shake = springs.add(0f);
        veil = springs.add(0f);
        picture = new Picture(context);
        picture.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        // The picture leaves its place.
        setClipChildren(false);
        addView(picture, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    void show(Bitmap bitmap) {
        picture.shader = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
        picture.bitmap = bitmap;
        picture.fit();
        picture.shown = 0f;
        picture.invalidate();
    }

    Bitmap bitmap() {
        return picture.bitmap;
    }

    /**
     * Puts the picture where it is in this frame. {@code dx} and {@code dy} are how far the ring is from
     * here in pixels, {@code in} how much of the sheet's opening it has seen, {@code nudge} moves it
     * aside in dp.
     */
    void place(float dx, float dy, float in, float nudge) {
        float q = fly.part(), up = -46f * density * (float) Math.sin(Math.PI * Math.min(1f, q * 1.25f)) * (1f - q);
        float n = chosen.x, scale = (0.9f + 0.1f * n) * (1f - 0.86f * q) * (0.8f + 0.2f * in);
        picture.setTranslationX(dx * q * q + (shake.x + nudge) * density);
        picture.setTranslationY(dy * q + up + (1f - in) * 40f * density);
        picture.setScaleX(scale);
        picture.setScaleY(scale);
        picture.setAlpha((0.42f + 0.58f * chosen.part()) * (q > 0.86f ? Math.max(0f, (1f - q) / 0.14f) : 1f));
        picture.setVisibility(q > 0.995f ? INVISIBLE : VISIBLE);
        // Over its neighbours on the way.
        setZ(q > 0f && q < 1f ? 1f : 0f);
        picture.invalidate();
        invalidate();
    }

    @Override
    protected void onDraw(Canvas c) {
        float empty = Math.min(1f, fly.part() * 4f);
        if (empty <= 0f) return;
        rect.set(0f, 0f, getWidth(), getHeight());
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(alpha(palette.track, empty));
        c.drawRoundRect(rect, radius, radius, paint);
        float s = Math.max(0f, saved.x);
        if (s > 0.01f) check(c, getWidth() / 2f, getHeight() / 2f, 30f * density * s, GREEN, 2.8f);
    }

    /** A check mark {@code size} pixels across, {@code stroke} wide on a grid of 24. */
    private void check(Canvas c, float x, float y, float size, int color, float stroke) {
        mark(path, 1f);
        c.save();
        c.translate(x - size / 2f, y - size / 2f);
        c.scale(size / 24f, size / 24f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setColor(color);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** The check mark on a grid of 24, drawn as far as {@code part}. */
    static void mark(Path out, float part) {
        out.rewind();
        // The short stroke is a third of the way.
        float first = Math.min(1f, part * 3f), second = Math.max(0f, (part - 1f / 3f) * 1.5f);
        out.moveTo(5f, 12.6f);
        out.lineTo(5f + 5f * first, 12.6f + 4.8f * first);
        if (second > 0f) out.lineTo(10f + 9.2f * second, 17.4f - 10f * second);
    }

    static int alpha(int color, float part) {
        int a = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, part)));
        return color & 0x00FFFFFF | a << 24;
    }

    /** "0:24" */
    static String length(int seconds) {
        return String.format(Locale.ROOT, "%d:%02d", seconds / 60, seconds % 60);
    }

    @Override
    public CharSequence getAccessibilityClassName() {
        return choosable ? "android.widget.CheckBox" : "android.widget.ImageView";
    }

    @Override
    public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        if (!choosable) return;
        info.setCheckable(true);
        info.setChecked(part.picked);
    }

    /** The picture with what's on it. */
    private final class Picture extends View {
        private final Matrix matrix = new Matrix();
        private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final Drawable sound = PatchIcons.line("sound", 0xFFFFFFFF, density, 40f);
        private Bitmap bitmap;
        private BitmapShader shader;
        /** Fades in once it's loaded. */
        private float shown = 1f;
        private long lastFrame;

        Picture(Context context) {
            super(context);
        }

        /** Fills the view, cut off evenly on both sides. */
        private void fit() {
            if (bitmap == null || getWidth() == 0) return;
            float s = Math.max((float) getWidth() / bitmap.getWidth(), (float) getHeight() / bitmap.getHeight());
            matrix.setScale(s, s);
            matrix.postTranslate((getWidth() - bitmap.getWidth() * s) / 2f, (getHeight() - bitmap.getHeight() * s) / 2f);
            shader.setLocalMatrix(matrix);
            image.setShader(shader);
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldw, int oldh) {
            fit();
        }

        @Override
        protected void onDraw(Canvas c) {
            float w = getWidth(), h = getHeight(), d = density;
            rect.set(0f, 0f, w, h);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(palette.track);
            if (bitmap == null || shown < 1f) c.drawRoundRect(rect, radius, radius, paint);
            if (bitmap != null) {
                image.setAlpha(Math.round(255f * shown));
                c.drawRoundRect(rect, radius, radius, image);
                if (shown < 1f) {
                    long now = getDrawingTime();
                    shown = Math.min(1f, shown + (lastFrame == 0 ? 0.08f : Math.min(40, now - lastFrame) / 180f));
                    lastFrame = now;
                    postInvalidateOnAnimation();
                }
            }
            if (part.item.video && part.item.seconds > 0) length(c, h);
            if (wave > 0.01f) {
                paint.setColor(alpha(0x99080E14, wave));
                c.drawRoundRect(rect, radius, radius, paint);
                int half = Math.round(20f * d), x = Math.round(w / 2f), y = Math.round(h / 2f);
                sound.setBounds(x - half, y - half, x + half, y + half);
                sound.setAlpha(Math.round(255f * Math.min(1f, wave)));
                sound.draw(c);
            }
            float dark = veil.part() * missing;
            if (dark > 0.001f) {
                c.save();
                c.clipRect(0f, 0f, w, h * dark);
                rect.set(0f, 0f, w, h);
                paint.setColor(0xA8080E14);
                c.drawRoundRect(rect, radius, radius, paint);
                c.restore();
            }
            if (choosable) corner(c, w);
        }

        private void length(Canvas c, float h) {
            float d = density;
            String s = ShotView.length(part.item.seconds);
            paint.setTextSize(12f * d);
            paint.setTypeface(Typeface.DEFAULT_BOLD);
            float tw = paint.measureText(s);
            rect.set(7f * d, h - 27f * d, 7f * d + tw + 14f * d, h - 7f * d);
            paint.setColor(0x99000000);
            c.drawRoundRect(rect, 10f * d, 10f * d, paint);
            paint.setColor(0xFFFFFFFF);
            c.drawText(s, 14f * d, h - 12.6f * d, paint);
        }

        /** The round mark: checked while it's picked, or an exclamation mark once it didn't come through. */
        private void corner(Canvas c, float w) {
            float d = density, x = w - 18f * d, y = 18f * d, n = Math.max(0f, chosen.x);
            paint.setColor(0x59000000);
            c.drawCircle(x, y, 11f * d, paint);
            if (n > 0.01f || failed) {
                paint.setColor(failed ? WARN : palette.accent);
                c.drawCircle(x, y, 11f * d * (failed ? 1f : n), paint);
            }
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(2f * d);
            paint.setColor(0xFFFFFFFF);
            c.drawCircle(x, y, 11f * d, paint);
            paint.setStyle(Paint.Style.FILL);
            if (failed) {
                paint.setTextSize(14f * d);
                paint.setTypeface(Typeface.DEFAULT_BOLD);
                paint.setTextAlign(Paint.Align.CENTER);
                c.drawText("!", x, y + 5f * d, paint);
                paint.setTextAlign(Paint.Align.LEFT);
            } else if (n > 0.01f) {
                check(c, x, y, 14f * d * n, accentInk, 3.6f);
            }
        }
    }
}
