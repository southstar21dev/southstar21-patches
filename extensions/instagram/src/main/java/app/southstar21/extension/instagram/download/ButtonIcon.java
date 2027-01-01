package app.southstar21.extension.instagram.download;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.RectF;
import android.util.Log;
import android.view.View;

/**
 * The icon in a post's button as it is on screen, for the one that flies to the sheet and back. Posts and reels
 * have different ones, and another patch may change them: drawn by hand it was a little smaller than the real one,
 * which was seen as a jump where the two trade places.
 */
final class ButtonIcon {
    private static final String TAG = "southstar21";
    /** Less than this can't be seen, and isn't part of the picture. */
    private static final int FAINT = 24;
    /** How far two of its pixels may be apart, per channel, in a picture of one color. */
    private static final int SAME = 40;

    private final Bitmap picture;
    /** The row between the arrow and the line under it; 0 without one. */
    private final int gap;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect from = new Rect();
    private final RectF to = new RectF();
    private int color;

    private ButtonIcon(Bitmap picture, int gap) {
        this.picture = picture;
        this.gap = gap;
    }

    /** @return null where it can't be drawn apart, or isn't a picture in one color */
    static ButtonIcon of(View button) {
        int w = button.getWidth(), h = button.getHeight();
        if (w <= 0 || h <= 0 || w > 1000 || h > 1000) return null;
        try {
            Bitmap picture = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
            button.draw(new Canvas(picture));
            int[] pixels = new int[w * h];
            picture.getPixels(pixels, 0, w, 0, 0, w, h);
            int gap = gap(pixels, w, h);
            return gap < 0 ? null : new ButtonIcon(picture, gap);
        } catch (RuntimeException e) {
            // A picture in the graphics memory can't be drawn into another.
            Log.w(TAG, "The button's icon can't be copied", e);
            return null;
        }
    }

    /**
     * The middle of the empty rows over the lowest part of a picture, 0 if it's all one part.
     *
     * @return -1 if there's nothing in it, or it has more than one color
     */
    static int gap(int[] pixels, int w, int h) {
        int first = 0, last = -1, before = -1, under = -1, most = 0;
        for (int p : pixels) if (p >>> 24 > most >>> 24) most = p;
        if (most >>> 24 < 128) return -1;
        for (int y = 0; y < h; y++) {
            boolean ink = false;
            for (int x = 0; x < w; x++) {
                int p = pixels[y * w + x];
                if (p >>> 24 <= FAINT) continue;
                ink = true;
                // The faint ones have hardly a color left.
                if (p >>> 24 > 96 && apart(p, most) > SAME) return -1;
            }
            if (!ink) continue;
            if (last >= 0 && y > last + 1) {
                before = last;
                under = y;
            }
            last = y;
        }
        return under < 0 ? 0 : (before + under + 1) / 2;
    }

    private static int apart(int a, int b) {
        int most = 0;
        for (int shift = 0; shift < 24; shift += 8) most = Math.max(most, Math.abs((a >> shift & 255) - (b >> shift & 255)));
        return most;
    }

    /**
     * Draws it in {@code color} around {@code x} and {@code y}.
     *
     * @param drop how far the arrow is off its place, toward the line under it
     */
    void draw(Canvas c, float x, float y, float scale, float drop, int color) {
        if (paint.getColorFilter() == null || color != this.color) {
            this.color = color;
            paint.setColorFilter(new PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN));
        }
        int w = picture.getWidth(), h = picture.getHeight();
        c.save();
        c.translate(x, y);
        c.scale(scale, scale);
        c.translate(-w / 2f, -h / 2f);
        if (drop == 0f || gap == 0) {
            c.drawBitmap(picture, 0f, 0f, paint);
        } else {
            part(c, 0, gap, drop);
            part(c, gap, h, 0f);
        }
        c.restore();
    }

    private void part(Canvas c, int top, int bottom, float drop) {
        from.set(0, top, picture.getWidth(), bottom);
        to.set(0f, top + drop, picture.getWidth(), bottom + drop);
        c.drawBitmap(picture, from, to, paint);
    }
}
