package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Path;

import java.util.function.Consumer;

import app.southstar21.extension.instagram.preview.SwitchScene;

/**
 * The messages list: a finger holds a chat and its small menu springs open over the ones below, plain
 * or the real menus' frosted glass.
 */
@SuppressLint("ViewConstructor")
final class GlassMenuScene extends SwitchScene {
    private static final long LOOP = 4800;
    private static final float TOP = 40f, ROW = 48f, ITEM = 33f, RADIUS = 15f;
    private static final int RED = 0xFFED4956;
    /** The page is a small piece of the real one, so its blur is smaller too: the colors behind still show. */
    private static final float SMALL = 0.36f;

    private PageBlur blur;
    private final Consumer<Canvas> page = this::page;
    private final Path shape = new Path();
    private float menuW, menuH;

    GlassMenuScene(Activity activity) {
        super(activity, LiquidGlassNavBarPatch.EFFECTS, LiquidGlassNavBarPatch.GLASS_MENUS);
    }

    @Override
    protected void paintScene(Canvas c) {
        long t = act(LOOP);
        float glass = shown(), press = resting() ? 0f : during(t, 350, 1350, 200);
        float open = resting() ? 1f : t < 3900 ? spring(t - 900) : 1f - span(t, 3900, 4150);
        float seen = resting() ? 1f : during(t, 900, 4150, 160);

        list(c);
        if (press > 0f) {
            paint.setColor(withAlpha(ink, 0.07f * press));
            c.drawRect(0f, TOP, w, TOP + ROW, paint);
            chat(c, 0);
        }
        if (seen > 0f) {
            float l = 16f, top = TOP + ROW - 4f;
            menuW = Math.min(196f, w - 32f);
            menuH = 3 * ITEM + 6f;
            float s = lerp(0.7f, 1f, open);
            c.save();
            // It grows out of the chat above it.
            c.scale(s, s, l + 34f, top);
            c.translate(l, top);
            int layer = seen < 1f ? c.saveLayerAlpha(-20f, -20f, menuW + 20f, menuH + 24f, Math.round(255 * seen)) : c.save();
            menu(c, l, top, glass);
            c.restoreToCount(layer);
            c.restore();
        }
        touch(c, w * 0.62f, TOP + ROW / 2f, press);
    }

    /** The menu at 0, 0, which is {@code l}, {@code top} on the page: {@code glass} 0 to 1 of the way to frosted. */
    private void menu(Canvas c, float l, float top, float glass) {
        paint.setShadowLayer(12f, 0f, 3f, dark ? 0x99000000 : 0x40000000);
        box(c, 0f, 0f, menuW, menuH, RADIUS, dark ? 0xFF262626 : 0xFFFFFFFF);
        paint.clearShadowLayer();
        if (glass > 0f) {
            c.save();
            shape.rewind();
            shape.addRoundRect(0f, 0f, menuW, menuH, RADIUS, RADIUS, Path.Direction.CW);
            c.clipPath(shape);
            c.scale(1f / density, 1f / density);
            int layer = glass < 1f ? c.saveLayerAlpha(0f, 0f, menuW * density, menuH * density, Math.round(255 * glass)) : c.save();
            c.save();
            c.translate(-l * density, -top * density);
            if (PageBlur.works(c)) {
                float r = MenuGlass.BLUR_DP * SMALL * density * GlassLook.frost(GlassLook.SHARE);
                if (blur == null) blur = new PageBlur(MenuGlass.frost(r, r));
                blur.draw(c, getWidth(), getHeight(), 1f, page);
            } else {
                page(c);
            }
            c.restore();
            coat(c);
            c.restoreToCount(layer);
            c.restore();
        }
        String[] icons = {"message", "sound", "close"};
        float[] widths = {92f, 58f, 74f};
        for (int i = 0; i < 3; i++) {
            float y = 3f + ITEM * (i + 0.5f);
            int color = i == 2 ? RED : ink;
            icon(c, icons[i], 23f, y, 18f, color);
            words(c, 44f, y - 4f, widths[i], 8f, withAlpha(color, 0.85f));
        }
    }

    private void coat(Canvas c) {
        MenuGlass.coat(c, Math.round(menuW * density), Math.round(menuH * density), RADIUS * density, dark, density);
    }

    /** The page on its own, in px. */
    private void page(Canvas c) {
        c.save();
        c.scale(density, density);
        paint.setShader(null);
        paint.setColor(bg);
        c.drawRect(0f, 0f, w, h, paint);
        list(c);
        c.restore();
    }

    private void list(Canvas c) {
        say(c, "Messages", 16f, 27f, 18f, ink, true);
        for (int i = 0; TOP + i * ROW < h; i++) chat(c, i);
    }

    private static final int[] PEOPLE = {0xFFB65CFF, 0xFFFF4F81, 0xFF1E9BFF, 0xFFFFA51F};
    private static final float[] NAMES = {88f, 64f, 104f, 76f}, LINES = {150f, 178f, 122f, 160f};

    private void chat(Canvas c, int i) {
        float y = TOP + ROW * (i + 0.5f);
        paint.setShader(null);
        paint.setColor(PEOPLE[i % 4]);
        c.drawCircle(35f, y, 19f, paint);
        // A face's light: a head and shoulders.
        c.save();
        path.rewind();
        path.addCircle(35f, y, 19f, Path.Direction.CW);
        c.clipPath(path);
        paint.setColor(0xD9FFFFFF);
        c.drawCircle(35f, y - 4f, 6.5f, paint);
        c.drawCircle(35f, y + 17f, 12f, paint);
        c.restore();
        words(c, 64f, y - 11f, NAMES[i % 4], 8f, ink);
        words(c, 64f, y + 4f, LINES[i % 4], 7f, sub);
        if (i % 2 == 0) {
            paint.setColor(ACCENT);
            c.drawCircle(w - 22f, y, 4f, paint);
        }
    }
}
