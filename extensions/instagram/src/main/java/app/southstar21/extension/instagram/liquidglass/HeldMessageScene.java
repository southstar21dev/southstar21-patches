package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.RenderEffect;
import android.graphics.Shader;

import java.util.function.Consumer;

import app.southstar21.extension.instagram.preview.SwitchScene;

/**
 * A chat: a finger holds one message, and Instagram's reactions and actions open around it. With the
 * option on, the rest of the chat blurs and darkens behind it, and the message stays sharp.
 */
@SuppressLint({"ViewConstructor", "NewApi"})
final class HeldMessageScene extends SwitchScene {
    private static final long LOOP = 5000;
    private static final float HELD_TOP = 92f, HELD_H = 34f, ITEM = 27f;
    private static final String MESSAGE = "you have to see this";

    private PageBlur blur;
    private final Consumer<Canvas> chat = this::chat;
    private LinearGradient sent;

    HeldMessageScene(Activity activity) {
        super(activity, LiquidGlassNavBarPatch.EFFECTS, LiquidGlassNavBarPatch.HELD_MESSAGE);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        sent = new LinearGradient(0, 0, 0, h / density, 0xFFB13BE0, 0xFF4A5BF5, Shader.TileMode.CLAMP);
    }

    @Override
    protected void paintScene(Canvas c) {
        long t = act(LOOP);
        float press = resting() ? 0f : during(t, 350, 1300, 200);
        float open = resting() ? 1f : during(t, 900, 4300, 180);

        messages(c);
        float away = open * shown();
        if (away > 0f) {
            c.save();
            c.scale(1f / density, 1f / density);
            if (PageBlur.works(c)) {
                float r = HeldMessageBlur.BLUR_DP * density;
                if (blur == null) blur = new PageBlur(RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP));
                blur.draw(c, getWidth(), getHeight(), away, chat);
            }
            c.restore();
            paint.setColor(withAlpha((dark ? HeldMessageBlur.DIM_DARK : HeldMessageBlur.DIM_LIGHT) << 24, away));
            c.drawRect(0f, 0f, w, h, paint);
        }

        // The message gives under the finger, and comes back as its menu opens.
        float squeeze = resting() ? 1f : 1f - 0.05f * span(t, 400, 850) * (1f - span(t, 900, 1100));
        c.save();
        c.scale(squeeze, squeeze, 80f, HELD_TOP + HELD_H / 2f);
        float mw = measure(MESSAGE, 14f, false) + 28f;
        box(c, 42f, HELD_TOP, 42f + mw, HELD_TOP + HELD_H, 17f, dark ? 0xFF2C2C30 : 0xFFEFEFEF);
        say(c, MESSAGE, 56f, HELD_TOP + 22f, 14f, ink, false);
        c.restore();

        if (open > 0f) {
            float s = resting() ? 1f : lerp(0.75f, 1f, t < 4000 ? spring(t - 900) : 1f);
            reactions(c, open, s);
            actions(c, open, s);
        }
        touch(c, 42f + mw * 0.7f, HELD_TOP + HELD_H / 2f + 3f, press);
    }

    private int surface() {
        return dark ? 0xFF262626 : 0xFFFFFFFF;
    }

    private static final String[] FACES = {"\u2764\uFE0F", "\uD83D\uDE02", "\uD83D\uDE2E", "\uD83D\uDE22", "\uD83D\uDC4D"};

    private void reactions(Canvas c, float a, float s) {
        float l = 42f, bottom = HELD_TOP - 8f, pw = 176f;
        c.save();
        c.scale(s, s, l + 20f, bottom);
        int layer = c.saveLayerAlpha(l - 16f, bottom - 54f, l + pw + 16f, bottom + 18f, Math.round(255 * a));
        paint.setShadowLayer(10f, 0f, 2f, dark ? 0x80000000 : 0x33000000);
        box(c, l, bottom - 36f, l + pw, bottom, 18f, surface());
        paint.clearShadowLayer();
        for (int i = 0; i < FACES.length; i++) sayCentered(c, FACES[i], l + pw * (i + 0.5f) / FACES.length, bottom - 11f, 19f, ink, false);
        c.restoreToCount(layer);
        c.restore();
    }

    private void actions(Canvas c, float a, float s) {
        float l = 42f, top = HELD_TOP + HELD_H + 8f, aw = 148f, ah = 2 * ITEM + 6f;
        c.save();
        c.scale(s, s, l + 20f, top);
        int layer = c.saveLayerAlpha(l - 16f, top - 14f, l + aw + 16f, top + ah + 18f, Math.round(255 * a));
        paint.setShadowLayer(10f, 0f, 2f, dark ? 0x80000000 : 0x33000000);
        box(c, l, top, l + aw, top + ah, 14f, surface());
        paint.clearShadowLayer();
        String[] icons = {"comment", "copy"};
        for (int i = 0; i < 2; i++) {
            float y = top + 3f + ITEM * (i + 0.5f);
            icon(c, icons[i], l + 20f, y, 16f, ink);
            words(c, l + 38f, y - 4f, i == 0 ? 56f : 78f, 8f, withAlpha(ink, 0.85f));
        }
        c.restoreToCount(layer);
        c.restore();
    }

    /** The chat without the held message, in px. */
    private void chat(Canvas c) {
        c.save();
        c.scale(density, density);
        paint.setShader(null);
        paint.setColor(bg);
        c.drawRect(0f, 0f, w, h, paint);
        messages(c);
        c.restore();
    }

    private void messages(Canvas c) {
        // The other side's: a photo, and words after the held one.
        photo(c, 42f, -34f, 116f, 76f, 1, 16f);
        bubble(c, false, 52f, 82f, 132f);
        photo(c, 12f, HELD_TOP + HELD_H - 24f, 24f, 24f, 4, 12f);
        // Ours.
        bubble(c, true, 14f, 46f, 116f);
        photo(c, w - 14f - 92f, HELD_TOP + HELD_H + 8f, 92f, 62f, 3, 16f);
        bubble(c, false, HELD_TOP + HELD_H + 14f, HELD_TOP + HELD_H + 44f, 96f);
        bubble(c, true, h - 16f, h + 20f, 150f);
    }

    /** A message of soft words, on its side of the chat. */
    private void bubble(Canvas c, boolean ours, float top, float bottom, float bw) {
        float l = ours ? w - 14f - bw : 42f;
        paint.setShader(ours ? sent : null);
        paint.setColor(ours ? 0xFF000000 : dark ? 0xFF2C2C30 : 0xFFEFEFEF);
        rect.set(l, top, l + bw, bottom);
        c.drawRoundRect(rect, 16f, 16f, paint);
        paint.setShader(null);
        words(c, l + 15f, (top + bottom) / 2f - 4f, bw - 30f, 8f, ours ? 0xE6FFFFFF : withAlpha(ink, 0.7f));
    }
}
