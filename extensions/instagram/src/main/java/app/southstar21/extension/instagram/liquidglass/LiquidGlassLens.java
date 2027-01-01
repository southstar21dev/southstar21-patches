/*
 * Portions of this file are adapted from Kyant0/AndroidLiquidGlass
 * (https://github.com/Kyant0/AndroidLiquidGlass), Copyright 2025 Kyant, licensed under the
 * Apache License, Version 2.0 (see LICENSES/AndroidLiquidGlass-Apache-2.0.txt): the lens shader
 * (Lens.kt) and the drop's movement (LiquidBottomTabs.kt). Changed for this project: ported from
 * Kotlin and Compose to Java, Android Views and AGSL, and adjusted as noted in the comments below.
 */
package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.os.Build;
import android.os.SystemClock;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import app.southstar21.extension.shared.Errors;
import app.southstar21.extension.shared.liquidglass.BackdropSampler;
import app.southstar21.extension.shared.liquidglass.GlassShaders;
import app.southstar21.extension.shared.liquidglass.GlassTouchRouter;
import app.southstar21.extension.shared.liquidglass.GlassyCapsule;
import app.southstar21.extension.shared.liquidglass.PageEdges;
import app.southstar21.extension.shared.liquidglass.Selection;
import app.southstar21.extension.shared.liquidglass.Siblings;
import app.southstar21.extension.shared.liquidglass.SideBar;
import app.southstar21.extension.shared.liquidglass.Spring;
import app.southstar21.extension.shared.liquidglass.SurfaceSnapshots;
import app.southstar21.extension.shared.settings.ColorMath;
import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.instagram.Health;

/**
 * The iOS 26 selection "droplet", drawn in a view stacked above the tab bar.
 * <p>
 * At rest it's a soft capsule behind the selected tab. When pressed it swells within the pill
 * as clear glass; dragging glides it across the tabs (stretching with speed)
 * and releasing snaps it to the nearest tab and opens it. Taps on the selected tab, double
 * taps and long presses go to the real tab bar untouched. With Switch after the glide, a quick
 * tap on another tab is held back from Instagram and opened with a click once the drop arrives.
 */
@SuppressLint({"NewApi", "ViewConstructor"})
final class LiquidGlassLens extends View implements GlassTouchRouter.Lens {

    private static final String LENS_SHADER =
            "uniform shader content;\n" +
            // Plain white, converted to the shader's working space: SDR white there. In an HDR
            // window that is well below 1.0, so constant whites must be scaled by it or the glass
            // lights up at the display's HDR peak, far brighter than the app around it.
            "layout(color) uniform half4 sdrWhite;\n" +
            "uniform float2 center;\n" +
            "uniform float2 halfSize;\n" +
            "uniform float radius;\n" +
            "uniform float mag;\n" +
            "uniform float bezel;\n" +
            "uniform float strength;\n" +
            "uniform float dark;\n" +
            "uniform float dispersion;\n" +
            "uniform half4 wash;\n" +   // rgb the glass is washed towards, by alpha
            "uniform float2 light;\n" + // unit direction towards the light, in screen axes
            "uniform float4 glint;\n" + // tilt glint: anchor x, y from the center (px), sigma (px), peak (0 = off)
            "uniform float2 glintOpp;\n" + // the weaker glint opposite it

            GlassShaders.SD_ROUND_RECT +

            "half4 main(float2 coord) {\n" +
            "  float2 p = coord - center;\n" +
            "  float d = sdRoundRect(p, halfSize, radius);\n" +
            "  float coverage = clamp(0.5 - d, 0.0, 1.0);\n" +
            "  if (coverage <= 0.0) return half4(0.0);\n" +
            "  half w = sdrWhite.g;\n" +

            "  float e = 0.75;\n" +
            "  float2 n = float2(\n" +
            "    sdRoundRect(p + float2(e, 0.0), halfSize, radius) - sdRoundRect(p - float2(e, 0.0), halfSize, radius),\n" +
            "    sdRoundRect(p + float2(0.0, e), halfSize, radius) - sdRoundRect(p - float2(0.0, e), halfSize, radius));\n" +
            "  n = n / max(length(n), 1e-4);\n" +

            "  float t = clamp(1.0 + d / bezel, 0.0, 1.0);\n" +
            // The bar's bend profile, t^5 * (4 - 3t) (see LiquidGlassDrawable): a finite slope at
            // the rim, where the quarter circle's vertical one stretched fine detail into a line.
            "  float t2 = t * t;\n" +
            "  float bend = t2 * t2 * t * (4.0 - 3.0 * t);\n" +
            // Bend the rim outwards like a thick convex droplet (mag scales the middle, 1 = none).
            "  float2 src = center + p / mag + n * bend * strength;\n" +
            // Red and blue split apart towards the rim, like the dispersion of thick glass.
            "  float2 fringe = n * bend * dispersion;\n" +

            "  half4 col;\n" +
            // Two taps per channel so a wide split reads as a smooth fringe, not a double image.
            "  col.r = 0.5 * (content.eval(src + fringe).r + content.eval(src + fringe * 0.5).r);\n" +
            "  col.g = content.eval(src).g;\n" +
            "  col.b = 0.5 * (content.eval(src - fringe).b + content.eval(src - fringe * 0.5).b);\n" +
            // Kept from the content, premultiplied, not forced opaque: a video plays in a hole of
            // the recording (its own layer, under the window) and must show through the drop.
            "  col.a = content.eval(src).a;\n" +

            // The wash covers holes as much as content, as in the bar's glass.
            "  col.rgb = mix(col.rgb, wash.rgb * w, wash.a);\n" +
            "  col.a = mix(col.a, 1.0, wash.a);\n" +

            "  float spec = pow(max(dot(n, light), 0.0), 2.0) + 0.5 * pow(max(dot(n, -light), 0.0), 2.0);\n" +
            "  float rim = smoothstep(0.5, 1.0, t);\n" +
            "  float2 ga = p - glint.xy;\n" +
            "  float2 gb = p - glintOpp;\n" +
            "  float gk = -0.5 / max(glint.z * glint.z, 1.0);\n" +
            "  float g = exp(dot(ga, ga) * gk) + 0.35 * exp(dot(gb, gb) * gk);\n" +
            "  half shine = half(rim * (spec * mix(0.65, 0.4, dark) + g * glint.w));\n" +
            "  col.rgb += half3(shine) * w;\n" +
            "  col.a = max(col.a, shine);\n" +
            // Darker lower inner edge gives the droplet some volume.
            "  float lower = smoothstep(0.0, halfSize.y, p.y) * rim;\n" +
            "  col.rgb -= half3(lower * 0.08) * w;\n" +

            "  col.a = clamp(col.a, 0.0, 1.0);\n" +
            "  col.rgb = clamp(col.rgb, 0.0, w * col.a);\n" +
            "  return col * coverage;\n" +
            "}\n";

    /**
     * The southstar21 style drop: Kyant0/AndroidLiquidGlass's lens (Apache-2.0), refraction with
     * seven-tap dispersion as in its RoundedRectRefractionWithDispersion shader, then its
     * surface darkening, inner shadow and 45 degree highlight.
     */
    private static final String DROP_SHADER =
            "uniform shader content;\n" +
            // Plain white, converted to the shader's working space: SDR white there. In an HDR
            // window that is well below 1.0, so constant whites must be scaled by it or the glass
            // lights up at the display's HDR peak, far brighter than the app around it.
            "layout(color) uniform half4 sdrWhite;\n" +
            "uniform float2 center;\n" +
            "uniform float2 halfSize;\n" +
            "uniform float radius;\n" +
            "uniform float mag;\n" +
            "uniform float band;\n" +                // refractionHeight
            "uniform float amount;\n" +              // refractionAmount: positive samples outside the edge, negative inside
            "uniform float chromaticAberration;\n" +
            "uniform float darken;\n" +
            "uniform float innerRadius;\n" +
            "uniform float innerAlpha;\n" +
            "uniform float highlightWidth;\n" +
            "uniform float highlight;\n" +
            "uniform float2 light;\n" +             // the highlight's axis: 45 degrees
            "uniform float4 glint;\n" +             // tilt glint: anchor x, y from the center (px), sigma (px), peak (0 = off)
            "uniform float2 glintOpp;\n" +          // the weaker glint opposite it

            GlassShaders.KYANT_ROUNDED_RECT +

            "half4 main(float2 coord) {\n" +
            "  float2 c = coord - center;\n" +
            "  float sd = sdRoundedRect(c, halfSize, radius);\n" +
            "  float coverage = clamp(0.5 - sd, 0.0, 1.0);\n" +
            "  if (coverage <= 0.0) return half4(0.0);\n" +
            "  half w = sdrWhite.g;\n" +
            "  float2 base = center + c / mag;\n" +
            "  float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));\n" +
            "  float2 grad = normalize(gradSdRoundedRect(c, halfSize, gradRadius));\n" +

            GlassShaders.KYANT_REFRACTION +

            // Surface: a touch of black over the glass.
            "  color.rgb = mix(color.rgb, half3(0.0), darken);\n" +
            // Inner shadow, darkest at the edge.
            "  float inner = 1.0 - smoothstep(0.0, max(innerRadius, 1.0), -sd);\n" +
            "  color.rgb *= 1.0 - innerAlpha * inner;\n" +
            // Highlight: white, brightest where the edge faces the light axis (top left and
            // bottom right at rest, turning as the phone tilts).
            "  float lit = abs(dot(grad, light));\n" +
            "  float rim = 1.0 - smoothstep(0.0, max(highlightWidth, 1.0), -sd);\n" +
            "  float2 ga = c - glint.xy;\n" +
            "  float2 gb = c - glintOpp;\n" +
            "  float gk = -0.5 / max(glint.z * glint.z, 1.0);\n" +
            "  float g = exp(dot(ga, ga) * gk) + 0.35 * exp(dot(gb, gb) * gk);\n" +
            "  float gband = 1.0 - smoothstep(0.0, max(highlightWidth * 2.5, 1.0), -sd);\n" +
            "  half shine = half(highlight * lit * rim + gband * g * glint.w);\n" +
            "  color.rgb += half3(shine) * w;\n" +
            // Alpha stays from the content (a video hole stays open), premultiplied, except where
            // the highlight itself is drawn.
            "  color.a = max(color.a, shine);\n" +

            "  color.a = clamp(color.a, 0.0, 1.0);\n" +
            "  color.rgb = clamp(color.rgb, 0.0, w * color.a);\n" +
            "  return color * coverage;\n" +
            "}\n";

    private final ViewGroup bar;
    private final LiquidGlassDrawable glass;
    private final NavbarStyle.Source styleSource;
    private final float density;
    /**
     * How much taller this view is than the bar, half above it and half below, so a swollen
     * drop poking out of the bar is drawn in full whatever the parent clips.
     */
    final int extraTop;
    private final int touchSlop;

    private final Spring x = new Spring(420f, 0.68f, 0.3f);
    private final Spring width = new Spring(520f, 0.75f, 0.002f);
    private final Spring press = new Spring(560f, 0.62f, 0.002f);
    /** 0 = full bar, 1 = shrunk while scrolling. */
    private final Spring minimize = new Spring(260f, 0.86f, 0.002f);
    /** 0 = bar in place, 1 = slid off the bottom (Hide). Same stiffness family as {@link #minimize}. */
    private final Spring hide = new Spring(260f, 0.86f, 0.002f);
    /** Translation Hide itself added. Other writers of the bar's translationY are not part of this. */
    private float appliedHide;
    /**
     * Hide is driving the shrunk amount. Stays set while that spring returns to rest after
     * Hide is no longer the choice, so the bar grows back on the same spring.
     */
    private boolean hideDrivesShrink;
    /** The translationY Hide last wrote, NaN until the first apply. */
    private float lastHideWrite = Float.NaN;
    /** When {@link #hide} last stepped, and how many times, so pre-draw can step if drawing did not. */
    private long hideSteppedAt;
    private int hideStepSerial;
    private int hideAppliedSerial = -1;
    /** A settings preview. Scroll there keeps shrinking, so the bar never leaves the card. */
    private boolean preview;
    /** Status bar hidden with the bar. One instance, so show and hide share one restore path. */
    private final StatusBarHider statusBar = new StatusBarHider();
    /**
     * This hide edge already ran {@code hide()} on an attached, focused window.
     * A frame that cannot hide yet leaves this false, so the next frame retries.
     */
    private boolean statusHideArmed;
    /** Latched while the bar is hidden, so a missed scroll edge cannot show the status bar early. */
    private boolean statusLatched;
    /** syncStatusBar threw. Further calls wait out this uptime before trying again. */
    private long statusSyncCooldown;
    /** A delayed draw is already queued so an idle window can finish the status-bar ladder. */
    private boolean statusWakePosted;
    /** Idle retries while a hide has not started. Capped so a window that never focuses does not draw forever. */
    private int statusWakes;
    private Application statusWatchApp;
    private Activity statusWatchActivity;
    private Application.ActivityLifecycleCallbacks statusWatch;
    /** Pixels of system navigation bar below the bar's parent. The controller fills this in. */
    private java.util.function.IntSupplier belowScreen = () -> 0;
    private int reelsTabId = Integer.MIN_VALUE;
    private float appliedMinimize = -1f;
    /** iOS style: 1 while a finger is on the bar, for its zoom and liquid glass. */
    private final Spring hold = new Spring(300f, 0.6f, 0.002f);
    /** iOS style: how far the bar follows a drag past its ends, in px; springs back with a wobble. */
    private final Spring rubber = new Spring(380f, 0.55f, 0.3f);
    private float appliedSwell = 1f, appliedLean = 0f;
    /** Jelly mode: the bar's height goes after its width as it shrinks with a scroll and comes back. */
    private final BarFold fold = new BarFold();
    private float appliedHeight = -1f;
    /** The tabs are moved to keep up with a bar whose width and height differ. */
    private boolean appliedFold;
    private long lastFrame;

