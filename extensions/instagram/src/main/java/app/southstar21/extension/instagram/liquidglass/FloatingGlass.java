package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.os.PowerManager;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import app.southstar21.extension.shared.liquidglass.GlassShaders;
import app.southstar21.extension.shared.liquidglass.Siblings;
import app.southstar21.extension.shared.liquidglass.SurfaceSnapshots;
import app.southstar21.extension.shared.settings.HeroView;

/**
 * Glass for a shape of ours that floats over the window and changes its size: the download sheet, and
 * the drop and the banner it turns into. Large, it's the share menu's frosted glass with its Frost,
 * Milk and Rim light; small, it's clearer and bends more, like a piece of the navigation bar. All of it
 * follows the size, so there is no point where one becomes the other.
 * <p>
 * It records what's below its view's overlay and only draws when told to: by whoever changes the shape,
 * or by {@link #follow} when what's behind it changed.
 */
@SuppressLint("NewApi")
public final class FloatingGlass extends GuardedDrawable {
    /** Draws what's behind the glass, in the host's pixels: a preview's picture. */
    public interface Behind {
        void draw(Canvas canvas);
    }

    /** From this height on the shape starts to calm down, and at {@link #SHEET_DP} it's the sheet's glass. */
    private static final float SMALL_DP = 56f, SHEET_DP = 260f;
    /** The sheet's material at the default Milk. No thinner under words: they have to read over anything. */
    private static final float DARK = 0.74f, LIGHT = 0.77f, CLEAR = 0.42f;

    private static final String SHADER =
            "uniform shader content;\n" +
            // SDR white in the shader's working space, lower in an HDR window (see the bar's glass).
            "layout(color) uniform half4 sdrWhite;\n" +
            "uniform float2 origin;\n" +
            "uniform float2 size;\n" +
            "uniform float radius;\n" +
            "uniform float bezel;\n" +
            "uniform float strength;\n" +
            "uniform float dispersion;\n" +
            "layout(color) uniform half4 tint;\n" +
            "uniform float amount;\n" +
            "uniform float edgeClear;\n" +
            "uniform float line;\n" +       // width of the rim's line
            "uniform float rimTop;\n" +
            "uniform float rimAll;\n" +
            "uniform float sheen;\n" +
            "uniform float sheenHeight;\n" +

            GlassShaders.SD_ROUND_RECT +

            "half4 main(float2 coord) {\n" +
            "  float2 half_size = size * 0.5;\n" +
            "  float2 p = coord - origin - half_size;\n" +
            "  float d = sdRoundRect(p, half_size, radius);\n" +
            "  float coverage = clamp(0.5 - d, 0.0, 1.0);\n" +
            "  if (coverage <= 0.0) return half4(0.0);\n" +
            "  half w = sdrWhite.g;\n" +
            "  float e = 0.75;\n" +
            "  float2 n = float2(\n" +
            "    sdRoundRect(p + float2(e, 0.0), half_size, radius) - sdRoundRect(p - float2(e, 0.0), half_size, radius),\n" +
            "    sdRoundRect(p + float2(0.0, e), half_size, radius) - sdRoundRect(p - float2(0.0, e), half_size, radius));\n" +
            "  n = n / max(length(n), 1e-4);\n" +
            "  float t = clamp(1.0 + d / bezel, 0.0, 1.0);\n" +
            "  float t2 = t * t;\n" +
            "  float bend = t2 * t2 * t * (4.0 - 3.0 * t);\n" +
            "  float2 src = coord + n * bend * strength;\n" +
            "  float2 fringe = n * bend * dispersion;\n" +
            "  half4 col = content.eval(src);\n" +
            "  col.r = content.eval(src + fringe).r;\n" +
            "  col.b = content.eval(src - fringe).b;\n" +
            // The material, clearer right at the edge so what's bent in from outside shows there.
            "  float clearing = 1.0 - smoothstep(0.0, line * 4.0, -d);\n" +
            "  half a = amount * (1.0 - edgeClear * clearing * clearing);\n" +
            "  col.rgb = mix(col.rgb, tint.rgb, a);\n" +
            "  col.a = mix(col.a, 1.0, a);\n" +
            // Light from above on the top of the pane, a line all around it, brightest at the top,
            // and the glint of a lens in the bend, up left and down right.
            "  float down = p.y + half_size.y;\n" +
            "  float light = sheen * (1.0 - smoothstep(0.0, sheenHeight, down));\n" +
            "  float ring = clamp(1.0 - (-d - line * 0.5) / line, 0.0, 1.0);\n" +
            "  float up = max(-n.y, 0.0);\n" +
            "  float below = max(n.y, 0.0);\n" +
            "  light += ring * (rimAll + (rimTop - rimAll) * max(up * up, 0.5 * below * below));\n" +
            "  float facing = dot(n, float2(-0.44721, -0.89443));\n" +
            "  light += smoothstep(0.55, 1.0, t) * facing * facing * 0.16 * (rimAll + rimTop);\n" +
            "  light = clamp(light, 0.0, 1.0);\n" +
            "  col.rgb = mix(col.rgb, half3(w), light);\n" +
            "  col.a = clamp(mix(col.a, 1.0, light), 0.0, 1.0);\n" +
            "  col.rgb = clamp(col.rgb, 0.0, w * col.a);\n" +
            "  return col * coverage;\n" +
            "}\n";

