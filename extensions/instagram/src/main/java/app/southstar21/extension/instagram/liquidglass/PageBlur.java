package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.graphics.Canvas;
import android.graphics.RecordingCanvas;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.os.Build;

import java.util.function.Consumer;

/** A scene's page, recorded once and drawn blurred, for the scenes that blur theirs. Counted in px. */
@SuppressLint("NewApi")
final class PageBlur {
    private final RenderNode page = new RenderNode("PreviewPage");
    private int w, h;

    /** Only once {@link #works} says so. */
    PageBlur(RenderEffect effect) {
        page.setRenderEffect(effect);
    }

    /** Whether there's a blur to draw: Android 12, and a canvas of the screen. */
    static boolean works(Canvas c) {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && c.isHardwareAccelerated();
    }

    /** Draws {@code drawing}, {@code w} by {@code h}, blurred, at {@code alpha} 0 to 1. */
    void draw(Canvas c, int w, int h, float alpha, Consumer<Canvas> drawing) {
        if (this.w != w || this.h != h || !page.hasDisplayList()) {
            this.w = w;
            this.h = h;
            page.setPosition(0, 0, w, h);
            RecordingCanvas rc = page.beginRecording(w, h);
            try {
                drawing.accept(rc);
            } finally {
                page.endRecording();
            }
        }
        page.setAlpha(alpha);
        c.drawRenderNode(page);
    }
}
