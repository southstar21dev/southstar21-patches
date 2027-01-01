package app.southstar21.extension.instagram.download;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

import app.southstar21.extension.instagram.liquidglass.FloatingGlass;
import app.southstar21.extension.instagram.preview.Hero;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.Setting;
import app.southstar21.extension.shared.settings.Tr;

/**
 * Download button's header: a post and a reel next to each other, each with the button
 * where the patch puts it. Switching a place off folds its button away.
 */
final class DownloadHero extends Hero {
    private final Spring post, reel;

    /** With the style Liquid Glass the sheet's banner lies over the two, in its glass, else null. */
    private final FloatingGlass glass;
    private final RectF pane = new RectF();

    private DownloadHero(Activity activity) {
        super(activity, DownloadPatch.SETTINGS);
        glass = !FloatingGlass.wanted(activity) ? null : new FloatingGlass(this, canvas -> {
            canvas.scale(density, density);
            pictures(canvas);
        }, density, dark, dark ? 0xFF1C1C21 : 0xFFF9F9FB);
        post = bouncy(shown(DownloadPatch.IN_FEED));
        reel = bouncy(shown(DownloadPatch.IN_REELS));
    }

    static View create(Activity activity) {
        return new DownloadHero(activity);
    }

    private float shown(BooleanSetting s) {
        return patch.enabled.get() && s.get() ? 1f : 0f;
    }

    @Override
    protected String word(BooleanSetting s, boolean on) {
        return s == DownloadPatch.AT_ONCE ? super.word(s, on) : on ? "Shown" : "Hidden";
    }

    @Override
    protected void update(Setting setting) {
        post.to(shown(DownloadPatch.IN_FEED));
        reel.to(shown(DownloadPatch.IN_REELS));
    }

    @Override
    protected void paintHero(Canvas c) {
        pictures(c);
        if (glass != null) banner(c, Math.min(1f, Math.max(0f, Math.max(post.x, reel.x))));
    }

    /** The banner a finished save draws in to. */
    private void banner(Canvas c, float there) {
        if (there < 0.01f) return;
        float cx = w / 2f, y = 226f, half = 68f * there, high = 19f * there;
        rect.set(cx - half, y - high, cx + half, y + high);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(dark ? 0xFF1C1C21 : 0xFFF9F9FB);
        paint.setShadowLayer(14f, 0f, 6f, 0x40000000);
        c.drawRoundRect(rect, high, high, paint);
        paint.clearShadowLayer();
        pane.set(rect.left * density, rect.top * density, rect.right * density, rect.bottom * density);
        glass.shape(pane, high * density, there);
        c.save();
        c.scale(1f / density, 1f / density);
        glass.draw(c);
        c.restore();
        if (there < 0.9f) return;
        String words = Tr.t("Saved");
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(ink);
        paint.setTextSize(13f);
        paint.setFakeBoldText(true);
        paint.setTextAlign(Paint.Align.CENTER);
        c.drawText(words, cx + 10f, y + 4.6f, paint);
        float tick = cx + 10f - paint.measureText(words) / 2f - 14f;
        paint.setFakeBoldText(false);
        paint.setTextAlign(Paint.Align.LEFT);
        icon(c, "download", tick, y, 17f, dark ? 0xFF30D158 : 0xFF34C759, 2.4f, 1f);
    }

    private void pictures(Canvas c) {
        float cx = w / 2f, cy = 158f;
        glow(c, cx, cy, 160f, 0xFF34C759, 1f);
        float cw = Math.min(96f, (w - 84f) / 3f), gap = 16f, top = cy - 80f;

        // The post: its buttons under the picture.
        float mid = cx - cw - gap / 2f;
        rect.set(mid, top, mid + cw, top + 160f);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(dark ? 0xFF2C2C2E : 0xFFFFFFFF);
        paint.setShadowLayer(18f, 0f, 8f, dark ? 0x73000000 : 0x2E000000);
        c.drawRoundRect(rect, 16f, 16f, paint);
        paint.clearShadowLayer();
        paint.setShader(new LinearGradient(mid, top, mid + cw, top + 120f, 0xFF3FD0C9, 0xFF5B8CFF, Shader.TileMode.CLAMP));
        rect.set(mid + 6f, top + 6f, mid + cw - 6f, top + 122f);
        c.drawRoundRect(rect, 11f, 11f, paint);
        paint.setShader(null);
        float by = top + 141f;
        icon(c, "heart", mid + 18f, by, 15f, ink, 2f, 1f);
        icon(c, "comment", mid + 38f, by, 15f, ink, 2f, 1f);
        float x = mid + cw - 18f, b = Math.max(0f, post.x);
        if (b > 0.01f) {
            c.save();
            c.scale(b, b, x, by);
            icon(c, "download", x, by, 17f, dark ? 0xFF30D158 : 0xFF34C759, 2.4f, 1f);
            c.restore();
        }

        // The reel: its buttons in a column on the right.
        float right = mid + cw + gap;
        card(c, right, top, cw, 160f, 0xFFFFB340, 0xFFFF5E5E);
        icon(c, "heart", right + cw - 16f, top + 92f, 15f, 0xFFFFFFFF, 2f, 1f);
        icon(c, "comment", right + cw - 16f, top + 116f, 15f, 0xFFFFFFFF, 2f, 1f);
        icon(c, "message", right + cw - 16f, top + 140f, 15f, 0xFFFFFFFF, 2f, 1f);
        button(c, right + cw - 16f, top + 66f, reel.x);
    }

    private void card(Canvas c, float l, float t, float cw, float ch, int from, int to) {
        rect.set(l, t, l + cw, t + ch);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(l, t, l + cw, t + ch, from, to, Shader.TileMode.CLAMP));
        paint.setColor(0xFF000000);
        paint.setShadowLayer(18f, 0f, 8f, dark ? 0x73000000 : 0x2E000000);
        c.drawRoundRect(rect, 16f, 16f, paint);
        paint.clearShadowLayer();
        paint.setShader(null);
    }

    /** The button on a picture: white, on a soft dark disc. */
    private void button(Canvas c, float x, float y, float scale) {
        float s = Math.max(0f, scale);
        if (s < 0.01f) return;
        c.save();
        c.scale(s, s, x, y);
        paint.setColor(0x40000000);
        c.drawCircle(x, y, 12f, paint);
        icon(c, "download", x, y, 16f, 0xFFFFFFFF, 2.4f, 1f);
        c.restore();
    }
}