    /** Whether such a shape is glass now: the style is Liquid Glass and the phone isn't to be spared. */
    public static boolean wanted(Context context) {
        try {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !HeroView.lively()) return false;
            if (!LiquidGlassNavBarPatch.SETTINGS.isActive() || !LiquidGlassNavBarPatch.EFFECTS.enabled.get()) return false;
            // Solid also while our bar stands down for another patch's glass.
            if (NavbarStyle.get().solid) return false;
            PowerManager power = context.getSystemService(PowerManager.class);
            return power == null || !power.isPowerSaveMode();
        } catch (Throwable t) {
            return false;
        }
    }

    private final View host;
    private final float density;
    private final boolean dark;
    /** The card's color, for when the glass can't be drawn. */
    private final int plain;
    /** The overlay {@link #host} is in, above the window's own views; null in a preview. */
    private final View overlay;
    private final Behind behind;

    private final RectF shape = new RectF(), region = new RectF();
    private float radius, words;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RenderLoop.Recording loop = new RenderLoop.Recording("download sheet"); // i18n: skip
    private final ChangeWatch watch = new ChangeWatch();
    private final Outline outline = new Outline();
    private final Matrix matrix = new Matrix();
    private RenderNode backdrop, pane;
    private RuntimeShader shader;
    private LinearGradient rimLine;
    private SurfaceSnapshots snapshots;
    private ViewTreeObserver.OnPreDrawListener before;
    private RenderEffect blur;
    private int blurPx = -1, blurSaturation = -1;
    /** Why what's behind isn't watched any more: the next draw gives the glass up for it. */
    private Throwable lost;

    /** The glass of {@code host}, which covers {@code overlay}, a child of the window's root. */
    public FloatingGlass(View host, View overlay, float density, boolean dark, int plain) {
        this(host, overlay, null, density, dark, plain);
    }

    /** A preview's glass: {@code behind} draws what it lies on. */
    public FloatingGlass(View host, Behind behind, float density, boolean dark, int plain) {
        this(host, null, behind, density, dark, plain);
    }

    private FloatingGlass(View host, View overlay, Behind behind, float density, boolean dark, int plain) {
        this.host = host;
        this.overlay = overlay;
        this.behind = behind;
        this.density = density;
        this.dark = dark;
        this.plain = plain;
    }

    /**
     * Where the shape is, in the host's pixels, and how much there is to read on it (0 for a drop, 1
     * for a sheet or a banner with its words).
     */
    public void shape(RectF pixels, float radiusPx, float words) {
        shape.set(pixels);
        radius = radiusPx;
        this.words = Math.max(0f, Math.min(1f, words));
    }

    /** Whether it gave up and draws the plain card. */
    public boolean failed() {
        return broken();
    }

    /** How far from a bar's glass (0) to the sheet's (1) a shape this high is. */
    static float calm(float heightDp) {
        float t = Math.max(0f, Math.min(1f, (heightDp - SMALL_DP) / (SHEET_DP - SMALL_DP)));
        return t * t * (3f - 2f * t);
    }

    /** How much of the material is over what's behind: never less than {@link #DARK} or {@link #LIGHT} under words. */
    static float material(boolean dark, float milk, float words) {
        float read = dark ? DARK : LIGHT;
        float full = Math.max(read, Math.min(0.95f, read * milk));
        float clear = Math.max(0.25f, Math.min(read, CLEAR * milk));
        return clear + (full - clear) * Math.max(0f, Math.min(1f, words));
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    @Override
    String part() {
        return "Download sheet";
    }

    @Override
    void drawNow(Canvas canvas) {
        // Through the guard, which reports it and draws the plain card from then on.
        if (lost != null) throw new IllegalStateException(lost);
        if (shape.width() < 1f || shape.height() < 1f) return;
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !canvas.isHardwareAccelerated()) {
            drawPlain(canvas);
            return;
        }
        NavbarStyle style = NavbarStyle.get();
        float calm = calm(shape.height() / density);
        float soft = lerp(7f, 44f * GlassLook.frost(GlassLook.SHARE), calm) * density;
        // The bar's bend, stronger the smaller the shape; the southstar21 lens pulls inward.
        float liquid = style.refraction / 0.6f;
        float strength = (style.southstar21 ? -lerp(20f, 10f, calm) : lerp(10f, 6f, calm)) * density * liquid;
        float most = radius * 1.2f;
        strength = Math.max(-most, Math.min(most, strength));
        int pad = (int) Math.ceil(Math.max(soft, Math.abs(strength) * 1.2f)) + 2;
        int w = (int) Math.ceil(shape.width()) + 2 * pad, h = (int) Math.ceil(shape.height()) + 2 * pad;

        if (backdrop == null) {
            backdrop = new RenderNode("FloatingGlassBackdrop");
            pane = new RenderNode("FloatingGlass");
            loop.nodes(backdrop, pane);
        }
        record(w, h, pad, lerp(1f, 0.4f, calm), soft, lerp(1.25f, 1.6f, calm));
        // Inside a view it recorded, it would draw itself until the renderer crashes.
        if (!loop.drawIn(host)) {
            drawPlain(canvas);
            return;
        }
        pane(w, h, pad, calm, strength, style);
        int save = canvas.save();
        canvas.translate(shape.left - pad, shape.top - pad);
        canvas.drawRenderNode(pane);
        canvas.restoreToCount(save);
    }

    @Override
    void drawPlain(Canvas canvas) {
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(plain);
        canvas.drawRoundRect(shape, radius, radius, paint);
    }

    /** Records what's behind the shape, {@code pad} px to spare on each side, at {@code scale}, blurred. */
    private void record(int w, int h, int pad, float scale, float soft, float saturation) {
        int nw = Math.max(1, (int) Math.ceil(w * scale)), nh = Math.max(1, (int) Math.ceil(h * scale));
        float sx = nw / (float) w, sy = nh / (float) h;
        backdrop.setPosition(0, 0, nw, nh);
        RecordingCanvas rc = backdrop.beginRecording(nw, nh);
        loop.begin();
        try {
            rc.scale(sx, sy);
            int base = dark ? Color.BLACK : Color.WHITE;
            if (behind != null) {
                rc.translate(pad - shape.left, pad - shape.top);
                behind.draw(rc);
                rc.drawColor(base, PorterDuff.Mode.DST_OVER);
            } else {
                recordBelow(rc, pad, w, h, base);
            }
        } finally {
            loop.end();
            backdrop.endRecording();
        }
        int soften = Math.max(1, Math.round(soft * scale)), colors = Math.round(saturation * 50f);
        if (blur == null || soften != blurPx || colors != blurSaturation) {
            blurPx = soften;
            blurSaturation = colors;
            ColorMatrix vivid = new ColorMatrix();
            vivid.setSaturation(colors / 50f);
            blur = RenderEffect.createColorFilterEffect(new ColorMatrixColorFilter(vivid),
                    RenderEffect.createBlurEffect(soften, soften, Shader.TileMode.CLAMP));
        }
        backdrop.setRenderEffect(blur);
    }

    /** The window's views below {@link #overlay}, in drawing order, with copies of the videos where they can be had. */
    private void recordBelow(RecordingCanvas rc, int pad, int w, int h, int base) {
        ViewGroup root = (ViewGroup) overlay.getParent();
        float x = overlay.getLeft() + shape.left - pad, y = overlay.getTop() + shape.top - pad;
        rc.translate(-x, -y);
        int at = root.indexOfChild(overlay);
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (child == overlay || child.getVisibility() != View.VISIBLE || child.getAlpha() == 0f) continue;
            // Drawn after us, it lies over the glass and isn't behind it.
            if (child.getZ() > overlay.getZ() || child.getZ() == overlay.getZ() && i > at) continue;
            float left = child.getLeft() + child.getTranslationX(), top = child.getTop() + child.getTranslationY();
            if (left >= x + w || left + child.getWidth() <= x || top >= y + h || top + child.getHeight() <= y) continue;
            RenderLoop.recorded(child);
            Siblings.draw(rc, child, true);
        }
        // A video is a hole in all this: a copy of it where there is one, else it's left open to show
        // through the material.
        if (snapshots != null) {
            region.set(x, y, x + w, y + h);
            snapshots.update(region);
            snapshots.draw(rc);
            snapshots.drawBase(rc, base);
        } else {
            rc.drawColor(base, PorterDuff.Mode.DST_OVER);
        }
    }

    /** The glass itself: the blurred backdrop through the lens, with the material and the light on it. */
    private void pane(int w, int h, int pad, float calm, float strength, NavbarStyle style) {
        int material = style.material(dark, 255);
        float amount = material(dark, GlassLook.milk(GlassLook.SHARE), words);
        float light = GlassLook.rim(GlassLook.SHARE);
        float line = 1.1f * density;
        float rimTop = Math.min(1f, (dark ? 0.42f : 0.94f) * light);
        float rimAll = Math.min(1f, (dark ? 0.2f : 0.62f) * light);
        float sheen = Math.min(1f, (dark ? 0.06f : 0.19f) * light);
        boolean bends = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !style.lightweight;

        pane.setPosition(0, 0, w, h);
        RecordingCanvas pc = pane.beginRecording(w, h);
        try {
            int save = pc.save();
            pc.scale(w / (float) backdrop.getWidth(), h / (float) backdrop.getHeight());
            pc.drawRenderNode(backdrop);
            pc.restoreToCount(save);
            if (!bends) paneEdges(pc, pad, material, amount, sheen, rimTop, rimAll, line);
        } finally {
            pane.endRecording();
        }
        if (!bends) {
            // Android 12: no lens. The same material and light, painted on, cut to the shape.
            outline.setRoundRect(pad, pad, pad + Math.round(shape.width()), pad + Math.round(shape.height()), radius);
            pane.setOutline(outline);
            pane.setClipToOutline(true);
            return;
        }
        if (shader == null) {
            shader = new RuntimeShader(SHADER);
            shader.setColorUniform("sdrWhite", Color.WHITE);
        }
        shader.setFloatUniform("origin", pad, pad);
        shader.setFloatUniform("size", shape.width(), shape.height());
        shader.setFloatUniform("radius", radius);
        shader.setFloatUniform("bezel", Math.max(1f, Math.min(radius, lerp(22f, 14f, calm) * density)));
        shader.setFloatUniform("strength", strength);
        shader.setFloatUniform("dispersion", Math.max(-3f * density, Math.min(3f * density, strength * 0.12f)));
        shader.setColorUniform("tint", material);
        shader.setFloatUniform("amount", amount);
        shader.setFloatUniform("edgeClear", dark ? style.edgeClarity * (1f - 0.5f * calm) : 0.3f * (1f - calm));
        shader.setFloatUniform("line", line);
        shader.setFloatUniform("rimTop", rimTop);
        shader.setFloatUniform("rimAll", rimAll);
        shader.setFloatUniform("sheen", sheen);
        shader.setFloatUniform("sheenHeight", 90f * density);
        pane.setRenderEffect(RenderEffect.createRuntimeShaderEffect(shader, "content"));
    }

    private void paneEdges(Canvas c, int pad, int material, float amount, float sheen, float rimTop, float rimAll,
                           float line) {
        float l = pad, t = pad, r = pad + shape.width(), b = pad + shape.height();
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(material & 0x00FFFFFF | Math.round(255f * amount) << 24);
        c.drawRect(l, t, r, b, paint);
        if (rimLine == null) {
            rimLine = new LinearGradient(0, 0, 0, 1, Color.WHITE, 0x00FFFFFF, Shader.TileMode.CLAMP);
        }
        matrix.setScale(1f, 90f * density);
        matrix.postTranslate(0f, t);
        rimLine.setLocalMatrix(matrix);
        paint.setShader(rimLine);
        paint.setAlpha(Math.round(255f * sheen));
        c.drawRect(l, t, r, Math.min(b, t + 90f * density), paint);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(line);
        paint.setShader(null);
        paint.setColor(Color.argb(Math.round(255f * rimAll), 0xFF, 0xFF, 0xFF));
        float half = line / 2f, round = Math.max(0f, radius - half);
        c.drawRoundRect(l + half, t + half, r - half, b - half, round, round, paint);
        matrix.setScale(1f, 28f * density);
        matrix.postTranslate(0f, t);
        rimLine.setLocalMatrix(matrix);
        paint.setShader(rimLine);
        paint.setAlpha(Math.round(255f * Math.max(0f, rimTop - rimAll)));
        c.drawRoundRect(l + half, t + half, r - half, b - half, round, round, paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.FILL);
    }

    /**
     * From now on the host is drawn again when what's behind the shape changes, and only then: a
     * scroll, something moving, a video. {@code content} is where videos are looked for.
     */
    public void follow(View content) {
        if (overlay == null || before != null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return;
        snapshots = new SurfaceSnapshots(overlay);
        if (content != null) snapshots.lookIn(content);
        before = () -> {
            try {
                if (!broken() && host.getVisibility() == View.VISIBLE && changedBehind()) host.invalidate();
            } catch (Throwable t) {
                lost = t;
                stop();
                host.invalidate();
            }
            return true;
        };
        overlay.getViewTreeObserver().addOnPreDrawListener(before);
    }

    private boolean changedBehind() {
        if (!(overlay.getParent() instanceof ViewGroup)) return false;
        ViewGroup root = (ViewGroup) overlay.getParent();
        region.set(shape);
        region.offset(overlay.getLeft(), overlay.getTop());
        float reach = 44f * density;
        region.inset(-reach, -reach);
        boolean changed = watch.changed(root, 0, root.indexOfChild(overlay), region, null);
        // A copy of a playing video changes without the views knowing.
        if (snapshots != null && snapshots.copying(region)) {
            snapshots.update(region);
            changed = true;
        }
        return changed;
    }

    /** Nothing more is watched. */
    public void stop() {
        if (before != null) overlay.getViewTreeObserver().removeOnPreDrawListener(before);
        before = null;
        snapshots = null;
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
