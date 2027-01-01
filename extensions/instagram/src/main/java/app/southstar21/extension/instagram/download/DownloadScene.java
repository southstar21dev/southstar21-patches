package app.southstar21.extension.instagram.download;

import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

import app.southstar21.extension.instagram.liquidglass.FloatingGlass;
import app.southstar21.extension.instagram.preview.Scene;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.Setting;
import app.southstar21.extension.shared.settings.Tr;

/**
 * A post or a reel with the button: a finger taps it, the sheet comes out of it, and once everything is
 * saved it draws in to the small banner. While it's switched off there is no button.
 */
final class DownloadScene extends Scene {
    private static final long SHEET_MS = 6400, AT_ONCE_MS = 4600;
    private static final int GREEN = 0xFF35B870;

    /** The sheet's own glass with the style Liquid Glass, over this picture, else null. */
    private final FloatingGlass glass;
    private final RectF pane = new RectF();

    private DownloadScene(Activity activity, Setting focus) {
        super(activity, DownloadPatch.SETTINGS, focus);
        glass = !FloatingGlass.wanted(activity) ? null : new FloatingGlass(this, canvas -> {
            canvas.scale(density, density);
            canvas.drawColor(bg);
            if (focus == DownloadPatch.IN_REELS) reel(canvas);
            else post(canvas);
        }, density, dark, dark ? 0xFF1C1C21 : 0xFFF9F9FB);
    }

    static View create(Activity activity, Setting focus) {
        return new DownloadScene(activity, focus);
    }

    @Override
    protected String word(BooleanSetting s, boolean on) {
        return s == DownloadPatch.AT_ONCE ? super.word(s, on) : on ? "Shown" : "Hidden";
    }

    @Override
    protected void paintScene(Canvas c) {
        if (focus == DownloadPatch.IN_REELS) {
            reel(c);
            button(c, on(DownloadPatch.IN_REELS), w - 28f, h - 34f - 3 * 42f, 0xFFFFFFFF);
        } else {
            post(c);
            // The preview of Save right away needs a button to tap, wherever it's switched on.
            boolean on = on(DownloadPatch.IN_FEED) || focus == patch.enabled && patchOn() || focus == DownloadPatch.AT_ONCE;
            button(c, on, w - 62f, h - 28f, ink);
        }
    }

    /** The post without its Download button: also what lies behind the glass. */
    private void post(Canvas c) {
        avatar(c, 24f, 24f, 12f, 0, true);
        words(c, 44f, 20f, 70f, 8f, ink);
        float bottom = h - 52f;
        photo(c, 0f, 46f, w, bottom - 46f, 1, 0f);
        float y = bottom + 24f;
        icon(c, "heart", 24f, y, 24f, ink, 2f, 255);
        icon(c, "comment", 62f, y, 24f, ink, 2f, 255);
        icon(c, "message", 100f, y, 24f, ink, 2f, 255);
        // Save: a bookmark.
        float x = w - 24f;
        path.reset();
        path.moveTo(x - 7f, y - 10f);
        path.lineTo(x + 7f, y - 10f);
        path.lineTo(x + 7f, y + 10f);
        path.lineTo(x, y + 3f);
        path.lineTo(x - 7f, y + 10f);
        path.close();
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2f);
        paint.setColor(ink);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void reel(Canvas c) {
        photo(c, 0f, 0f, w, h, 2, 0f);
        String[] icons = {"heart", "comment", "message"};
        float x = w - 28f, y = h - 34f;
        for (int i = 0; i < 3; i++) icon(c, icons[2 - i], x, y - i * 42f, 25f, 0xFFFFFFFF, 2.1f, 255);
        avatar(c, 28f, h - 40f, 13f, 3, false);
        words(c, 50f, h - 44f, 80f, 8f, 0xFFFFFFFF);
    }

