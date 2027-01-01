package app.southstar21.extension.instagram.preview;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.PatchSettings;

/**
 * A scene for one switch that plays the same short act over and over, with the switch off or on:
 * picking the other one changes the picture over, then the act starts again. It opens on Off and
 * turns On by itself. No caption: the sheet has the name above and Off and On below.
 */
@SuppressLint("ViewConstructor")
public abstract class SwitchScene extends Scene {
    /** How long it stays Off as it opens, and how long changing over takes. */
    private static final long LEAD_MS = 700, CHANGE_MS = 520;

    private final BooleanSetting option;
    private float from;
    private long lead = LEAD_MS;

    protected SwitchScene(Context context, PatchSettings patch, BooleanSetting option) {
        super(context, patch, option);
        this.option = option;
    }

    @Override
    public void force(BooleanSetting setting, boolean on) {
        from = shown();
        lead = 0;
        super.force(setting, on);
    }

    @Override
    protected boolean captioned() {
        return false;
    }

    /** How far the picture is the one with the switch on, 0 to 1. */
    protected float shown() {
        float to = on(option) ? 1f : 0f;
        return resting() ? to : lerp(from, to, ease((clock() - lead) / (float) CHANGE_MS));
    }

    /** Milliseconds into the act, which starts once the picture has changed over; 0 until then. */
    protected long act(long period) {
        return Math.max(0, clock() - lead - CHANGE_MS) % period;
    }

    /** 0 until {@code from}, then 1 until {@code to}, eased at both ends. */
    protected static float during(long t, long from, long to, long fade) {
        return span(t, from, from + fade) * (1f - span(t, to - fade, to));
    }

    /** A spring's way from 0 to 1, a little past it and back, {@code ms} after it was let go. */
    protected static float spring(long ms) {
        return ms <= 0 ? 0f : 1f - (float) (Math.exp(-ms / 85.0) * Math.cos(ms / 95.0));
    }

    /** A finger on a page of the theme's own color: it draws in a little as it presses, {@code a} 0 to 1. */
    protected void touch(Canvas c, float cx, float cy, float a) {
        if (a <= 0f) return;
        float r = 21f - 5f * a;
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(withAlpha(dark ? 0x73FFFFFF : 0x4D3C3C43, a));
        c.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.5f);
        paint.setColor(withAlpha(dark ? 0x99FFFFFF : 0xE6FFFFFF, a));
        c.drawCircle(cx, cy, r, paint);
        paint.setStyle(Paint.Style.FILL);
    }
}
