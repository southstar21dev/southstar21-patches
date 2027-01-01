package app.southstar21.extension.instagram.liquidglass;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.DrawableWrapper;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.PopupWindow;

import app.southstar21.extension.instagram.Health;

/**
 * Glass on Instagram's small pop-up menus (its IgdsContextMenu: a held chat, a held message, the
 * menus beside a button).
 * <p>
 * Such a menu is a window of its own, so the glass can't record the page behind it like the sheets
 * do. It gets a still picture instead: one small copy of the page's window, asked for as the menu
 * opens, and a second one once the page has settled (a held message dims its chat after the menu is
 * up). The menu takes the touches meanwhile, so the page can't scroll away under it. The picture is
 * blurred once and drawn from there: an open menu costs nothing per frame.
 * <p>
 * This is the background of the menu's content. Until there is a picture, and whenever there can't
 * be one, it draws Instagram's own background.
 */
@SuppressLint("NewApi")
final class MenuGlass extends Drawable {
    private static final Health.Feature MENUS = Health.feature("Liquid Glass", "Glass menus");
    /** As strong as the sheets' blur, so they are the same material. */
    static final float BLUR_DP = 44f;
    private static final float SHEEN_DP = 60f;
    /** The still picture is this many times smaller than the window. */
    private static final int SMALLER = 6;
    /** When the page behind the menu has come to rest: Instagram's own dimming is over by then. */
    private static final long SETTLED_MS = 320;
    /** How much of the light along the top edge is left at the bottom. */
    private static final float RIM_BELOW = 0.3f;
    /** Times it went wrong since Instagram started: it stays off after a few. */
    private static final int MAX_ERRORS = 2;
    private static int errors;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    /** Instagram is about to show {@code menu} beside {@code anchor}. */
    static void opening(PopupWindow menu, View anchor) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || errors >= MAX_ERRORS) return;
        try {
            View content = menu.getContentView();
            if (content == null || anchor == null || !anchor.isAttachedToWindow()) return;
            Drawable now = unwrapped(content.getBackground());
            // The same menu shown again: its background is ours already.
            Drawable own = now instanceof MenuGlass ? ((MenuGlass) now).own : now;
            if (own == null) return;
            Window page = pageOf(anchor);
            if (page == null) {
                if (now != own) content.setBackground(own);
                return;
            }
            MenuGlass glass = new MenuGlass(menu, content, own, page);
            glass.copy();
            content.setBackground(glass);
        } catch (Throwable t) {
            failed(t);
        }
    }

    private static void failed(Throwable t) {
        errors++;
        Health.report(MENUS, t);
    }

    /** Instagram's rounded views put what they are given into a wrapper that cuts their corners. */
    private static Drawable unwrapped(Drawable d) {
        return d instanceof DrawableWrapper ? ((DrawableWrapper) d).getDrawable() : d;
    }

    /**
     * The window {@code anchor} is in, or null if that isn't its activity's own (there is no way to
     * a dialog's from here) or is one Android keeps out of pictures.
     */
    private static Window pageOf(View anchor) {
        Context context = anchor.getContext();
        while (!(context instanceof Activity) && context instanceof ContextWrapper) {
            context = ((ContextWrapper) context).getBaseContext();
        }
        if (!(context instanceof Activity)) return null;
        Window window = ((Activity) context).getWindow();
        if (window == null || window.peekDecorView() != anchor.getRootView()) return null;
        if ((window.getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) != 0) return null;
        return window;
    }

    private final PopupWindow menu;
    private final View content;
    private final Drawable own;
    private final Window page;
    private final boolean dark;
    private final float density;
    /** Where the content and the page's window are on screen. */
    private final int[] at = new int[2], pageAt = new int[2];
    /** What is shown, and what fades in over it. */
    private Pane shown, coming;
    private long since;
    private boolean settled;

    private MenuGlass(PopupWindow menu, View content, Drawable own, Window page) {
        this.menu = menu;
        this.content = content;
        this.own = own;
        this.page = page;
        density = content.getResources().getDisplayMetrics().density;
        dark = isDark(own, content);
    }

    /** By the menu's own color: Instagram has dark menus on light pages too. */
    private static boolean isDark(Drawable own, View content) {
        Bitmap dot = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888);
        Rect was = own.copyBounds();
        // Its middle, away from round corners.
        Canvas canvas = new Canvas(dot);
        canvas.translate(-200, -200);
        own.setBounds(0, 0, 400, 400);
        own.draw(canvas);
        own.setBounds(was);
        int color = dot.getPixel(0, 0);
        if (Color.alpha(color) >= 0x80) return Color.luminance(color | 0xFF000000) < 0.2f;
        return (content.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }

    // region The picture

    private void copy() {
        View decor = page.peekDecorView();
        if (decor == null || decor.getWidth() <= 0 || decor.getHeight() <= 0) return;
        Bitmap still = Bitmap.createBitmap(Math.max(1, decor.getWidth() / SMALLER),
                Math.max(1, decor.getHeight() / SMALLER), Bitmap.Config.ARGB_8888);
        try {
            PixelCopy.request(page, still, result -> {
                if (result == PixelCopy.SUCCESS) got(still);
            }, MAIN);
        } catch (IllegalArgumentException ignored) {
            // The page's window has no surface now: Instagram's background stays.
        }
    }

    private void got(Bitmap still) {
        Pane newest = coming != null ? coming : shown;
        // Nothing changed behind the menu.
        if (newest != null && newest.still.sameAs(still)) return;
        if (coming != null) shown = coming;
        coming = new Pane(still);
        since = ValueAnimator.areAnimatorsEnabled() ? SystemClock.uptimeMillis() : 0;
        invalidateSelf();
        if (settled) return;
        settled = true;
        MAIN.postDelayed(() -> {
            if (!menu.isShowing()) return;
            try {
                copy();
            } catch (Throwable t) {
                failed(t);
            }
        }, SETTLED_MS);
    }

    /**
     * The pixels of the still picture the glass needs along one side, from {@code out[0]} up to
     * {@code out[1]}: what is behind {@code size} px of menu at {@code at}, and what the blur
     * reaches on both sides of it. Whole pixels, and none past the picture: half a pixel of nothing
     * at the end would be smeared over the edge by the blur.
     */
    static void span(int at, int size, float blur, float scale, int pixels, int[] out) {
        int from = (int) Math.floor((at - blur) / scale), to = (int) Math.ceil((at + size + blur) / scale);
        out[0] = Math.max(0, Math.min(pixels - 1, from));
        out[1] = Math.max(out[0] + 1, Math.min(pixels, to));
    }

    // endregion

    /** One still picture as finished glass. */
    private final class Pane {
        final Bitmap still;
        private final RenderNode behind = new RenderNode("MenuBehind"), glass = new RenderNode("MenuGlass");
        private int x, y, w, h, look = -1;

        Pane(Bitmap still) {
            this.still = still;
        }

        void draw(Canvas canvas, Rect b, float alpha) {
            content.getLocationOnScreen(at);
            page.getDecorView().getLocationOnScreen(pageAt);
            int x = at[0] - pageAt[0], y = at[1] - pageAt[1];
            if (!glass.hasDisplayList() || x != this.x || y != this.y || b.width() != w || b.height() != h
                    || look != GlassLook.version()) {
                this.x = x;
                this.y = y;
                w = b.width();
                h = b.height();
                look = GlassLook.version();
                record();
            }
            glass.setAlpha(alpha);
            int save = canvas.save();
            canvas.translate(b.left, b.top);
            canvas.drawRenderNode(glass);
            canvas.restoreToCount(save);
        }

        private void record() {
            View decor = page.getDecorView();
            float sx = decor.getWidth() / (float) still.getWidth(), sy = decor.getHeight() / (float) still.getHeight();
            float blur = BLUR_DP * density * GlassLook.frost(GlassLook.SHARE);
            int[] across = new int[2], down = new int[2];
            span(x, w, blur, sx, still.getWidth(), across);
            span(y, h, blur, sy, still.getHeight(), down);
            int nw = across[1] - across[0], nh = down[1] - down[0];
            behind.setPosition(0, 0, nw, nh);
            RecordingCanvas rc = behind.beginRecording(nw, nh);
            try {
                // Where a video plays in a layer of its own the picture is empty.
                rc.drawColor(dark ? Color.BLACK : Color.WHITE);
                rc.drawBitmap(still, -across[0], -down[0], null);
            } finally {
                behind.endRecording();
            }
            behind.setRenderEffect(frost(blur / sx, blur / sy));

            Outline shape = new Outline();
            own.setBounds(0, 0, w, h);
            own.getOutline(shape);
            float r = shape.getRadius();
            // Not a plain round rectangle: Instagram's wrapper cuts it.
            if (r < 0f) r = 0f;
            shape.setRoundRect(0, 0, w, h, r);
            glass.setPosition(0, 0, w, h);
            glass.setOutline(shape);
            glass.setClipToOutline(true);
            RecordingCanvas gc = glass.beginRecording(w, h);
            try {
                int save = gc.save();
                gc.translate(across[0] * sx - x, down[0] * sy - y);
                gc.scale(sx, sy);
                gc.drawRenderNode(behind);
                gc.restoreToCount(save);
                coat(gc, w, h, r, dark, density);
            } finally {
                glass.endRecording();
            }
        }
    }

    /** What the page behind a menu goes through: the blur, then richer colors. */
    static RenderEffect frost(float blurX, float blurY) {
        ColorMatrix saturation = new ColorMatrix();
        saturation.setSaturation(1.6f);
        return RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(saturation),
                RenderEffect.createBlurEffect(Math.max(1f, blurX), Math.max(1f, blurY), Shader.TileMode.CLAMP));
    }

    /**
     * What lies on the blurred page: the menu's color, the sheets' light from above, and a fine rim:
     * all round, as a menu floats.
     */
    static void coat(Canvas c, int w, int h, float r, boolean dark, float density) {
        c.drawColor(NavbarStyle.get().material(dark,
                GlassLook.alpha((dark ? 0xB8 : 0xC4) * GlassLook.milk(GlassLook.SHARE))));
        float rim = GlassLook.rim(GlassLook.SHARE);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        float sheen = Math.min(h, SHEEN_DP * density);
        paint.setShader(new LinearGradient(0, 0, 0, sheen, white((dark ? 0x10 : 0x30) * rim), 0x00FFFFFF,
                Shader.TileMode.CLAMP));
        c.drawRect(0, 0, w, sheen, paint);
        float stroke = Math.max(1f, 0.8f * density), half = stroke / 2f;
        float top = (dark ? 0x60 : 0xF0) * rim;
        paint.setShader(new LinearGradient(0, 0, 0, h, white(top), white(top * RIM_BELOW), Shader.TileMode.CLAMP));
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(stroke);
        float inner = Math.max(0f, r - half);
        c.drawRoundRect(half, half, w - half, h - half, inner, inner, paint);
    }

    private static int white(float alpha) {
        return Color.argb(GlassLook.alpha(alpha), 0xFF, 0xFF, 0xFF);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (b.isEmpty()) return;
        if (!canvas.isHardwareAccelerated() || shown == null && coming == null || errors >= MAX_ERRORS) {
            drawOwn(canvas, b);
            return;
        }
        try {
            float in = coming == null ? 0f : HeldMessageBlur.faded(0f, 1f, SystemClock.uptimeMillis() - since);
            if (in >= 1f) {
                shown = coming;
                coming = null;
            }
            if (shown != null) shown.draw(canvas, b, 1f);
            else drawOwn(canvas, b);
            if (coming != null) {
                coming.draw(canvas, b, in);
                invalidateSelf();
            }
        } catch (Throwable t) {
            failed(t);
            shown = coming = null;
            drawOwn(canvas, b);
        }
    }

    private void drawOwn(Canvas canvas, Rect b) {
        own.setBounds(b);
        own.draw(canvas);
    }

    /** Instagram's, so the menu keeps its shadow. */
    @Override
    public void getOutline(Outline outline) {
        own.setBounds(getBounds());
        own.getOutline(outline);
    }

    @Override
    public boolean getPadding(Rect padding) {
        // None of its own: the content keeps the one it has.
        padding.set(0, 0, 0, 0);
        return false;
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
