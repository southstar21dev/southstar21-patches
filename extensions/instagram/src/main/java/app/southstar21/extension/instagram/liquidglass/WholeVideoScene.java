package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import app.southstar21.extension.instagram.preview.SwitchScene;

/**
 * A reel on a phone with a balloon at each side of its video. Zoomed to fill the screen its sides are
 * cut off, shown faintly past the phone; whole, both balloons are on the screen, with black above and
 * below.
 */
@SuppressLint("ViewConstructor")
final class WholeVideoScene extends SwitchScene {
    /** The screen's width and the video's, over their heights. */
    private static final float SCREEN = 9f / 19.5f, VIDEO = 9f / 16f;

    private final Path screen = new Path();

    WholeVideoScene(Activity activity) {
        super(activity, LiquidGlassNavBarPatch.EFFECTS, LiquidGlassNavBarPatch.REELS_WHOLE_VIDEO);
    }

    @Override
    protected void paintScene(Canvas c) {
        float whole = shown();
        paint.setColor(dark ? 0xFF1A1A1E : 0xFFEDEEF2);
        c.drawRect(0f, 0f, w, h, paint);
        float sh = h - 24f, sw = sh * SCREEN, cx = w / 2f, cy = h / 2f, r = 13f;
        float vh = lerp(sh, sw / VIDEO, whole), vw = vh * VIDEO;

        // What the zoom takes away: gone once the video is whole.
        float lost = clamp((vw - sw) / 6f);
        if (lost > 0f) {
            int layer = c.saveLayerAlpha(cx - vw / 2f - 1f, cy - vh / 2f - 1f, cx + vw / 2f + 1f, cy + vh / 2f + 1f, Math.round(90 * lost));
            video(c, cx - vw / 2f, cy - vh / 2f, vw, vh);
            c.restoreToCount(layer);
        }

        // The phone.
        box(c, cx - sw / 2f - 4f, cy - sh / 2f - 4f, cx + sw / 2f + 4f, cy + sh / 2f + 4f, r + 4f, dark ? 0xFF5A5A5E : 0xFF2C2C2E);
        box(c, cx - sw / 2f - 2.6f, cy - sh / 2f - 2.6f, cx + sw / 2f + 2.6f, cy + sh / 2f + 2.6f, r + 2.6f, 0xFF000000);
        c.save();
        screen.rewind();
        screen.addRoundRect(cx - sw / 2f, cy - sh / 2f, cx + sw / 2f, cy + sh / 2f, r, r, Path.Direction.CW);
        c.clipPath(screen);
        video(c, cx - vw / 2f, cy - vh / 2f, vw, vh);
        float right = cx + sw / 2f, bottom = cy + sh / 2f;
        icon(c, "heart", right - 11f, bottom - 74f, 11f, 0xFFFFFFFF, 2f, 255);
        icon(c, "comment", right - 11f, bottom - 57f, 11f, 0xFFFFFFFF, 2f, 255);
        icon(c, "message", right - 11f, bottom - 40f, 11f, 0xFFFFFFFF, 2f, 255);
        avatar(c, cx - sw / 2f + 13f, bottom - 38f, 5.5f, 3, false);
        words(c, cx - sw / 2f + 22f, bottom - 40f, 28f, 4f, 0xFFFFFFFF);
        c.restore();
    }

    private void video(Canvas c, float l, float t, float vw, float vh) {
        photo(c, l, t, vw, vh, 0, 0f);
        double beat = resting() ? 0 : clock() / 1100.0;
        balloon(c, l + vw * 0.105f, t + vh * (0.3f + 0.018f * (float) Math.sin(beat)), vw * 0.085f, 0xFFFF5A4F);
        balloon(c, l + vw * 0.895f, t + vh * (0.4f + 0.018f * (float) Math.sin(beat + 2.2)), vw * 0.085f, 0xFFFFC53A);
    }

    private void balloon(Canvas c, float x, float y, float r, int color) {
        paint.setShader(null);
        paint.setColor(0xCCFFFFFF);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(r * 0.1f);
        c.drawLine(x - r * 0.55f, y + r * 0.8f, x - r * 0.25f, y + r * 1.75f, paint);
        c.drawLine(x + r * 0.55f, y + r * 0.8f, x + r * 0.25f, y + r * 1.75f, paint);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(color);
        path.rewind();
        path.moveTo(x - r, y);
        path.cubicTo(x - r, y - r * 1.33f, x + r, y - r * 1.33f, x + r, y);
        path.cubicTo(x + r, y + r * 0.6f, x + r * 0.4f, y + r * 0.95f, x + r * 0.3f, y + r * 1.25f);
        path.lineTo(x - r * 0.3f, y + r * 1.25f);
        path.cubicTo(x - r * 0.4f, y + r * 0.95f, x - r, y + r * 0.6f, x - r, y);
        path.close();
        c.drawPath(path, paint);
        paint.setColor(0x59FFFFFF);
        c.drawOval(x - r * 0.32f, y - r, x + r * 0.32f, y + r * 1.25f, paint);
        box(c, x - r * 0.32f, y + r * 1.6f, x + r * 0.32f, y + r * 2.1f, r * 0.12f, 0xFF6B4A2F);
    }
}