    /** The button, the tap on it, and what comes out of it. */
    private void button(Canvas c, boolean on, float x, float y, int color) {
        if (!on) return;
        if (resting()) {
            icon(c, "download", x, y, 25f, color, 2.2f, 255);
            return;
        }
        if (on(DownloadPatch.AT_ONCE)) atOnce(c, x, y, color);
        else sheet(c, x, y, color);
    }

    private void sheet(Canvas c, float x, float y, int color) {
        long t = beat(SHEET_MS);
        float out = spring(t, 1100), saving = span(t, 2700, 3000), done = span(t, 3900, 4100),
                small = spring(t, 4300), back = ease(span(t, 5700, 6100));
        if (out <= 0f || back >= 1f) icon(c, "download", x, y, 25f, color, 2.2f, 255);
        else if (small > 0f) check(c, x, y, 1f, color);
        if (t < 1100) finger(c, x, y, t < 700 ? 0f : t < 950 ? 1f : 1f - span(t, 950, 1100));
        if (out <= 0f || back >= 1f) return;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(glass != null ? 0x3D000000 : 0x66000000, Math.min(1f, out) * (1f - Math.min(1f, small))));
        c.drawRect(0f, 0f, w, h, paint);

        // From the button to the sheet to the banner to the button: one shape all the way.
        float full = Math.min(148f, h - 16f), bw = Math.min(176f, w - 24f);
        float l = lerp(lerp(lerp(x - 12f, 10f, out), (w - bw) / 2f, small), x - 12f, back),
                r = lerp(lerp(lerp(x + 12f, w - 10f, spring(t, 1140)), (w + bw) / 2f, small), x + 12f, back),
                top = lerp(lerp(lerp(y - 12f, h - 8f - full, spring(t, 1210)), h - 52f, small), y - 12f, back),
                bottom = lerp(lerp(lerp(y + 12f, h - 8f, spring(t, 1080)), h - 14f, small), y + 12f, back);
        rect.set(l, top, Math.max(l + 20f, r), Math.max(top + 20f, bottom));
        float radius = Math.min(22f, Math.min(rect.width(), rect.height()) / 2f);
        card(c, radius, Math.max(span(t, 1400, 1650), Math.min(1f, small)) * (1f - back));

