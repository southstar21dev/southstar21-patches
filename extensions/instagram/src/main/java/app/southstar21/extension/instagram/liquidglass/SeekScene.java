package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Shader;

import java.util.function.Consumer;

import app.southstar21.extension.instagram.preview.SwitchScene;
import app.southstar21.extension.instagram.settings.BooleanSetting;

/** The bottom of a reel, close up, with the real glass seek bar: what the scenes of its options share. */
@SuppressLint("ViewConstructor")
abstract class SeekScene extends SwitchScene {
    /** How much bigger than on the phone it's shown. */
    static final float CLOSE = 1.6f;

    private final GlassSeekBar bar;
    private final Consumer<Canvas> reel = this::reel;
    private final LinearGradient shade = new LinearGradient(0, 0, 0, 1, 0x00000000, 0x99000000, Shader.TileMode.CLAMP);

    SeekScene(Activity activity, BooleanSetting option) {
        super(activity, LiquidGlassNavBarPatch.EFFECTS, option);
        bar = new GlassSeekBar(density * CLOSE);
    }

    /** The reel, its caption and buttons, and the seek bar over them from {@code left} to {@code right}. */
    final void drawReel(Canvas c, float left, float right, float cy, float p, boolean held, float thick, float floating) {
        c.save();
        c.scale(1f / density, 1f / density);
        reel(c);
        c.restore();
        chrome(c, cy);
        c.save();
        c.scale(1f / density, 1f / density);
        bar.act(getContext(), reel, left * density, right * density, cy * density, p, held, thick, floating);
        bar.draw(c);
        c.restore();
    }

    /** The reel's video, in px: it drifts a little, so it plays. */
    private void reel(Canvas c) {
        c.save();
        c.scale(density, density);
        float drift = resting() ? 0f : (float) Math.sin(clock() / 1500.0) * 8f;
        photo(c, drift - 10f, -30f, w + 20f, h + 36f, 1, 0f);
        c.translate(0f, h * 0.4f);
        c.scale(1f, h * 0.6f);
        paint.setColor(0xFF000000);
        paint.setShader(shade);
        c.drawRect(0f, 0f, w, 1f, paint);
        paint.setShader(null);
        c.restore();
    }

    private void chrome(Canvas c, float cy) {
        avatar(c, 38f, cy - 88f, 15f, 3, false);
        words(c, 62f, cy - 93f, 82f, 10f, 0xFFFFFFFF);
        words(c, 23f, cy - 62f, w * 0.42f, 8f, 0xB3FFFFFF);
        icon(c, "heart", w - 34f, 34f, 28f, 0xFFFFFFFF, 2f, 255);
        icon(c, "comment", w - 34f, 78f, 28f, 0xFFFFFFFF, 2f, 255);
    }
}