    // region Southstar21 style state (after Kyant0/AndroidLiquidGlass's LiquidBottomTabs, Apache-2.0)

    /** How long a released press waits for Instagram to select something before going back. */
    // Instagram can take a few hundred ms to switch tabs (it builds the new screen first). With
    // a shorter wait the selection gave up, went back, then forward again once the switch came.
    private static final long RETURN_GRACE_NS = 700_000_000L;
    /** A tab waiting for the drop opens after this long at the latest. */
    private static final long PENDING_TIMEOUT_MS = 500;

    /** Whether the southstar21 style is on, read once per frame in {@link #sync()}. */
    private boolean southstar21;
    private boolean styleApplied;
    /** The drop's own jelly swell, underdamped so it wobbles a little. */
    private final Spring dropScaleX = new Spring(250f, 0.6f, 0.001f);
    private final Spring dropScaleY = new Spring(250f, 0.7f, 0.001f);
    /** Drag velocity (bar widths per second / 10), smoothed: squashes and stretches the drop. */
    private final Spring squash = new Spring(300f, 0.5f, 0.0005f);
    /** How far the finger dragged, in px: the bar leans up to 4dp that way. */
    private final Spring lean = new Spring(300f, 1f, 0.5f);
    /** The glow lighting the bar from under a press on the selection. */
    private final Spring glow = new Spring(300f, 0.5f, 0.002f);
    /** Deflate once the drop has (nearly) arrived where it's going. */
    private boolean settleOnArrival;
    /** A tab chosen by dragging (or tapped, see {@link #deferTapOnOtherTab}), opened once the drop has nearly arrived on it. */
    private View pendingClick;
    /** When a released press goes back to the selected tab if nothing was selected; 0 = never. */
    private long returnAt;
    /** Drop position minus finger position at the start of a press: drags move it relatively. */
    private float dragAnchor;
    private float dragLastX;
    /** The tab under the drop's center, for a tick each time it crosses onto another one. */
    private View overTab;

    // endregion

    /** Set when this view accepted a touch-down, read by {@link TouchRouter}. */
    boolean claimedDown;

    @Override
    public boolean claimedDown() {
        return claimedDown;
    }

    @Override
    public void clearClaimedDown() {
        claimedDown = false;
    }
    private boolean tracking;
    private boolean dragging;
    private View lastSelected;
    private View dragTarget;
    /** The tab a press landed on, to tell a tap on another tab from one on the selected tab. */
    private View pressedTab;