        float shown = span(t, 1400, 1650) * (1f - span(t, 4300, 4420));
        if (shown > 0f) {
            float cx = w / 2f, sheetTop = h - 8f - full, pillY = h - 8f - 27f, n = 4, sw = Math.min(40f, (w - 60f) / n - 8f);
            sayCentered(c, Tr.t(saving > 0f ? done > 0f ? "Saved" : "Saving" : "Save to gallery"), cx, sheetTop + 26f, 14f,
                    withAlpha(ink, shown), true);
            for (int i = 0; i < n; i++) {
                float px = cx + (i - (n - 1) / 2f) * (sw + 8f), py = sheetTop + 65f;
                float fly = ease(span(t, 2950 + i * 180, 3300 + i * 180));
                box(c, px - sw / 2f, py - 26f, px + sw / 2f, py + 26f, 9f, withAlpha(chip, shown));
                if (fly >= 1f) check(c, px, py, 0.7f, withAlpha(GREEN, shown));
                float s = 1f - 0.85f * fly;
                if (fly >= 0.98f || shown < 0.5f) continue;
                c.save();
                c.translate(lerp(px, cx, fly * fly), lerp(py, pillY, fly));
                c.scale(s, s);
                photo(c, -sw / 2f, -26f, sw, 52f, i, 9f);
                c.restore();
            }
            float half = lerp((w - 48f) / 2f, 17f, ease(saving));
            box(c, cx - half, pillY - 17f, cx + half, pillY + 17f, 17f, withAlpha(ACCENT, shown));
            if (saving > 0f) ring(c, cx, pillY, 21f, span(t, 2950, 3850), done > 0f, shown);
            if (done > 0f) check(c, cx, pillY, 0.8f, withAlpha(0xFFFFFFFF, shown));
            else icon(c, "download", cx, pillY, 20f, 0xFFFFFFFF, 2.2f, Math.round(255 * shown));
        }
        banner(c, t, 4650, 5650, h - 33f);
    }

    /** Without the sheet: the ring in the button, then the banner. */
    private void atOnce(Canvas c, float x, float y, int color) {
        long t = beat(AT_ONCE_MS);
        float saving = span(t, 1050, 1200), done = span(t, 2300, 2400), small = spring(t, 2500), back = ease(span(t, 4000, 4350));
        if (done > 0f && back < 1f) check(c, x, y, 1f, color);
        else icon(c, "download", x, y, saving > 0f && back < 1f ? 18f : 25f, color, 2.2f, 255);
        if (saving > 0f && done < 1f) ring(c, x, y, 17f, span(t, 1150, 2250), false, saving);
        if (t < 1100) finger(c, x, y, t < 700 ? 0f : t < 950 ? 1f : 1f - span(t, 950, 1100));
        if (small <= 0f || back >= 1f) return;
        float bw = Math.min(176f, w - 24f), part = small * (1f - back);
        rect.set(lerp(x - 12f, (w - bw) / 2f, part), lerp(y - 12f, h - 52f, part), lerp(x + 12f, (w + bw) / 2f, part),
                lerp(y + 12f, h - 14f, part));
        card(c, Math.min(19f, Math.min(rect.width(), rect.height()) / 2f), part);
        banner(c, t, 2800, 3950, h - 33f);
    }

    /**
     * The shape in {@link #rect}: the card with its shadow, and the sheet's glass on it with the style
     * Liquid Glass. {@code words} is how much there is to read on it.
     */
    private void card(Canvas c, float radius, float words) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(dark ? 0xFF1C1C21 : 0xFFF9F9FB);
        paint.setShadowLayer(12f, 0f, 5f, 0x59000000);
        c.drawRoundRect(rect, radius, radius, paint);
        paint.clearShadowLayer();
        if (glass == null) return;
        pane.set(rect.left * density, rect.top * density, rect.right * density, rect.bottom * density);
        glass.shape(pane, radius * density, words);
        c.save();
        c.scale(1f / density, 1f / density);
        glass.draw(c);
        c.restore();
    }

    /** What's in the banner: two of the photos, and how it went. */
    private void banner(Canvas c, long t, long from, long to, float y) {
        float a = span(t, from, from + 200) * (1f - span(t, to, to + 120));
        if (a <= 0f) return;
        String done = Tr.f("%d photos saved", 4);
        float tw = measure(done, 13f, true), l = w / 2f - (tw + 32f) / 2f, s = Math.min(1f, a);
        for (int i = 1; i >= 0; i--) {
            c.save();
            c.translate(l + 11f + i * 4f, y);
            c.rotate(-5f + i * 9f);
            c.scale(s, s);
            photo(c, -9f, -12f, 18f, 24f, i, 5f);
            c.restore();
        }
        say(c, done, l + 32f, y + 4.6f, 13f, withAlpha(ink, a), true);
    }

    private void ring(Canvas c, float x, float y, float r, float part, boolean done, float a) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeWidth(2.6f);
        paint.setColor(withAlpha(line, a));
        c.drawCircle(x, y, r, paint);
        paint.setColor(withAlpha(done ? GREEN : ACCENT, a));
        rect.set(x - r, y - r, x + r, y + r);
        c.drawArc(rect, -90f, 360f * part, false, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void check(Canvas c, float x, float y, float s, int color) {
        c.save();
        c.translate(x - 12f * s, y - 12f * s);
        c.scale(s, s);
        ShotView.mark(path, 1f);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(2.6f);
        paint.setColor(color);
        c.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        c.restore();
    }

    /** From 0 to 1 after {@code from}, a little past it on the way, like the sheet's own springs. */
    private static float spring(long t, long from) {
        if (t <= from) return 0f;
        float s = (t - from) / 1000f;
        return 1f - (float) (Math.exp(-9.5f * s) * Math.cos(6.5f * s));
    }
}