    private final RectF pill = new RectF();
    private final RectF lens = new RectF();
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);

    private RenderNode scene;
    private RenderNode clip;
    private RuntimeShader shader;
    private RuntimeShader dropShader;
    private boolean dropShaderFailed;
    private boolean lensShaderFailed;
    /** Of the bar it belongs to. */
    Guard guard = new Guard(t -> Errors.caught("Navigation bar: Glass selection", t));
    /** Where the selection's glass records that it stopped working. */
    private static final Health.Feature SELECTION_GLASS = Health.feature("Navigation bar", "Glass selection");

    /** The Material 3 Expressive bars, which take over the tabs and the drawing while one is picked. */
    private final ExpressiveBar expressiveBar;
    /** The one picked ({@link NavbarStyle#expressive}), as of the last {@link #sync}. */
    private int expressive;

    ExpressiveBar expressive() {
        return expressiveBar;
    }

    /** The tab bar this lens is over. */
    View barView() {
        return bar;
    }

    LiquidGlassLens(Context context, ViewGroup bar, LiquidGlassDrawable glass, float density,
                    NavbarStyle.Source styleSource) {
        super(context);
        this.styleSource = styleSource;
        this.bar = bar;
        this.glass = glass;
        glass.setCapsule(this);
        this.density = density;
        this.expressiveBar = new ExpressiveBar(bar, density, () -> belowScreen.getAsInt());
        this.extraTop = Dims.dp(density, 32);
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setWillNotDraw(false);
        rim.setStyle(Paint.Style.STROKE);
        rim.setStrokeWidth(Math.max(1f, 0.8f * density));
    }

    // region Touch

    /**
     * The lens is never the touch target: it only notes that a down landed on the pill with
     * nothing covering it, then lets the event fall through to Instagram's real tab buttons.
     * {@link TouchRouter} drives the rest through the methods below.
     */
    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (guard.broken()) return false;
        try {
            return onTouchEventNow(event);
        } catch (Throwable t) {
            guard.caught(t);
            return false;
        }
    }

    private boolean onTouchEventNow(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_DOWN) {
            updatePill();
            downInGap = false;
            claimedDown = pill.contains(event.getX(), event.getY())
                    || search != null && touchesSearch(event.getX(), event.getY());
        }
        return false;
    }

    // region Search on its own

    /** The Search tab while it has a piece of its own beside the bar, or null. */
    private View search;
    /** The tab the shrunk bar is closed over: the open one, or the last that was before Search. */
    private View kept;
    /** Search's piece, in this view's coordinates. */
    private final RectF searchPill = new RectF();
    /** What the tabs were last placed for. */
    private int placedFor;
    /** The last touch down was between the bar and Search. */
    private boolean downInGap;

    /** On Search's piece, or between it and the bar while they're side by side: that's the nearer one's, not the page's. */
    private boolean touchesSearch(float x, float y) {
        if (searchPill.contains(x, y)) return true;
        float from = Math.min(pill.right, searchPill.right), to = Math.max(pill.left, searchPill.left);
        downInGap = to - from <= 2 * SplitBar.GAP_DP * density && x >= from && x <= to
                && y >= pill.top && y <= pill.bottom;
        return downInGap;
    }

    /** Before the bar is placed for a frame: whether Search stands on its own, and which tab the bar keeps. */
    private void syncSearch(View selected) {
        View now = expressiveBar.apart(style());
        boolean onLeft = bar.getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        if (now != search) {
            search = now;
            appliedMinimize = -1f;
            if (now == null) {
                kept = null;
                searchPill.setEmpty();
                if (expressive == ExpressiveLayout.NONE) putBackTabs();
            }
            startAnimating();
        }
        glass.setApart(now != null && expressive == ExpressiveLayout.NONE, onLeft);
        if (now == null) return;
        if (selected != null && selected != now) {
            kept = selected;
        } else if (kept == null || kept == now || kept.getParent() != bar || kept.getVisibility() != VISIBLE) {
            kept = null;
            for (int i = 0; i < bar.getChildCount() && kept == null; i++) {
                View child = bar.getChildAt(i);
                if (child != now && child.getVisibility() == VISIBLE) kept = child;
            }
        }
        expressiveBar.setKept(kept);
    }

    /** The tabs as Instagram has them, for {@link #applyMinimize} to scale. */
    private void putBackTabs() {
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            child.setAlpha(1f);
            child.setTranslationX(0f);
            child.setTranslationY(0f);
        }
    }

    /** Everything but the motion that the tabs' places come from. */
    private int placesKey(RectF full) {
        int key = 31 * Float.floatToIntBits(full.left) + Float.floatToIntBits(full.right);
        key = 31 * (31 * key + Float.floatToIntBits(full.bottom)) + style().tabInsetDp;
        key = 31 * key + System.identityHashCode(kept);
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            key = 31 * (31 * key + child.getLeft()) + child.getWidth();
            key = 31 * key + child.getVisibility();
        }
        return key == 0 ? 1 : key;
    }

    /** Puts the tabs where {@link SplitBar} has them, {@code scale} times their size. */
    private void placeApart(RectF full, float scale, float swell, float leanPx) {
        glass.getPill();
        SplitBar split = glass.split;
        int others = visibleTabCount() - 1;
        float inset = style().tabInsetDp * density, middle = split.middle();
        // Scaled around the bar's bottom, and swollen around its middle, as in applyMinimize.
        float down = full.height() / 2f * (scale * swell - glass.scaleY());
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            float alpha = child == search || child == kept ? 1f : split.others();
            float at, own = child.getLeft() + child.getWidth() / 2f;
            if (child == search) {
                at = split.searchMiddle();
            } else {
                int place = 0;
                for (int k = 0; k < bar.getChildCount(); k++) {
                    View other = bar.getChildAt(k);
                    if (other != search && other.getVisibility() == VISIBLE && other.getLeft() < child.getLeft()) place++;
                }
                at = middle + (split.tab(place, others, inset) - middle) * swell;
            }
            child.setPivotX(child.getWidth() / 2f);
            child.setPivotY(full.bottom - child.getTop());
            child.setScaleX(scale * swell);
            child.setScaleY(scale * swell);
            child.setAlpha(alpha);
            // Gone: moved out of the way too, or it would still take touches.
            child.setTranslationX(alpha <= 0.01f ? -3f * bar.getRootView().getWidth() : at - own + leanPx);
            child.setTranslationY(down);
        }
    }

    /** A tab the shrunk bar has closed over, which is nowhere on it. */
    private boolean gone(View tab) {
        return search != null && expressive == ExpressiveLayout.NONE && tab.getAlpha() <= 0.01f;
    }

    /** How far the selection is on its way from the bar to Search, 0 to 1. */
    private float toSearch() {
        if (search == null) return 0f;
        return glass.split.toSearch(x.value + getLeft() - bar.getLeft(), visibleTabCount() - 1, style().tabInsetDp * density);
    }

    private boolean touchExploring() {
        android.view.accessibility.AccessibilityManager a11y = (android.view.accessibility.AccessibilityManager)
                getContext().getSystemService(Context.ACCESSIBILITY_SERVICE);
        return a11y != null && a11y.isEnabled() && a11y.isTouchExplorationEnabled();
    }

    // endregion

    // region At the side

    /** How far the bar is turned while it stands at the side (see {@link SideBar}), 0 lying down. */
    private float turn;

    /** The bar stands or lies down: it's whole and in place either way, and stays that way while it stands. */
    void setTurn(float turn) {
        if (this.turn == turn) return;
        this.turn = turn;
        setRotation(turn);
        if (turn == 0f) {
            SideBar.pivotBack(this);
        } else {
            expand();
        }
        // The light is somewhere else on the glass now.
        appliedShader = null;
        glass.setTurn(turn);
        invalidate();
    }

    @Override
    public float along(float rawX, float rawY, int[] corner) {
        return SideBar.alongX(rawX - corner[0], rawY - corner[1], turn);
    }

    @Override
    public float across(float rawX, float rawY, int[] corner) {
        return SideBar.alongY(rawX - corner[0], rawY - corner[1], turn);
    }

    // endregion

    /** Finger down on the pill: pop the lens towards it. */
    @Override
    public void beginPress(float localX) {
        if (guard.broken()) return;
        try {
            beginPressNow(localX);
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    private void beginPressNow(float localX) {
        // Pressed again before the drop got there: open the tab now, then handle this press.
        if (pendingClick != null) openPending(pendingClick);
        tracking = true;
        dragging = false;
        dragTarget = null;
        pressedTab = tabAt(localX);
        returnAt = 0;
        press.target = 1f;
        // Search stands beside the folded bar: a tap on it is one.
        foldedPress = folded() && (search == null || pressedTab != search);
        if (expressive != ExpressiveLayout.NONE) {
            // The pressed tab gives under the finger; the selection only moves with a drag or a tap.
            startAnimating();
            return;
        }
        if (southstar21) {
            // The drop glides onto the pressed tab and swells there; a drag then moves it by
            // as much as the finger moves, not to where the finger is.
            View tab = tabAt(localX);
            x.target = tab != null ? centerOf(tab) : clampX(localX);
            dragAnchor = x.target - localX;
            dragLastX = localX;
            settleOnArrival = false;
            pendingClick = null;
            returnAt = 0;
            setDropScale(style().dropScale);
            // The glass lights up when the selection itself is pressed.
            glow.target = tab != null && tab == lastSelected ? 1f : 0f;
        } else {
            x.target = clampX(localX);
        }
        startAnimating();
    }

    /** Whether a move to {@code localX} should turn the gesture into a lens drag. */
    @Override
    public boolean shouldStartDrag(float downLocalX, float localX) {
        return Math.abs(localX - downLocalX) > touchSlop;
    }

    @Override
    public void dragTo(float localX) {
        if (guard.broken()) return;
        try {
            dragToNow(localX);
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    private void dragToNow(float localX) {
        dragging = true;
        // A drag along the bar is not a content scroll. Bring a hiding bar back.
        if (hide.target != 0f) hide.target = 0f;
        if (expressive != ExpressiveLayout.NONE || search != null) expandShrunk();
        if (southstar21) {
            x.target = clampX(dragAnchor + localX);
            lean.snap(lean.value + localX - dragLastX);
            dragLastX = localX;
            // Crossing ticks come from step(), for every move of the drop.
            startAnimating();
            return;
        }
        dragX = localX;
        followFinger();
        View target = tabAt(localX);
        // A light tick each time the droplet crosses into another tab.
        if (dragTarget != null && target != dragTarget && style().haptics) {
            performHapticFeedback(Build.VERSION.SDK_INT >= 34
                    ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                    : HapticFeedbackConstants.CLOCK_TICK);
        }
        dragTarget = target;
        startAnimating();
    }

    /** Finger lifted after a drag: snap onto the nearest tab and open it. */
    @Override
    public void endDrag(float localX) {
        if (guard.broken()) return;
        try {
            endDragNow(localX);
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    private void endDragNow(float localX) {
        if (southstar21) {
            // Snap to the tab nearest the drop and open it once the drop has nearly arrived, so
            // Instagram's page switch doesn't stutter the drop on its way. The last crossing
            // tick is the landing; no extra confirm.
            View target = tabAt(x.target);
            release();
            if (target != null) glideThenOpen(target);
            return;
        }
        View target = dragTarget != null ? dragTarget : tabAt(localX);
        release();
        if (target != null) {
            x.target = centerOf(target);
            // Instagram is about to select it: wait for that rather than heading back.
            returnAt = target == lastSelected ? 0 : System.nanoTime() + RETURN_GRACE_NS;
            if (style().haptics) {
                performHapticFeedback(Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
                        ? HapticFeedbackConstants.CONFIRM
                        : HapticFeedbackConstants.VIRTUAL_KEY);
            }
            target.performClick();
        }
    }

    /** Tap finished or gesture cancelled: Instagram handles the tap, the lens settles back. */
    @Override
    public void release() {
        if (guard.broken()) return;
        try {
            releaseNow();
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    private void releaseNow() {
        // A tap on the selected tab brings a shrunk bar back to full size, like on iOS. A tap on
        // another one does as its selection changes (see sync).
        if (!dragging && pressedTab != null && pressedTab == lastSelected) expand();
        tracking = false;
        dragging = false;
        if (southstar21) {
            // Stays swollen until it arrives, then deflates (see step()). If the press didn't
            // select anything, it goes back after a short grace, which a tap's selection beats.
            settleOnArrival = true;
            glow.target = 0f;
            lean.target = 0f;
            if (lastSelected != null && Math.abs(x.target - centerOf(lastSelected)) > 0.5f) {
                returnAt = System.nanoTime() + RETURN_GRACE_NS;
            }
            startAnimating();
            return;
        }
        press.target = 0f;
        // The bar springs back from a rubber band pull, with a little wobble.
        rubber.target = 0f;
        // A tap on another tab: Instagram is about to select it, so stay put and let sync()
        // glide there when it does; go back only if nothing was selected after a while (a long
        // press, a cancel). Otherwise glide back from under the finger to the selected tab.
        if (lastSelected != null) {
            if (pressedTab != null && pressedTab != lastSelected) {
                returnAt = System.nanoTime() + RETURN_GRACE_NS;
            } else {
                x.target = centerOf(lastSelected);
            }
        }
        startAnimating();
    }

    /**
     * Finger lifted after a tap on another tab, with "Switch after the glide" on: the drop
     * glides there first and the tab opens as it arrives, so Instagram's pause while it builds
     * the page lands after the glide instead of stuttering it. False (nothing done) when the
     * tap should go to Instagram as usual: the setting is off, or the tap was on the selected
     * tab (scroll to top) or beside the tabs.
     */
    boolean deferTapOnOtherTab() {
        if (guard.broken()) return false;
        try {
            return deferTapOnOtherTabNow();
        } catch (Throwable t) {
            guard.caught(t);
            return false;
        }
    }

    private boolean deferTapOnOtherTabNow() {
        View target = pressedTab;
        if ((expressive != ExpressiveLayout.NONE || search != null) && !dragging) {
            if (foldedPress) {
                // Only the open tab is left: a tap brings the others back, and isn't one on it,
                // which would scroll its page to the top.
                expand();
                release();
                return true;
            }
            // The tabs aren't as wide as what's drawn for them, so the tap goes to the one drawn there.
            if (!style().switchAfterGlide && target != null && target != lastSelected && target.getParent() == bar) {
                release();
                returnAt = System.nanoTime() + RETURN_GRACE_NS;
                target.performClick();
                return true;
            }
            if (downInGap && target == lastSelected) {
                release();
                return true;
            }
        }
        if (!style().switchAfterGlide || dragging || target == null || target == lastSelected
                || target.getParent() != bar) {
            return false;
        }
        release();
        glideThenOpen(target);
        return true;
    }

    /** The press began while the bar was folded to its open tab. */
    private boolean foldedPress;

    /** Whether the bar is folded to its open tab, or on its way there. */
    private boolean folded() {
        return canFold() && minimize.target > 0.5f;
    }

    private boolean canFold() {
        if (expressive == ExpressiveLayout.NONE) return search != null && !scrollHides();
        return expressive != ExpressiveLayout.DOCKED && !scrollHides();
    }

    /** Sends the drop to {@code target}, which opens once it has nearly arrived (see {@link #step}). */
    private void glideThenOpen(View target) {
        x.target = centerOf(target);
        pendingClick = target;
        returnAt = 0;
        removeCallbacks(openPendingLate);
        postDelayed(openPendingLate, PENDING_TIMEOUT_MS);
        startAnimating();
    }

    /** Opens the tab the drop was heading for, if it still is. */
    private void openPending(View target) {
        if (pendingClick != target) return;
        pendingClick = null;
        removeCallbacks(openPendingLate);
        if (target.getParent() != bar) return;
        // Keep waiting until Instagram selects it, or the selected tab (still the old one for a
        // few hundred ms) pulls the drop back before the switch brings it forward.
        if (target != lastSelected) returnAt = System.nanoTime() + RETURN_GRACE_NS;
        target.performClick();
        startAnimating();
    }

    /** Opens a waiting tab even if the drop stopped animating (the bar got hidden, say). */
    private final Runnable openPendingLate = () -> {
        if (guard.broken()) return;
        try {
            if (pendingClick != null) openPending(pendingClick);
        } catch (Throwable t) {
            guard.caught(t);
        }
    };

    /**
     * Ended by an error: the tabs go back to where Instagram has them, the bar slides back in, and
     * a tab that was waiting for the drop opens now.
     */
    void standDown() {
        View waiting = pendingClick;
        pendingClick = null;
        removeCallbacks(openPendingLate);
        setVisibility(GONE);
        if (appliedHide != 0f) bar.setTranslationY(bar.getTranslationY() - appliedHide);
        appliedHide = 0f;
        expressiveBar.release();
        putBackTabs();
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            child.setScaleX(1f);
            child.setScaleY(1f);
        }
        if (waiting != null) waiting.performClick();
    }

    /** The tab Instagram has selected, as of the last {@link #sync}. */
    View selectedTabView() {
        return lastSelected;
    }

    /**
     * Content was scrolled by a finger moving {@code dy} px (negative = content scrolls down).
     * Like iOS Instagram, scrolling down shrinks the bar and scrolling back up restores it.
     * Hide, when that is the choice, shrinks the bar and slides it off on one spring.
     */
    @Override
    public void onContentScroll(float dy) {
        if (guard.broken()) return;
        try {
            onContentScrollNow(dy);
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    private void onContentScrollNow(float dy) {
        // Beside the page it's in nobody's way.
        if (turn != 0f) return;
        setScrolledDown(dy < 0 && !reelsSelected());
        if (scrollHides()) {
            hideOnContentScroll(dy);
            return;
        }
        float target = dy < 0 && style().shrinkOnScroll ? 1f : 0f;
        if (minimize.target == target) return;
        // TalkBack users find the tabs by their place, and those the bar closes over have none.
        if (target > 0f && search != null && (touchExploring() || style().fullOnReels && reelsSelected())) return;
        if (expressive == ExpressiveLayout.NONE && !style().solid && LiquidGlassNavBarPatch.jelly(getContext())) {
            fold.start(minimize, target, southstar21 ? 420f / 260f : 1f);
        } else {
            fold.turn(minimize, target);
        }
        minimize.target = target;
        startAnimating();
    }

    /** Hide is the active choice: master switch on, not a preview. */
    boolean scrollHides() {
        return (!preview || previewHides) && turn == 0f && style().shrinkOnScroll && style().hideOnScroll;
    }

    /** Hide may move the bar. Reels swipes page reels, and a drag on the bar is the selection. */
    private boolean hideAllowed() {
        return scrollHides() && !dragging && (!reelsSelected() || hidesOnReels());
    }

    /** Hide on Reels too: only where the reel goes on behind the bar, which would leave a black strip otherwise. */
    private boolean hidesOnReels() {
        return style().hideOnReels && reelBehind.getAsBoolean();
    }

    private java.util.function.BooleanSupplier reelBehind = () -> false;

    /** @param behind whether the page showing runs on behind the bar */
    void setReelBehind(java.util.function.BooleanSupplier behind) {
        reelBehind = behind;
    }

    /** The reel was tapped: the bar Hide on Reels too slid away comes back. */
    void onReelTap() {
        if (hide.target != 0f && reelsSelected()) expand();
    }

    private void hideOnContentScroll(float dy) {
        // Shrink's own spring stays parked at 0. Hide's spring drives the shrunk amount.
        float target = dy < 0 && hideAllowed() ? 1f : 0f;
        if (hide.target == target) return;
        hide.target = target;
        startAnimating();
    }

    /** The feed was last scrolled down: what Hide status bar goes by while the bar stays on the screen. */
    private boolean scrolledDown;

    private void setScrolledDown(boolean down) {
        if (scrolledDown == down) return;
        scrolledDown = down;
        // The status bar is looked after before a frame, and a bar that stays put asks for none.
        if (!preview && style().hideStatusBar) bar.invalidate();
    }

    void expand() {
        setScrolledDown(false);
        if (hide.target != 0f) {
            hide.target = 0f;
            startAnimating();
        }
        expandShrunk();
    }

    private void expandShrunk() {
        if (minimize.target == 0f) return;
        fold.turn(minimize, 0f);
        minimize.target = 0f;
        startAnimating();
    }

    /** The settings preview never slides its bar away, and never hides the status bar. */
    void setPreview(boolean preview) {
        this.preview = preview;
        if (preview) statusBar.release("preview");
    }

    private boolean previewHides;

    /** The demo of Hide on Reels too: there the bar does leave the card. */
    void hideInPreview() {
        previewHides = true;
    }

    /** @param px system navigation bar inset under the bar's parent, in px */
    void setBelowScreen(java.util.function.IntSupplier px) {
        belowScreen = px != null ? px : () -> 0;
    }

    /** 0 = in place, 1 = fully slid off by Hide. */
    float hideProgress() {
        float v = hide.value;
        if (v < 0f) return 0f;
        return v > 1f ? 1f : v;
    }

    /** Translation Hide has applied, in px. Zero when Hide is not moving the bar. */
    float hideTranslation() {
        return appliedHide;
    }

    /**
     * Moves the bar by Hide's own translation and nothing else. A translationY written by
     * Instagram or another patch is left as they set it. Called from pre-draw, on the UI thread.
     */
    void applyScrollHide() {
        try {
            applyScrollHideBody();
        } finally {
            syncStatusBar();
        }
    }

    private void applyScrollHideBody() {
        // Hide is no longer the choice, or Reels or a drag forbids it: spring back.
        if (hide.target != 0f && !hideAllowed()) {
            hide.target = 0f;
            startAnimating();
        }
        // Drawing steps the spring. If that did not happen since the last apply, step here.
        if (!hide.isAtRest() && hideStepSerial == hideAppliedSerial) stepHide(hideDt());
        hideAppliedSerial = hideStepSerial;
        if (bar.getHeight() <= 0) {
            if (!hide.isAtRest()) postInvalidateOnAnimation();
            return;
        }
        float progress = hideProgress();
        float want = progress > 0f ? hideDistance() * progress : 0f;
        float current = bar.getTranslationY();
        // Someone replaced translationY outright. Don't add our offset on top of theirs.
        if (!Float.isNaN(lastHideWrite) && Math.abs(current - lastHideWrite) > 0.5f) {
            glass.setOut(false);
            appliedHide = 0f;
            lastHideWrite = current;
            if (hide.value != 0f || hide.target != 0f) hide.snap(0f);
            return;
        }
        float foreign = current - appliedHide;
        // Already slid off by something else, and we have not moved it. Leave it.
        if (want > 0f && appliedHide == 0f && foreign >= bar.getHeight()) {
            hide.snap(0f);
            lastHideWrite = current;
            return;
        }
        float next = foreign + want;
        if (next != current) bar.setTranslationY(next);
        appliedHide = want;
        lastHideWrite = bar.getTranslationY();
        glass.setOut(progress >= 1f && isBelowScreen());
        // The lens follows the bar. sync() does this too; doing it here covers a step after sync.
        float ty = bar.getTranslationY() + bar.getTop() - extraTop / 2f - getTop();
        if (getTranslationY() != ty) setTranslationY(ty);
        if (!hide.isAtRest()) postInvalidateOnAnimation();
    }

    private final int[] barAt = new int[2];

    /** In a container that ends further up than the navigation area, slid out it can still show. */
    private boolean isBelowScreen() {
        bar.getLocationInWindow(barAt);
        return clears(barAt[1], extraTop, bar.getRootView().getHeight());
    }

    /** Whether nothing of a bar at {@code top} in its window shows, with what swells {@code above} it. */
    static boolean clears(int top, int above, int window) {
        return window > 0 && top - above >= window;
    }

    /**
     * The header keeps its top inset while a hide is really in effect, or for the first 600 ms
     * of the request. A ladder that gave up with the bar still shown returns false.
     */
    boolean statusBarFrozenForHeader() {
        return statusBar.freezeForHeader();
    }

    /** The hide ladder gave up and the status bar is still shown. */
    boolean statusBarFreezeAbort() {
        return statusBar.freezeAbort();
    }

    /** Show the status bar now. This hide edge stays spent until the bar scrolls back. */
    void releaseStatusBar() {
        statusBar.release("paused");
    }

    /**
     * Hide the status bar while the floating bar is hidden on the feed (or, with a bar that shrinks
     * or stays, while the feed is scrolled down), and show it when the bar is back or the feed no
     * longer owns the window. Runs from pre-draw. With a bar that hides the decision follows the
     * spring, so a missed scroll sample cannot leave the status bar shown.
     * {@code hide()} still runs only on an attached, focused window; later frames keep it.
     */
    private void syncStatusBar() {
        long now = SystemClock.uptimeMillis();
        if (now < statusSyncCooldown) {
            wakeStatusBar();
            return;
        }
        try {
            syncStatusBarBody();
        } catch (Throwable ignored) {
            statusSyncCooldown = now + 5000;
        }
        wakeStatusBar();
    }

    /**
     * The ladder times out by frame time. If the feed stops drawing, queue one draw so the
     * next step still runs. At most one wakeup is posted.
     */
    private void wakeStatusBar() {
        if (preview || statusWakePosted || !statusLatched) return;
        boolean waiting = !statusHideArmed && !statusBlocked() && feedShowsBar();
        if (waiting && statusWakes >= 40) waiting = false;
        if (!waiting && !statusBar.needsFrame()) return;
        statusWakePosted = true;
        statusWakes++;
        bar.postDelayed(() -> {
            statusWakePosted = false;
            if (!isAttachedToWindow() || !statusLatched) return;
            bar.invalidate();
        }, 250);
    }

    /**
     * With a bar that hides it follows the bar on screen, not the last scroll sample. A scroll that
     * starts at the top can miss that sample; the bar being off screen does not. A bar that shrinks or
     * stays is always there, so it's the scroll itself then.
     */
    private boolean wantStatusHidden() {
        if (preview || statusBlocked()) {
            statusLatched = false;
            return false;
        }
        if (!scrollHides()) {
            statusLatched = scrolledDown;
            return statusLatched;
        }
        float progress = hideProgress();
        float dist = bar.getHeight() > 0 ? hideDistance() : 0f;
        boolean mostly = progress >= 0.5f || (dist > 0f && appliedHide >= dist * 0.5f);
        boolean back = progress <= 0.05f && (dist <= 0f || appliedHide <= dist * 0.05f);
        if (statusLatched) {
            if (back) statusLatched = false;
        } else if (mostly) {
            statusLatched = true;
        }
        return statusLatched;
    }

    private void syncStatusBarBody() {
        if (preview) return;
        if (!wantStatusHidden()) {
            statusHideArmed = false;
            statusWakes = 0;
            statusBar.release("target");
            return;
        }
        // Not measured yet: wait. Do not show or hide, and do not consume this edge.
        if (bar.getVisibility() == VISIBLE && bar.getHeight() <= 0
                && isAttachedToWindow() && getWindowVisibility() == VISIBLE) {
            if (statusHideArmed) statusBar.tick(bar, statusWindow());
            return;
        }
        if (!feedShowsBar()) {
            statusBar.release("feed");
            // Not attached yet: the next frame retries. A bar that has left the screen spends
            // the edge so a hidden status bar is not left up over another page.
            statusHideArmed = isAttachedToWindow();
            return;
        }
        Window window = statusWindow();
        if (statusBar.holdHidden(window, bar)) statusHideArmed = true;
    }

    /**
     * The activity window that hosts the bar. The bar's own context is tried first, then the
     * root view's context: Instagram sometimes wraps the context the view was built with.
     */
    private Window statusWindow() {
        Activity activity = LiquidGlassController.activityOf(bar.getContext());
        if (activity == null) {
            View root = bar.getRootView();
            if (root != null) activity = LiquidGlassController.activityOf(root.getContext());
        }
        if (activity != null) return activity.getWindow();
        return BackdropSampler.windowOf(bar.getContext());
    }

    /** True when this scroll must leave the status bar shown. */
    private boolean statusBlocked() {
        return !style().hideStatusBar || turn != 0f || reelsSelected() || dragging;
    }

    /** The feed bar is attached, visible, and its window is on screen. */
    private boolean feedShowsBar() {
        return isAttachedToWindow() && getWindowVisibility() == VISIBLE
                && bar.getVisibility() == VISIBLE && bar.getHeight() > 0;
    }

    private void watchStatusBarActivity() {
        if (preview || statusWatch != null) return;
        Activity activity = LiquidGlassController.activityOf(getContext());
        if (activity == null) return;
        statusWatchActivity = activity;
        statusWatchApp = activity.getApplication();
        statusWatch = new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, android.os.Bundle savedInstanceState) {
            }

            @Override
            public void onActivityStarted(Activity activity) {
            }

            @Override
            public void onActivityResumed(Activity activity) {
            }

            @Override
            public void onActivityPaused(Activity activity) {
                if (activity == statusWatchActivity) statusBar.release("activity");
            }

            @Override
            public void onActivityStopped(Activity activity) {
                if (activity == statusWatchActivity) statusBar.release("stopped");
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, android.os.Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
                if (activity != statusWatchActivity) return;
                statusBar.release("destroyed");
                unwatchStatusBarActivity();
            }
        };
        statusWatchApp.registerActivityLifecycleCallbacks(statusWatch);
    }

    private void unwatchStatusBarActivity() {
        if (statusWatchApp != null && statusWatch != null) {
            statusWatchApp.unregisterActivityLifecycleCallbacks(statusWatch);
        }
        statusWatch = null;
        statusWatchApp = null;
        statusWatchActivity = null;
    }

    private void stepHide(float dt) {
        hide.step(dt);
        hideSteppedAt = System.nanoTime();
        hideStepSerial++;
    }

    private float hideDt() {
        long now = System.nanoTime();
        return hideSteppedAt == 0 ? 1f / 120f : Math.min((now - hideSteppedAt) / 1e9f, 1f / 30f);
    }

    /** The drop isn't drawn (no tab yet, or the pill isn't measured). Hide still has to finish. */
    private void stepHideWhileUndrawn() {
        if (hide.isAtRest()) return;
        stepHide(hideDt());
        applyScrollHide();
    }

    /**
     * How far the unscaled bar must travel to clear the screen: its layout height (the Bottom
     * gap is part of it, see LiquidGlassController), the system navigation inset, and the lens
     * and shadow that hang past the view.
     * Shrink scales around the bottom center and does not change {@code getHeight()}, so the
     * shorter visual bar still ends past {@code translationY >= height}.
     */
    private float hideDistance() {
        int margin = 0;
        ViewGroup.LayoutParams lp = bar.getLayoutParams();
        if (lp instanceof ViewGroup.MarginLayoutParams) {
            margin = Math.max(0, ((ViewGroup.MarginLayoutParams) lp).bottomMargin);
        }
        float inset = Math.max(0, belowScreen.getAsInt());
        float overhang = extraTop + 6f * density;
        float dist = bar.getHeight() + margin + inset + overhang;
        return Math.max(bar.getHeight() + 1f, dist);
    }

    /** The Reels tab is selected. Vertical swipes there page reels, they don't scroll a feed. */
    private boolean reelsSelected() {
        if (reelsTabId == Integer.MIN_VALUE) {
            reelsTabId = LiquidGlassController.reelsTabId(bar);
        }
        if (reelsTabId == 0) return false;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getId() == reelsTabId && (child.isSelected() || child.isActivated())) return true;
        }
        return false;
    }

    /** This view's x of the center of the {@code index}th visible tab, or NaN if there's none. */
    float tabCenterX(int index) {
        int n = 0;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != VISIBLE) continue;
            if (n++ == index) return centerOf(child);
        }
        return Float.NaN;
    }

    private View tabAt(float lensX) {
        float bx = lensX + getLeft() - bar.getLeft();
        // Where the tabs are drawn; along a drag, where the selection moves between them.
        if (expressive != ExpressiveLayout.NONE && !dragging) {
            View drawn = expressiveBar.tabAt(bx);
            if (drawn != null) return drawn;
        }
        return nearestTab(bx);
    }

    /** The tab whose center is nearest to {@code bx}, in the bar's coordinates. */
    private View nearestTab(float bx) {
        View best = null;
        float bestDist = Float.MAX_VALUE;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != VISIBLE || gone(child)) continue;
            float dist = Math.abs(barCenterOf(child) - bx);
            if (dist < bestDist) {
                bestDist = dist;
                best = child;
            }
        }
        return best;
    }

    private float centerOf(View tab) {
        return barCenterOf(tab) + bar.getLeft() - getLeft();
    }

    /** Horizontal center of a tab in the bar's coordinates, including its shrink transform. */
    private float barCenterOf(View tab) {
        // The Expressive bars move their tabs about: the selection goes by where Instagram has them.
        if (expressive != ExpressiveLayout.NONE) return expressiveBar.middle(tab);
        return tab.getLeft() + tab.getPivotX() + (tab.getWidth() / 2f - tab.getPivotX()) * tab.getScaleX()
                + tab.getTranslationX();
    }

    /** iOS style: where the finger is during a drag, in this view's x. */
    private float dragX;

    /**
     * iOS style, during a drag: puts the capsule under the finger, kept inside the bar, and pulls
     * the bar after a finger past its ends, like iOS's rubber band. Runs on every move and every
     * frame: the bar keeps sliding between moves, and the capsule must slide with it rather
     * than stay where the bar was (it looked pulled the other way).
     */
    private void followFinger() {
        float clamped = clampX(dragX);
        // The clamp already includes the bar's current offset; add it back to get how far
        // past the bar's resting end the finger is.
        rubber.target = expressive != ExpressiveLayout.NONE ? 0f : rubberBand(dragX - clamped + appliedLean);
        // Glides there on its spring, even on a fast swipe; applyMinimize() carries it along
        // as the bar itself moves.
        x.target = clamped;
    }

    /**
     * iOS's rubber band: how far the bar moves for a finger {@code overshoot} px past its end.
     * About 14dp at 50dp past, never more than 28dp.
     */
    private float rubberBand(float overshoot) {
        float limit = 28f * density;
        float o = Math.abs(overshoot);
        if (o < 0.5f) return 0f;
        return Math.signum(overshoot) * limit * (1f - 1f / (o * 0.55f / limit + 1f));
    }

    private float clampX(float value) {
        if (expressive != ExpressiveLayout.NONE) return betweenTabs(value);
        float half = currentRestWidth() * 0.5f;
        if (search != null) {
            float end = searchPill.centerX();
            return end < pill.left ? Math.max(end, Math.min(pill.right - half, value))
                    : Math.max(pill.left + half, Math.min(end, value));
        }
        return Math.max(pill.left + half, Math.min(pill.right - half, value));
    }

    /** {@code value}, no further out than the middle of the first and the last tab, Search on its own included. */
    private float betweenTabs(float value) {
        float first = Float.MAX_VALUE, last = -Float.MAX_VALUE;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != VISIBLE || gone(child)) continue;
            first = Math.min(first, centerOf(child));
            last = Math.max(last, centerOf(child));
        }
        return first > last ? value : Math.max(first, Math.min(last, value));
    }

    // endregion

    // region Layout sync

    /** Redraws the glass when the tilt moved the light. */
    private final TiltLight.Listener tiltListener = () -> {
        invalidate();
        LiquidGlassLens.this.glass.invalidateLook();
    };
    private boolean tilting;
    /** Why the glint stands still for now, whatever the phone does (the HOLD_ bits). */
    private int tiltHolds;
    /** Instagram's bar, covered by the settled menu. */
    private static final int HOLD_PAUSED = 1;
    /** A preview that stopped drawing: out of sight, or a still that has settled. */
    private static final int HOLD_FROZEN = 2;
    /** A still preview (the saved builds, a gallery's bars): a picture, not a live bar. */
    private static final int HOLD_STILL = 4;
    /** Hide has slid the bar off the screen. */
    private static final int HOLD_OUT = 8;

    void setTiltPaused(boolean held) {
        holdTilt(HOLD_PAUSED, held);
    }

    void setTiltFrozen(boolean held) {
        holdTilt(HOLD_FROZEN, held);
    }

    void setTiltOut(boolean held) {
        holdTilt(HOLD_OUT, held);
    }

    void setTiltStill(boolean held) {
        holdTilt(HOLD_STILL, held);
    }

    private void holdTilt(int reason, boolean held) {
        int holds = held ? tiltHolds | reason : tiltHolds & ~reason;
        if (holds == tiltHolds) return;
        tiltHolds = holds;
        updateTilt();
    }

    private void updateTilt() {
        updateTilt(isAttachedToWindow() ? getWindowVisibility() : GONE);
    }

    /**
     * Keeps the motion sensor on only while the glint can be seen moving: the setting is on, the
     * view is attached, its window is showing (so not with the screen off), the shaders exist and
     * nothing holds it (see {@link #tiltHolds}).
     *
     * @param windowVisibility the window's visibility: passed in, because while a view is being
     *                         detached it still reads as attached and its window as visible
     */
    private void updateTilt(int windowVisibility) {
        boolean want = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && windowVisibility == VISIBLE
                && tiltHolds == 0 && bar.getVisibility() == VISIBLE && style().tiltLight
                && !style().solid && !style().lightweight;
        if (want == tilting) return;
        tilting = want;
        TiltLight.setActive(getContext(), tiltListener, want);
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateTilt();
        watchStatusBarActivity();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        // Still reads as attached here: let the sensor go regardless.
        updateTilt(GONE);
        unwatchStatusBarActivity();
        statusHideArmed = false;
        statusBar.release("detached");
        // Let go of the recorded page; recorded again the next time the drop or lens is drawn.
        if (scene != null) scene.discardDisplayList();
        if (clip != null) clip.discardDisplayList();
    }

    @Override
    protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        updateTilt(visibility);
        // The window left the screen. Show the status bar even if the hide spring was already 0.
        if (visibility != VISIBLE) statusBar.release("window");
        // Pause and resume both come through here. Don't come back with the bar still slid off.
        if (hide.value != 0f || hide.target != 0f || appliedHide != 0f) {
            hide.snap(0f);
            applyScrollHide();
        } else if (visibility != VISIBLE) {
            statusHideArmed = false;
        }
    }

    /** Called by the controller every pre-draw to follow the bar around. */
    void sync() {
        sync(true);
    }

    /**
     * @param live whether what's behind the bar may have changed this frame: the drop records
     *             it like the glass does, so it's drawn again only then (or while it moves)
     */
    void sync(boolean live) {
        updateTilt();
        applyExpressive(style());
        applyStyle(style().southstar21);
        if (getVisibility() != bar.getVisibility()) setVisibility(bar.getVisibility());
        // Centered on the bar, however the parent lays the taller view out.
        float ty = bar.getTranslationY() + bar.getTop() - extraTop / 2f - getTop();
        if (getTranslationY() != ty) setTranslationY(ty);
        if (getAlpha() != bar.getAlpha()) setAlpha(bar.getAlpha());

        View selected = selectedTab();
        // While Instagram switches tabs there can be a frame with none selected. Keep the lens
        // where it is instead of hiding it and then snapping it onto the new tab.
        if (selected == null && lastSelected != null && lastSelected.getParent() == bar
                && lastSelected.getVisibility() != GONE) {
            selected = lastSelected;
        }
        if (selected != lastSelected && lastSelected != null) expand();
        syncSearch(selected);
        applyMinimize(selected);
        if (southstar21) glass.setGlow(glow.value, x.value + getLeft() - bar.getLeft());
        if (selected != lastSelected) {
            if (lastSelected == null || selected == null) {
                if (selected != null) x.snap(centerOf(selected));
            } else if (!dragging) {
                float c = centerOf(selected);
                x.target = c;
                returnAt = 0;
                if (southstar21) {
                    // The drop swells, travels and deflates on
                    // arrival. Not again if a tap already brought it there.
                    if (!tracking && Math.abs(x.value - c) > settleDistance()) {
                        press.target = 1f;
                        setDropScale(style().dropScale);
                        settleOnArrival = true;
                    }
                } else if (!tracking && expressive == ExpressiveLayout.NONE) {
                    // Short pop while sliding to a tab chosen some other way (e.g. swipe paging).
                    press.kick(2.5f);
                }
            }
            lastSelected = selected;
            startAnimating();
        } else if (selected != null && !tracking && returnAt == 0 && pendingClick == null) {
            // (A released drop waits on the tab it went to, for the
            // click it's about to send or for Instagram to select it, before following again.)
            // Follow the tab when the bar moves under it (layout, shrinking while scrolling).
            // A settled lens stays locked to the tab; one still gliding is only retargeted, so
            // it never jumps mid-animation.
            float c = centerOf(selected);
            boolean settled = Math.abs(x.value - x.target) < 2 * density;
            if (settled) {
                // Drawn once where it now is; from then on it's there.
                if (keepOn(x, c)) invalidate();
            } else if (Math.abs(x.target - c) > 0.5f) {
                x.target = c;
                startAnimating();
            }
        }
        if (expressive != ExpressiveLayout.NONE) {
            float bx = x.value + getLeft() - bar.getLeft();
            boolean changed = expressiveBar.update(style(), glass.isDark(), bx,
                    nearestTab(x.target + getLeft() - bar.getLeft()), lastSelected != null, foldAmount(),
                    press.value, pressedTab, glass.getFullPill());
            if (changed) glass.invalidateSelf();
        }
        if (live || isAnimating()) invalidate();
    }

    /** How folded the Expressive bar is. Hide slides it off as it is, and the docked one stays. */
    private float foldAmount() {
        return canFold() ? Math.max(0f, Math.min(1f, minimize.value)) : 0f;
    }

    private ExpressiveLook expressiveLook = ExpressiveLook.PLAIN;

    /** Switches to one of the Expressive bars, from one to another, or back to the plain bar. */
    private void applyExpressive(NavbarStyle style) {
        int kind = style.expressive;
        if (style.expressiveLook != expressiveLook) {
            // Its springs may have been set to another speed.
            expressiveLook = style.expressiveLook;
            if (kind != ExpressiveLayout.NONE) styleApplied = false;
        }
        if (kind == expressive) return;
        expressive = kind;
        // Its springs are tuned for each bar, and the tabs are the other styles' to scale again.
        styleApplied = false;
        appliedMinimize = -1f;
        if (kind == ExpressiveLayout.NONE) {
            expressiveBar.release();
            return;
        }
        glass.setMinimize(0f);
        glass.setPaneTransform(1f, 0f);
        glass.setLiquid(0f);
        rubber.snap(0f);
        hold.snap(0f);
        clearRestingCapsule();
    }

    /**
     * Scales the whole bar down around its bottom center while content scrolls, like iOS
     * Instagram: the pill and all five tabs shrink together and stay tappable.
     * In Hide mode the amount is the hide spring, so the bar shrinks while it slides.
     */
    private void applyMinimize(View selected) {
        boolean hides = scrollHides();
        if (hides) hideDrivesShrink = true;
        else if (hide.isAtRest()) hideDrivesShrink = false;
        // Park Shrink's spring so it cannot race the hide spring. On the way out of Hide,
        // keep following hide until it rests, then Shrink's own value (still 0) takes over.
        if (hides && (minimize.value != 0f || minimize.target != 0f)) {
            fold.stop(minimize);
            minimize.snap(0f);
        }
        // The Expressive bar places its tabs itself, once the selection is known (see sync).
        if (expressive != ExpressiveLayout.NONE) return;
        // With Search on its own the bar slides off as it is: closing over a tab on the way would be one motion too many.
        float raw = !hides && !hideDrivesShrink ? minimize.value : search != null ? 0f : hide.value;
        float m = raw < 0f ? 0f : (raw > 1f ? 1f : raw);
        float mh = m;
        if (fold.moving() && !hides && !hideDrivesShrink) {
            m = Math.max(-0.25f, Math.min(1.25f, raw));
            mh = Math.max(-0.25f, Math.min(1.25f, fold.height.value));
        }
        float swell = 1f;
        float leanPx = 0f;
        if (southstar21) {
            // While the drop is pressed the bar shrinks back by 20dp across, so the drop stands
            // out from it, and leans up to 4dp with a drag.
            float width = Math.max(1f, glass.getFullPill().width());
            swell = 1f - 20f * density / width * Math.max(0f, Math.min(1f, press.value));
            float f = Math.max(-1f, Math.min(1f, lean.value / width));
            float a = Math.abs(f);
            leanPx = 4f * density * Math.signum(f) * (1f - (1f - a) * (1f - a));
            glass.setLiquid(0f);
        } else {
            // iOS: while a finger is down the bar zooms in a little (10dp across) and its glass
            // turns more liquid (see LiquidGlassDrawable.setLiquid).
            float width = Math.max(1f, glass.getFullPill().width());
            float h = Math.max(0f, hold.value);
            // Beside Search it zooms less, or the two would close the gap between them.
            swell = 1f + (search != null ? 4f : 10f) * density / width * h;
            glass.setLiquid(Math.min(1.2f, h));
            leanPx = Math.round(rubber.value * 2f) / 2f;
            // The capsule rides along with the bar: shift it by exactly as much as the bar
            // moves, so it neither lags behind the bar nor has to jump to catch up.
            if (leanPx != appliedLean) x.value += leanPx - appliedLean;
        }
        boolean folds = m != mh;
        boolean transformed = swell != 1f || leanPx != 0f || appliedSwell != 1f || appliedLean != 0f
                || folds || appliedFold;
        int places = search == null ? 0 : placesKey(glass.getFullPill());
        if (places == placedFor && m == appliedMinimize && mh == appliedHeight && swell == appliedSwell && leanPx == appliedLean
                && selected == lastSelected) {
            return;
        }
        placedFor = places;
        appliedMinimize = m;
        appliedHeight = mh;
        appliedFold = folds;
        appliedSwell = swell;
        appliedLean = leanPx;

        glass.setMinimize(m, mh);
        glass.setPaneTransform(swell, leanPx);
        bar.invalidateOutline();

        RectF full = glass.getFullPill();
        float scale = glass.currentScale();
        if (search != null) {
            placeApart(full, scale, swell, leanPx);
            return;
        }
        // The swell is around the shrunk pill's center, half its height above the shared pivot.
        // The tabs keep their shape: a bar whose width and height differ moves them to where it is.
        float swellDy = folds ? full.height() / 2f * (scale * swell - glass.scaleY())
                : full.height() * scale / 2f * (swell - 1f);
        float along = folds ? (glass.scaleX() - scale) * swell : 0f;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            // Shared pivot so the tabs keep their spacing relative to the shrinking pill.
            child.setPivotX(full.centerX() - child.getLeft());
            child.setPivotY(full.bottom - child.getTop());
            child.setScaleX(scale * swell);
            child.setScaleY(scale * swell);
            // Only touch the tabs' translation while the southstar21 style moves them.
            if (transformed) {
                child.setTranslationX(leanPx + along * (child.getLeft() + child.getWidth() / 2f - full.centerX()));
                child.setTranslationY(swellDy);
            }
        }
    }

    /** Switches the springs between the iOS style and the southstar21 style. */
    private void applyStyle(boolean on) {
        if (styleApplied && on == southstar21) return;
        styleApplied = true;
        fold.stop(minimize);
        southstar21 = on;
        // The drop moves on a stiff, critically damped spring; the iOS one overshoots a little.
        x.tune(on ? 1000f : 420f, on ? 1f : 0.68f);
        press.tune(on ? 1000f : 560f, on ? 1f : 0.62f);
        minimize.tune(on ? 420f : 260f, 0.86f);
        hide.tune(on ? 420f : 260f, 0.86f);
        if (expressive != ExpressiveLayout.NONE) {
            // Material's springs: the fast one for what changes size, the default for what travels.
            boolean fast = expressive == ExpressiveLayout.GROUP || expressive == ExpressiveLayout.DOCKED;
            ExpressiveLook look = expressiveLook;
            x.tune(look.stiffness(fast ? 800f : 380f), look.damping(fast ? 0.6f : 0.8f));
            press.tune(look.stiffness(800f), look.damping(0.6f));
            minimize.tune(look.stiffness(380f), look.damping(0.8f));
        }
        dropScaleX.snap(1f);
        dropScaleY.snap(1f);
        squash.snap(0f);
        lean.snap(0f);
        glow.snap(0f);
        settleOnArrival = false;
        pendingClick = null;
        returnAt = 0;
        overTab = null;
        if (!on) press.target = tracking ? 1f : 0f;
        glass.setGlow(0f, 0f);
        glass.setSouthstar21(on);
        startAnimating();
    }

    private void setDropScale(float scale) {
        dropScaleX.target = scale;
        dropScaleY.target = scale;
    }

    /** Distance between the first and last tab centers. */
    private float tabRange() {
        float min = Float.MAX_VALUE, max = -Float.MAX_VALUE;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() != VISIBLE || gone(child)) continue;
            float c = barCenterOf(child);
            min = Math.min(min, c);
            max = Math.max(max, c);
        }
        return max > min ? max - min : Math.max(1f, pill.width());
    }

    private int visibleTabCount() {
        int n = 0;
        for (int i = 0; i < bar.getChildCount(); i++) {
            if (bar.getChildAt(i).getVisibility() == VISIBLE) n++;
        }
        return n;
    }

    /** How close counts as arrived: within 2.5% of the bar's range. */
    private float settleDistance() {
        return Math.max(density, 0.025f * tabRange());
    }

    /**
     * The selected tab. Right after a tap Instagram can briefly mark both the old and the new
     * tab selected, so prefer the one that wasn't selected before.
     */
    private View selectedTab() {
        View previous = null;
        for (int i = 0; i < bar.getChildCount(); i++) {
            View child = bar.getChildAt(i);
            if (child.getVisibility() == GONE || !(child.isSelected() || child.isActivated())) continue;
            if (child != lastSelected) return child;
            previous = child;
        }
        return previous;
    }

    private void updatePill() {
        RectF p = glass.getPill();
        float dx = bar.getLeft() - getLeft();
        float dy = bar.getTop() + bar.getTranslationY() - getTop() - getTranslationY();
        pill.set(p.left + dx, p.top + dy, p.right + dx, p.bottom + dy);
        if (search == null) return;
        RectF s = glass.getSearchPill();
        searchPill.set(s.left + dx, s.top + dy, s.right + dx, s.bottom + dy);
    }

    private float currentRestWidth() {
        View ref = lastSelected != null ? lastSelected : (bar.getChildCount() > 0 ? bar.getChildAt(0) : null);
        float tab = ref != null ? ref.getWidth() * ref.getScaleX() : pill.height();
        // iOS Instagram's selected capsule is about 10dp wider than its tab, shrinking with the bar.
        float width = Math.min(tab + style().selectionWidthDp * density * glass.currentScale(), pill.width());
        if (search == null || expressive != ExpressiveLayout.NONE) return width;
        // Round in a piece that is: on Search, and on the bar as it closes over its open tab.
        float round = pill.height() - 2 * style().selectionInsetDp * density * glass.currentScale();
        tab = glass.split.slot(visibleTabCount() - 1, style().tabInsetDp * density) * glass.currentScale();
        width = Math.min(tab + style().selectionWidthDp * density * glass.currentScale(), Math.max(round, pill.width()));
        return ColorMath.lerp(ColorMath.lerp(width, round, glass.split.shut), round, toSearch());
    }

    // endregion

    // region Animation

    private boolean isAnimating() {
        return returnAt != 0 || !x.isAtRest() || !press.isAtRest() || !width.isAtRest()
                || !minimize.isAtRest() || fold.moving() || !hide.isAtRest() || !hold.isAtRest()
                || !rubber.isAtRest() || pendingClick != null
                || expressive != ExpressiveLayout.NONE && !expressiveBar.atRest()
                || southstar21 && (!dropScaleX.isAtRest() || !dropScaleY.isAtRest() || !squash.isAtRest()
                || !lean.isAtRest() || !glow.isAtRest() || settleOnArrival);
    }

    private void startAnimating() {
        lastFrame = 0;
        postInvalidateOnAnimation();
    }
    /**
     * Keeps the settled selection on its tab: at rest exactly, or it stays up to half a pixel
     * beside it for good. Nothing to do for a tab without a place (NaN).
     *
     * @return whether it was moved
     */
    static boolean keepOn(Spring x, float center) {
        if (Float.isNaN(center) || Math.abs(x.value - center) <= 0.5f && (!x.isAtRest() || x.value == center)) return false;
        x.snap(center);
        return true;
    }


    private void step() {
        boolean moved = isAnimating();
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 1f / 120f : Math.min((now - lastFrame) / 1e9f, 1f / 30f);
        lastFrame = now;
        if (expressive != ExpressiveLayout.NONE && !android.animation.ValueAnimator.areAnimatorsEnabled()) {
            // Remove animations: straight to where it's going.
            x.snap(x.target);
            press.snap(press.target);
            minimize.snap(minimize.target);
        }
        if (expressive != ExpressiveLayout.NONE) {
            expressiveBar.step(dt, lastSelected == null ? null : nearestTab(x.target + getLeft() - bar.getLeft()), dragging,
                    !android.animation.ValueAnimator.areAnimatorsEnabled());
        }
        x.step(dt);
        press.step(dt);
        minimize.step(dt);
        fold.step(dt, minimize);
        stepHide(dt);
        // iOS: the bar's zoom and liquid glass follow the finger, softly and a little springy.
        hold.target = tracking && !southstar21 && expressive == ExpressiveLayout.NONE ? 1f : 0f;
        hold.step(dt);
        rubber.step(dt);
        if (dragging && !southstar21) followFinger();
        if (pendingClick != null) {
            int tabs = Math.max(2, visibleTabCount());
            if (Math.abs(x.value - x.target) < 0.2f * tabRange() / (tabs - 1)) {
                // Not from inside drawing: the click switches Instagram's page.
                View target = pendingClick;
                post(() -> openPending(target));
            }
        }
        if (!southstar21 && returnAt != 0 && now >= returnAt) {
            // Nothing got selected: back to the selected tab.
            returnAt = 0;
            if (!tracking && lastSelected != null) x.target = centerOf(lastSelected);
        }
        if (southstar21) stepSouthstar21(dt, now);
        // Stretch along the direction of travel, like a droplet being dragged.
        width.target = 1f + Math.min(Math.abs(x.velocity) / (pill.width() * 2.2f), 0.45f);
        width.step(dt);
        // One frame more after the last step: the bar's own size and place are set before drawing.
        if (moved || isAnimating() || tracking) postInvalidateOnAnimation();
    }

    private void stepSouthstar21(float dt, long now) {
        float range = tabRange();
        // Only a drag stretches the drop; glides and taps move it without.
        squash.target = dragging ? x.velocity / range / 10f : 0f;
        squash.step(dt);
        dropScaleX.step(dt);
        dropScaleY.step(dt);
        lean.step(dt);
        glow.step(dt);

        float distance = Math.abs(x.value - x.target);
        if (returnAt != 0 && now >= returnAt) {
            returnAt = 0;
            if (!tracking && lastSelected != null) {
                // Nothing got selected: swell, glide back and deflate there.
                x.target = centerOf(lastSelected);
                press.target = 1f;
                setDropScale(style().dropScale);
                settleOnArrival = true;
                distance = Math.abs(x.value - x.target);
            }
        }
        // Deflates on arrival, also while waiting for Instagram to select the tab (a return
        // trip swells it again).
        if (settleOnArrival && !tracking && distance < settleDistance()) {
            settleOnArrival = false;
            press.target = 0f;
            setDropScale(1f);
            squash.target = 0f;
        }

        // A tick each time the drop's center crosses onto another tab, dragged or gliding.
        View over = tabAt(x.value);
        if (overTab != null && over != null && over != overTab && style().haptics) {
            performHapticFeedback(Build.VERSION.SDK_INT >= 34
                    ? HapticFeedbackConstants.SEGMENT_FREQUENT_TICK
                    : HapticFeedbackConstants.CLOCK_TICK);
        }
        overTab = over;
    }

    // endregion

    // region Drawing

    @Override
    public void draw(Canvas canvas) {
        if (guard.broken()) return;
        int depth = canvas.getSaveCount();
        try {
            super.draw(canvas);
        } catch (Throwable t) {
            guard.caught(t, canvas, depth);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        // The drop isn't drawn with no tab selected. Hide still has to finish its spring.
        if (bar.getVisibility() != VISIBLE || lastSelected == null && !tracking) {
            clearRestingCapsule();
            stepHideWhileUndrawn();
            return;
        }
        updatePill();
        if (pill.isEmpty()) {
            clearRestingCapsule();
            stepHideWhileUndrawn();
            return;
        }
        step();
        if (expressive != ExpressiveLayout.NONE) {
            // Drawn by the bar, under its tabs. What the springs just did shows on the next frame.
            if (expressiveBar.behind(x.value + getLeft() - bar.getLeft(), foldAmount(), press.value)) {
                postInvalidateOnAnimation();
            }
            return;
        }
        if (southstar21) {
            drawDrop(canvas);
            return;
        }

        float p = Math.max(0f, press.value);
        // iOS Instagram's indicator stays capsule sized: it only swells a touch while moving.
        float scale = glass.currentScale();
        // iOS Instagram's capsule sits a few dp inside the bar (Selection inset, 4dp by default).
        float inset = style().selectionInsetDp * density * scale;
        float maxW = pill.width() - 2 * inset;
        float maxH = pill.height() - 2 * inset;
        float restH = pill.height() - 2 * inset;
        float way = toSearch();
        float from = search == null ? pill.left : ColorMath.lerp(pill.left, searchPill.left, way);
        float to = search == null ? pill.right : ColorMath.lerp(pill.right, searchPill.right, way);
        float restW = currentRestWidth(), on = betweenTabs(x.value);
        restW = Selection.narrowed(restW, Selection.pushed(on, restW, from + inset, to - inset), restH);
        float pressedW = restW * 1.05f;

        // Stock iOS keeps the capsule's size and shape while it moves (it only scales with the
        // bar, which zooms in a little while pressed). With "Glass while dragging" it swells a
        // touch and stretches with speed, like a droplet.
        boolean droplet = style().glassWhileDragging;
        float stretch = droplet ? width.value : 1f;
        float grow = droplet ? Math.min(p, 1f) : 0f;
        float w = Math.min(ColorMath.lerp(restW, pressedW, grow) * stretch, maxW);
        float h = Math.min(ColorMath.lerp(restH, maxH, grow) / (float) Math.sqrt(stretch), maxH);
        float cx = Math.max(from + inset + w / 2f, Math.min(to - inset - w / 2f, x.value));
        float cy = pill.centerY();
        lens.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        float r = h / 2f * style().roundness;

        boolean dark = glass.isDark();

        // Grey resting capsule (16% black, 21% white on dark), fading into clear glass while moving.
        // Stock iOS keeps the plain grey capsule while it's pressed and dragged. Only with
        // "Glass while dragging" on does it fade into clear glass with a rim and fringes.
        boolean glassy = style().glassWhileDragging;
        float restAlpha = glassy ? 1f - Math.min(1f, p * 1.6f) : 1f;
        // Drawn by the bar, under the tab icons (see drawRestingCapsule).
        setRestingCapsule(r, dark, restAlpha);

        if (!glassy) return;
        if (p > 0.02f && canvas.isHardwareAccelerated() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !lensShaderFailed && !style().lightweight) {
            drawLens(canvas, r, p, dark);
        } else if (p > 0.02f) {
            fill.setColor(plainDrop(p, dark));
            canvas.drawRoundRect(lens, r, r, fill);
        }

        if (p > 0.02f) {
            applyLensRim(p);
            canvas.drawRoundRect(lens, r, r, rim);
        }
    }

    private final Paint dropShadow = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path dropShape = new Path();

    private final Matrix shaderMatrix = new Matrix();
    private LinearGradient lensRimShader;
    private float lensRimAlpha = -1f;

    /**
     * Sets the lit rim gradient on {@link #rim}: from the lens' top left towards 40% of its width
     * across and down to its bottom. Built once per alpha as a unit gradient along +x, then scaled,
     * rotated and moved onto that line (a similarity, so the bands stay perpendicular to it).
     */
    private void applyLensRim(float a) {
        if (lensRimShader == null || lensRimAlpha != a) {
            lensRimAlpha = a;
            lensRimShader = new LinearGradient(0f, 0f, 1f, 0f,
                    new int[]{Color.argb(Math.round(0xE0 * a), 0xFF, 0xFF, 0xFF),
                            Color.argb(Math.round(0x10 * a), 0xFF, 0xFF, 0xFF),
                            Color.argb(Math.round(0x50 * a), 0xFF, 0xFF, 0xFF)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
        }
        float dx = lens.width() * 0.4f, dy = lens.height();
        float len = Math.max(0.001f, (float) Math.hypot(dx, dy));
        shaderMatrix.setScale(len, len);
        shaderMatrix.postRotate((float) Math.toDegrees(Math.atan2(dy, dx)));
        shaderMatrix.postTranslate(lens.left, lens.top);
        lensRimShader.setLocalMatrix(shaderMatrix);
        rim.setShader(lensRimShader);
    }

    /**
     * The middle of the drop, which its spring has at {@code x}. What keeps it in the bar goes by its size at rest
     * and by {@code on}, the same place but no further out than the outer tabs: neither a drop stretched by its
     * speed nor one that glides a little past the last tab is held back.
     */
    static float dropAt(float x, float on, float w, float h, float r, float left, float right, float height, float radius,
                        float press) {
        return x + (inBar(on, w, h, r, left, right, height, radius, press) - on);
    }

    /**
     * The press {@link #inBar} goes by while the bar closes over its open tab: the tab comes along a little
     * late, and a selection held in the bar would leave its icon behind.
     */
    static float whileShutting(float press, float shut) {
        return Math.max(press, Math.min(1f, 5f * shut));
    }

    /**
     * The middle of a selection {@code w} by {@code h} with corners {@code r} that is meant to be at {@code cx}:
     * at rest no part of it is outside the bar, its rounded ends included. The more it's pressed, the freer it is.
     */
    static float inBar(float cx, float w, float h, float r, float left, float right, float height, float radius, float press) {
        if (press >= 1f) return cx;
        // With corners tighter than the bar's, it stays further from the end.
        float down = radius - Math.max(0f, (height - h) / 2f) - r, apart = Math.max(0f, radius - r);
        float room = down <= 0f ? 0f : apart - (float) Math.sqrt(Math.max(0f, apart * apart - down * down));
        float first = left + room + w / 2f, last = right - room - w / 2f;
        float held = first > last ? (left + right) / 2f : Math.max(first, Math.min(last, cx));
        return held == cx ? cx : ColorMath.lerp(held, cx, Math.max(0f, press));
    }

    /**
     * The southstar21 style selection: a flat grey pill at rest that, pressed, becomes a drop of
     * clear glass Drop size times its size (130% by default), poking out of the bar, bending
     * what's under its rim with colored fringes, and squashing as it's dragged.
     */
    private void drawDrop(Canvas canvas) {
        float p = Math.max(0f, Math.min(1f, press.value));
        float inset = style().selectionInsetDp * density * glass.currentScale();
        float restH = pill.height() - 2 * inset;
        float way = toSearch();
        float from = search == null ? pill.left : ColorMath.lerp(pill.left, searchPill.left, way);
        float to = search == null ? pill.right : ColorMath.lerp(pill.right, searchPill.right, way);
        float restW = currentRestWidth(), on = betweenTabs(x.value);
        float shut = search == null ? 0f : glass.split.shut;
        restW = Selection.narrowed(restW, inBar(on, restW, restH, Math.min(restW, restH) / 2f * style().roundness,
                from, to, pill.height(), glass.cornerRadius(), whileShutting(0f, shut)) - on, restH);
        // As in Kyant's LiquidBottomTabs: wider and flatter one way, narrower and taller
        // the other, from the drag velocity.
        float v = squash.value;
        float sx = dropScaleX.value / (1f - ColorMath.clamp(v * 0.75f, -0.2f, 0.2f));
        float sy = dropScaleY.value * (1f - ColorMath.clamp(v * 0.25f, -0.2f, 0.2f));
        float w = restW * sx;
        float h = restH * sy;
        float cx = dropAt(x.value, on, restW, restH, Math.min(restW, restH) / 2f * style().roundness,
                from, to, pill.height(), glass.cornerRadius(), whileShutting(p, shut));
        float cy = pill.centerY();
        lens.set(cx - w / 2f, cy - h / 2f, cx + w / 2f, cy + h / 2f);
        float r = Math.min(w, h) / 2f * style().roundness;
        boolean dark = glass.isDark();

        if (p > 0.02f) {
            // A soft shadow under the lifted drop.
            dropShadow.setColor(Color.argb(Math.round(0x08 * p), 0, 0, 0));
            dropShadow.setShadowLayer(8f * density, SideBar.alongX(0f, 4f * density, turn),
                    SideBar.alongY(0f, 4f * density, turn), Color.argb(Math.round(0x30 * p), 0, 0, 0));
            // Lightweight glass' drop is see-through: the shadow stays outside, or it turns the drop grey.
            boolean around = style().lightweight;
            if (around) {
                canvas.save();
                dropShape.rewind();
                dropShape.addRoundRect(lens, r, r, Path.Direction.CW);
                canvas.clipOutPath(dropShape);
            }
            canvas.drawRoundRect(lens, r, r, dropShadow);
            if (around) canvas.restore();
        }

        // At rest the selection is flat; nothing below runs until it opens.
        boolean open = p > 0.02f;
        // Fades in within a few frames of opening, then the sides stay fully 3D while it's open.
        float openAlpha = Math.min(1f, p * 3f);
        boolean shaded = canvas.isHardwareAccelerated() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && !dropShaderFailed && !style().lightweight;
        if (open && shaded) {
            // Full-strength 3D sides the whole time it's open, at the drop's current size. The
            // middle stays clear, with no magnification (see drawKyantDrop).
            drawKyantDrop(canvas, r, p, dark, (dropScaleX.value + dropScaleY.value) / 2f, openAlpha);
        } else if (open) {
            fill.setColor(plainDrop(p, dark));
            canvas.drawRoundRect(lens, r, r, fill);
        }

        // At rest: iOS Instagram's grey selection (white 21% on dark, black 16% on light),
        // fading out over the glass as it opens.
        float rest = 1f - p;
        // Drawn by the bar, under the tab icons (see drawRestingCapsule).
        setRestingCapsule(r, dark, rest > 0.001f ? rest : 0f);

        // With the shader, Kyant's highlight is drawn inside it; otherwise a lit rim stroke.
        if (!open || shaded && !dropShaderFailed) return;
        applyLensRim(openAlpha);
        canvas.drawRoundRect(lens, r, r, rim);
    }

    /** The drop without its shader. With Lightweight glass it lies over the icon, which has to stay readable. */
    private int plainDrop(float p, boolean dark) {
        return Color.argb(Math.round((dark || style().lightweight ? 0x40 : 0xB0) * p), 0xFF, 0xFF, 0xFF);
    }

    // region Resting capsule

    /**
     * The selected tab's resting capsule, as last placed by this view: drawn by the bar's glass,
     * so it sits behind the tab icons, the badges and the profile picture like on iOS, rather
     * than over them. In the bar's coordinates; {@code restFade} 0 draws nothing.
     */
    private final RectF restRect = new RectF();
    private float restRadius, restFade;
    private boolean restDark, restGlassy;
    private int restShade;
    private final RectF savedLens = new RectF();

    /** Places the resting capsule at {@link #lens} (this view's coordinates) for the bar to draw. */
    private void setRestingCapsule(float r, boolean dark, float fade) {
        float dx = bar.getLeft() - getLeft();
        float dy = bar.getTop() + bar.getTranslationY() - getTop() - getTranslationY();
        boolean glassy = style().glassyPill;
        int shade = shadeAlpha(dark, 1f);
        if (fade <= 0f && restFade <= 0f) return;
        if (restFade == fade && restRadius == r && restDark == dark && restGlassy == glassy && restShade == shade
                && restRect.left == lens.left - dx && restRect.top == lens.top - dy
                && restRect.right == lens.right - dx && restRect.bottom == lens.bottom - dy) {
            return;
        }
        restRect.set(lens.left - dx, lens.top - dy, lens.right - dx, lens.bottom - dy);
        restRadius = r;
        restFade = fade;
        restDark = dark;
        restGlassy = glassy;
        restShade = shade;
        glass.invalidateLook();
    }

    private void clearRestingCapsule() {
        if (restFade <= 0f) return;
        restFade = 0f;
        glass.invalidateLook();
    }

    /** Called by the bar's glass between its material and the tabs, in the bar's coordinates. */
    void drawRestingCapsule(Canvas canvas) {
        if (restFade <= 0f || restRect.isEmpty()) return;
        savedLens.set(lens);
        lens.set(restRect);
        int save = canvas.save();
        clipToPieces(canvas);
        try {
            if (restGlassy) {
                if (turn != 0f) {
                    // Lit from above: drawn upright, in the same place.
                    float cx = lens.centerX(), cy = lens.centerY(), w = lens.height() / 2f, h = lens.width() / 2f;
                    canvas.rotate(-turn, cx, cy);
                    lens.set(cx - w, cy - h, cx + w, cy + h);
                }
                glassyCapsule.draw(canvas, lens, restRadius, restDark, restFade, density);
            } else {
                // iOS Instagram: white 21% on dark, black 16% on light.
                int a = shadeAlpha(restDark, restFade);
                fill.setColor(restDark ? Color.argb(a, 0xFF, 0xFF, 0xFF) : Color.argb(a, 0, 0, 0));
                canvas.drawRoundRect(lens, restRadius, restRadius, fill);
            }
        } finally {
            canvas.restoreToCount(save);
            lens.set(savedLens);
        }
    }

    private android.graphics.Path pieces;

    /** On its way to Search the flat capsule goes under the gap: nothing of it lies on the page. */
    private void clipToPieces(Canvas canvas) {
        RectF beside = glass.getSearchPill();
        if (search == null || beside.isEmpty()) return;
        RectF own = glass.getPill();
        if (restRect.left >= own.left && restRect.right <= own.right
                || restRect.left >= beside.left && restRect.right <= beside.right) {
            return;
        }
        if (pieces == null) pieces = new android.graphics.Path();
        float r = glass.cornerRadius();
        pieces.rewind();
        pieces.addRoundRect(own, r, r, android.graphics.Path.Direction.CW);
        pieces.addRoundRect(beside, r, r, android.graphics.Path.Direction.CW);
        canvas.clipPath(pieces);
    }

    // endregion

    /**
     * The resting capsule's alpha: iOS Instagram's white 21% on dark or black 16% on light,
     * scaled by the Selection shade setting and by {@code fade}.
     */
    private int shadeAlpha(boolean dark, float fade) {
        float a = (dark ? 0x36 : 0x29) * style().selectionShade * fade;
        return Math.max(0, Math.min(255, Math.round(a)));
    }

    /** The customizable values for this bar right now. */
    private NavbarStyle style() {
        return styleSource.get();
    }

    private final GlassyCapsule glassyCapsule = new GlassyCapsule();

    /** Records everything up to and including the tab bar under the lens, then draws it as glass. */
    private void drawLens(Canvas canvas, float r, float p, boolean dark) {
        // iOS style: no magnification (iOS Instagram's indicator doesn't zoom like the App
        // Store's), a thin outward bend, the glass washed towards white and a red/blue split
        // of up to 5dp along the rim.
        float strength = 6f * density * p;
        float dispersion = 5f * density * p * style().edgeColors;
        if (shader == null) {
            try {
                shader = new RuntimeShader(LENS_SHADER);
                shader.setColorUniform("sdrWhite", Color.WHITE);
            } catch (RuntimeException e) {
                // As with the drop: a shader the GPU driver rejects must not take Instagram down.
                shader = null;
                lensShaderFailed = true;
                Health.report(SELECTION_GLASS, e);
                return;
            }
        }
        float bezel = Math.max(1f, Math.min(r, 16f * density));
        sig[0] = bezel;
        sig[1] = strength;
        sig[2] = dispersion;
        sig[3] = dark ? 1f : 0f;
        sig[4] = 0f;
        sig[5] = 0f;
        sig[6] = 0f;
        setGlintSig(r, dark ? 0.6f : 0.75f);
        if (!sameSig(shader)) {
            shader.setFloatUniform("light", SideBar.alongX(-0.44721f, -0.89443f, turn),
                    SideBar.alongY(-0.44721f, -0.89443f, turn));
            applyGlint(shader);
            shader.setFloatUniform("mag", 1f);
            shader.setFloatUniform("bezel", bezel);
            shader.setFloatUniform("strength", strength);
            shader.setFloatUniform("wash", dark ? 0.85f : 1f, dark ? 0.85f : 1f, dark ? 0.85f : 1f, dark ? 0.16f : 0.32f);
            shader.setFloatUniform("dispersion", dispersion);
            shader.setFloatUniform("dark", dark ? 1f : 0f);
        }
        drawThroughShader(canvas, r, dark, shader, Math.round(strength + dispersion + 4 * density),
                Math.min(1f, p * 1.4f));
    }

    /**
     * The southstar21 style drop, with Kyant0/AndroidLiquidGlass's lens, inner shadow and
     * highlight. Kyant computes them at the drop's resting size and then scales the drop up, so
     * the rim and its pull grow with the drop: {@code scale}.
     */
    private void drawKyantDrop(Canvas canvas, float r, float p, boolean dark, float scale, float alpha) {
        float ca = style().edgeColors * 2f;
        float amount = 14f * density * scale;
        if (dropShader == null) {
            try {
                dropShader = new RuntimeShader(DROP_SHADER);
                dropShader.setColorUniform("sdrWhite", Color.WHITE);
            } catch (RuntimeException e) {
                // A shader the GPU driver rejects must not take Instagram down: plain fill instead.
                dropShaderFailed = true;
                Health.report(SELECTION_GLASS, e);
                return;
            }
        }
        // As on iOS: no magnification. The drop is clear glass over what's really beneath it,
        // the page and the bar itself (see drawThroughShader).
        float band = 10f * density * scale;
        float innerRadius = (3f + 5f * p) * density * scale;
        float innerAlpha = 0.15f * alpha;
        float highlightWidth = 1.5f * density * scale;
        float highlight = 0.5f * alpha;
        sig[0] = band;
        sig[1] = amount;
        sig[2] = ca;
        sig[3] = innerRadius;
        sig[4] = innerAlpha;
        sig[5] = highlightWidth;
        sig[6] = highlight;
        setGlintSig(r, (dark ? 0.6f : 0.75f) * alpha);
        if (sameSig(dropShader)) {
            drawThroughShader(canvas, r, dark, dropShader, Math.round(amount * (1f + ca) + 4 * density), alpha);
            return;
        }
        dropShader.setFloatUniform("mag", 1f);
        dropShader.setFloatUniform("band", band);
        // Positive: the rim bends in what's just outside the drop, so where the drop sticks out
        // past the bar, the bar's edge curves into its rim with the page beyond it, in rainbow
        // fringes; over the bar, the bar itself shows through unchanged.
        dropShader.setFloatUniform("amount", amount);
        dropShader.setFloatUniform("chromaticAberration", ca);
        dropShader.setFloatUniform("darken", 0f);
        dropShader.setFloatUniform("innerRadius", innerRadius);
        dropShader.setFloatUniform("innerAlpha", innerAlpha);
        dropShader.setFloatUniform("highlightWidth", highlightWidth);
        dropShader.setFloatUniform("highlight", highlight);
        dropShader.setFloatUniform("light", SideBar.alongX(0.70710678f, 0.70710678f, turn),
                SideBar.alongY(0.70710678f, 0.70710678f, turn));
        applyGlint(dropShader);
        drawThroughShader(canvas, r, dark, dropShader, Math.round(amount * (1f + ca) + 4 * density), alpha);
    }

    /** Uniform inputs of the effect being drawn, written by the caller, and those last applied. */
    private final float[] sig = new float[15];
    private final float[] appliedSig = new float[15];
    private final float[] glintAt = new float[5];
    private RuntimeShader appliedShader;
    private boolean sigDirty = true;
    private final Outline clipOutline = new Outline();
    private int outlineW = -1, outlineH = -1;
    private float outlineRadius = -1f;
    private int appliedW = -1, appliedH = -1;
    private float appliedLensW = -1f, appliedLensH = -1f, appliedRadius = -1f;

    /**
     * Writes the tilt glint into {@link #sig}[7..14]: anchor, sigma, peak, opposite anchor. The
     * peak is 0 with the setting off, which leaves the shader's look as it was.
     */
    private void setGlintSig(float r, float peak) {
        if (!style().tiltLight || peak <= 0f) {
            for (int i = 7; i < 15; i++) sig[i] = 0f;
            sig[9] = 1f;
            return;
        }
        TiltLight.glint(lens.width() / 2f, lens.height() / 2f, r,
                style().tilt() - (float) Math.toRadians(turn), glintAt);
        sig[7] = glintAt[0];
        sig[8] = glintAt[1];
        sig[9] = glintAt[4];
        sig[10] = peak;
        sig[11] = glintAt[2];
        sig[12] = glintAt[3];
        sig[13] = 0f;
        sig[14] = 0f;
    }

    private void applyGlint(RuntimeShader s) {
        s.setFloatUniform("glint", sig[7], sig[8], sig[9], sig[10]);
        s.setFloatUniform("glintOpp", sig[11], sig[12]);
    }

    /** True when {@link #sig} and the shader match what was last applied to the scene effect. */
    private boolean sameSig(RuntimeShader effect) {
        sigDirty = effect != appliedShader || !java.util.Arrays.equals(sig, appliedSig);
        return !sigDirty;
    }

    /**
     * Records everything up to and including the tab bar around {@link #lens}, with {@code pad}
     * px to spare for samples outside it, and draws it through {@code effect} clipped to the lens.
     * Sets the {@code center}, {@code halfSize} and {@code radius} uniforms.
     */
    /** What the drop recorded, so it never draws itself (see {@link RenderLoop}). */
    private final RenderLoop.Recording loop = new RenderLoop.Recording("bar lens");

    private PageEdges edges;
    private RenderEffect sceneEffect;
    private final RectF pageArea = new RectF();

    private void drawThroughShader(Canvas canvas, float r, boolean dark, RuntimeShader effect, int pad, float alpha) {
        if (!(bar.getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) bar.getParent();
        int barIndex = parent.indexOfChild(bar);
        if (barIndex < 0) return;

        int w = Math.round(lens.width()) + 2 * pad;
        int h = Math.round(lens.height()) + 2 * pad;
        if (w <= 0 || h <= 0) return;

        if (scene == null) {
            scene = new RenderNode("LiquidGlassLensScene");
            scene.setUseCompositingLayer(true, null);
            clip = new RenderNode("LiquidGlassLensClip");
            edges = new PageEdges("LiquidGlassLensEdges");
            loop.nodes(scene, clip, edges.node());
        }

        scene.setPosition(0, 0, w, h);
        RecordingCanvas rc = scene.beginRecording(w, h);
        loop.begin();
        try {
            SideBar.drawBeside(rc, this, lens.left - pad, lens.top - pad);
            // The bar is recorded too (i <= barIndex), on purpose: the drop is opaque and sits over
            // the real tab icons and the bar's glass, so it has to refract those to show them
            // (the selected icon inside the drop, the bar's edge curving into its rim). Recording
            // only the content below would make the drop a window onto the page with the icons
            // missing. The cost is the bar's own backdrop being re-recorded under the drop. The
            // band behind the bar is drawn as it is, not recorded again (see drawRecorded).
            for (int i = 0; i <= barIndex; i++) {
                View child = parent.getChildAt(i);
                if (child.getVisibility() != VISIBLE || child.getAlpha() == 0f) continue;
                RenderLoop.recorded(child);
                if (!(child instanceof EdgeBlurView)) {
                    // Without its videos' own views, which would move their surfaces (see Siblings).
                    int before = rc.save();
                    if (child == bar) SideBar.turnFor(rc, child);
                    else if (turn != 0f) SideBar.clipTo(rc, child);
                    Siblings.draw(rc, child, true);
                    rc.restoreToCount(before);
                    continue;
                }
                int save = rc.save();
                rc.translate(child.getLeft() + child.getTranslationX(), child.getTop() + child.getTranslationY());
                ((EdgeBlurView) child).drawRecorded(rc);
                rc.restoreToCount(save);
            }
            // Videos under the bar are holes in the recording: fill them, then the base.
            SurfaceSnapshots snapshots = glass.snapshots();
            // Uncopied videos are left open so the live video shows through the drop, as in the
            // bar's own glass; without snapshots, a plain base.
            if (snapshots != null) {
                snapshots.draw(rc);
                snapshots.drawBase(rc, dark ? Color.BLACK : Color.WHITE);
            } else {
                rc.drawColor(dark ? Color.BLACK : Color.WHITE, android.graphics.PorterDuff.Mode.DST_OVER);
            }
        } finally {
            loop.end();
            scene.endRecording();
        }
        // Inside a view it recorded, the drop would draw itself until the renderer crashes.
        if (!loop.drawIn(this)) return;

        // A RenderEffect only picks up changed uniforms when recreated, so do that only when an
        // input moved since the last frame; a static drop keeps its effect.
        if (sigDirty || w != appliedW || h != appliedH || lens.width() != appliedLensW
                || lens.height() != appliedLensH || r != appliedRadius) {
            effect.setFloatUniform("center", w / 2f, h / 2f);
            effect.setFloatUniform("halfSize", lens.width() / 2f, lens.height() / 2f);
            effect.setFloatUniform("radius", r);
            sceneEffect = RenderEffect.createRuntimeShaderEffect(effect, "content");
            appliedShader = effect;
            System.arraycopy(sig, 0, appliedSig, 0, sig.length);
            appliedW = w;
            appliedH = h;
            appliedLensW = lens.width();
            appliedLensH = lens.height();
            appliedRadius = r;
            sigDirty = false;
        }
        PageEdges.page(this, lens.left - pad, lens.top - pad, pageArea);
        RenderNode page = edges.around(scene, w, h, pageArea, 0f);
        if (page != scene) scene.setRenderEffect(null);
        page.setRenderEffect(sceneEffect);

        int lw = Math.round(lens.width());
        int lh = Math.round(lens.height());
        clip.setPosition(0, 0, lw, lh);
        if (lw != outlineW || lh != outlineH || r != outlineRadius) {
            outlineW = lw;
            outlineH = lh;
            outlineRadius = r;
            clipOutline.setRoundRect(0, 0, lw, lh, r);
            clip.setOutline(clipOutline);
            clip.setClipToOutline(true);
        }
        clip.setAlpha(alpha);
        RecordingCanvas cc = clip.beginRecording();
        try {
            cc.translate(-pad, -pad);
            cc.drawRenderNode(page);
        } finally {
            clip.endRecording();
        }

        int save = canvas.save();
        canvas.translate(lens.left, lens.top);
        canvas.drawRenderNode(clip);
        canvas.restoreToCount(save);
    }

    // endregion
}
