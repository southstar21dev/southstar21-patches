package app.southstar21.extension.instagram.liquidglass;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Camera;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import app.southstar21.extension.instagram.preview.Demo;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.shared.settings.SystemColors;
import app.southstar21.extension.shared.settings.Tr;

/**
 * What a wide screen setting does, on a phone that opens like a book: the bar on its cover screen,
 * then the open screen as the switch has it. Both screens are live stages with the user's own bar.
 */
@SuppressLint("ViewConstructor")
final class WideStage extends FrameLayout implements Demo {
    static final int HEIGHT_DP = 296;
    /** Closed for a moment, opening, open for a while, closing. */
    private static final long OPENS = 1100, OPEN = 2050, CLOSES = 6300, CLOSED = 7150, LOOP = 7700;
    private static final long FADE_MS = 300;
    /** How wide the screens are to the pages on them, in dp. */
    private static final int INNER_DP = 600, COVER_DP = 320;
    private static final float PHONE_DP = 258f, HALF_DP = 118f, EDGE_DP = 4f, CORNER_DP = 13f, HINGE_DP = 5f;

    private final BooleanSetting setting;
    private final float density;
    private final boolean dark;
    private final NavbarPreview cover, inner;
    private final View coverBox, innerBox;
    private final Map<String, Integer> values = new HashMap<>();
    private NavbarStyle style;
    private boolean on = true;
    private boolean moving = true;
    private long start = SystemClock.uptimeMillis();
    private long switched;
    private Consumer<Boolean> onToggled;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path body = new Path(), bezel = new Path();
    private final Camera camera = new Camera();
    private final Matrix leaf = new Matrix();
    private final LinearGradient crease;
    private LinearGradient ground;
    private int groundH;

    WideStage(Activity activity, BooleanSetting setting) {
        super(activity);
        this.setting = setting;
        density = getResources().getDisplayMetrics().density;
        // The Expressive bars never stand at the side: that switch shows on the bar that can.
        if (setting == LiquidGlassNavBarPatch.AT_SIDE) values.put(LiquidGlassNavBarPatch.EXPRESSIVE.key, 0);
        values.put(LiquidGlassNavBarPatch.HAPTICS.key, 0);
        restyle();

        Map<String, Integer> folded = new HashMap<>(values);
        folded.put(LiquidGlassNavBarPatch.AT_SIDE.key, 0);
        NavbarStyle foldedStyle = NavbarStyle.withOverrides(folded);
        cover = NavbarPreview.home(activity, () -> foldedStyle);
        cover.still();
        // A photo behind the bar.
        cover.feed.scroll = 250f * density;
        inner = NavbarPreview.home(activity, () -> style);
        inner.still();
        dark = inner.dark;

        int edge = px(EDGE_DP), h = px(PHONE_DP) - 2 * edge;
        coverBox = PhoneFrame.scaled(activity, cover, inner.dp(COVER_DP));
        innerBox = PhoneFrame.scaled(activity, inner, inner.dp(INNER_DP));
        addView(innerBox, new LayoutParams(2 * (px(HALF_DP) - edge), h));
        addView(coverBox, new LayoutParams(px(HALF_DP) - 2 * edge, h));
        crease = new LinearGradient(-9f * density, 0f, 9f * density, 0f,
                new int[]{0, dark ? 0x40000000 : 0x14000000, dark ? 0x12FFFFFF : 0x30FFFFFF, 0},
                new float[]{0f, 0.48f, 0.54f, 1f}, Shader.TileMode.CLAMP);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        arrange();
    }

    /** The open screen as the switch has it. */
    private void arrange() {
        boolean bar = setting != LiquidGlassNavBarPatch.ON_WIDE || on;
        inner.wide(bar);
        restyle();
        setContentDescription(Tr.t(setting.title) + "  " + Tr.t(on ? "On" : "Off"));
    }

    private void restyle() {
        values.put(LiquidGlassNavBarPatch.AT_SIDE.key, setting == LiquidGlassNavBarPatch.AT_SIDE && on ? 1 : 0);
        style = NavbarStyle.withOverrides(new HashMap<>(values));
    }

    @Override
    public int heightDp() {
        return HEIGHT_DP;
    }

    @Override
    public void force(BooleanSetting changed, boolean value) {
        if (changed != setting || on == value) return;
        on = value;
        arrange();
        // Straight to what it changes: the phone stays open, or opens at once.
        long t = clock();
        long now = SystemClock.uptimeMillis();
        if (t < OPENS || t >= CLOSED) start = now - OPENS;
        else if (t >= OPEN) start = now - OPEN;
        switched = now;
        if (!moving) inner.feed.invalidate();
        invalidate();
    }

    @Override
    public void setOnToggled(Consumer<Boolean> listener) {
        onToggled = listener;
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (event.getActionMasked() == MotionEvent.ACTION_UP) performClick();
        return true;
    }

    @Override
    public boolean performClick() {
        force(setting, !on);
        if (onToggled != null) onToggled.accept(on);
        return super.performClick();
    }

    private long clock() {
        return (SystemClock.uptimeMillis() - start) % LOOP;
    }

    /** How far the phone is open, 0 to 1. */
    private float opened() {
        if (!ValueAnimator.areAnimatorsEnabled()) return 1f;
        long t = clock();
        if (t < OPENS || t >= CLOSED) return 0f;
        if (t < OPEN) return ease((t - OPENS) / (float) (OPEN - OPENS));
        return t < CLOSES ? 1f : 1f - ease((t - CLOSES) / (float) (CLOSED - CLOSES));
    }

    /** Leaves gently and settles slowly. */
    static float ease(float f) {
        f = Math.max(0f, Math.min(1f, f));
        float in = f * f * (3f - 2f * f);
        float out = 1f - (1f - f) * (1f - f) * (1f - f);
        return in + (out - in) * f;
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        float p = opened();
        // The pages stand still while the phone turns, and move on once it's open.
        if (moving != p < 1f) {
            moving = p < 1f;
            if (moving) inner.still();
            else inner.unstill();
            inner.feedSpeed(moving ? 0f : 0.45f);
        }
        inner.sitBeside();

        int h = getHeight();
        if (ground == null || groundH != h) {
            groundH = h;
            ground = new LinearGradient(0, 0, 0, h, dark ? 0xFF2A2A30 : 0xFFE9ECF4, dark ? 0xFF17171A : 0xFFD9DEEA,
                    Shader.TileMode.CLAMP);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(Color.BLACK);
        paint.setShader(ground);
        canvas.drawRect(0, 0, getWidth(), h, paint);
        paint.setShader(null);

        long time = getDrawingTime();
        float half = px(HALF_DP), top = Math.round((h - px(PHONE_DP)) / 2f);
        float hinge = Math.round(getWidth() / 2f - half / 2f * (1f - p));
        long since = SystemClock.uptimeMillis() - switched;
        float fade = switched == 0 ? 1f : Math.max(0f, Math.min(1f, (since - 70) / (float) (FADE_MS - 70)));

        // Under half way: the cover screen still faces out.
        boolean outside = p < 0.5f;
        // The half that lies still.
        canvas.save();
        canvas.translate(hinge, top);
        if (p > 0f) drawInner(canvas, time, false, outside, fade, 0.45f * (1f - p));
        canvas.restore();

        // The half that turns: the cover screen on its outside, the rest of the open screen inside.
        float angle = outside ? -180f * p : 180f * (1f - p);
        camera.save();
        camera.setLocation(0f, 0f, -26f * density);
        camera.rotateY(angle);
        camera.getMatrix(leaf);
        camera.restore();
        leaf.preTranslate(0f, -px(PHONE_DP) / 2f);
        leaf.postTranslate(0f, px(PHONE_DP) / 2f);
        canvas.save();
        canvas.translate(hinge, top);
        canvas.concat(leaf);
        float shade = 0.5f * (float) Math.sin(Math.PI * p);
        if (outside) drawCover(canvas, time, shade);
        else drawInner(canvas, time, true, false, fade, shade);
        canvas.restore();

        if (isShown() && ValueAnimator.areAnimatorsEnabled()) postInvalidateOnAnimation();
        else if (fade < 1f) postInvalidateOnAnimation();
    }

    /** One half of the open phone, its hinge at x 0; {@code turning} while the cover still covers it. */
    private void drawInner(Canvas canvas, long time, boolean left, boolean turning, float fade, float shade) {
        float half = px(HALF_DP), tall = px(PHONE_DP), edge = px(EDGE_DP);
        drawBody(canvas, left ? -half : 0f, left ? 0f : half, turning);
        canvas.save();
        canvas.clipRect(left ? -half : 0f, 0f, left ? 0f : half, tall);
        canvas.translate(-(half - edge), edge);
        rect.set(0f, 0f, innerBox.getWidth(), innerBox.getHeight());
        paint.setColor(dark ? Color.BLACK : Color.WHITE);
        canvas.drawRoundRect(rect, CORNER_DP * density - edge, CORNER_DP * density - edge, paint);
        if (innerBox.getAlpha() != fade) innerBox.setAlpha(fade);
        drawChild(canvas, innerBox, time);
        canvas.restore();
        // The crease, hardly there.
        float w = 9f * density;
        paint.setColor(Color.BLACK);
        paint.setShader(crease);
        canvas.drawRect(left ? -w : 0f, edge, left ? 0f : w, tall - edge, paint);
        paint.setShader(null);
        shade(canvas, shade);
    }

    /** The closed phone's front, its hinge at x 0. */
    private void drawCover(Canvas canvas, long time, float shade) {
        float half = px(HALF_DP), edge = px(EDGE_DP);
        drawBody(canvas, 0f, half, true);
        canvas.save();
        canvas.translate(edge, edge);
        drawChild(canvas, coverBox, time);
        canvas.restore();
        float camera = 2.6f * density;
        paint.setColor(Color.BLACK);
        canvas.drawCircle(half / 2f, edge + 6.5f * density, camera, paint);
        shade(canvas, shade);
    }

    /** The frame and the black edge around the screen, round where it isn't the hinge. */
    private void drawBody(Canvas canvas, float left, float right, boolean closed) {
        boolean roundLeft = left < 0f, roundRight = right > 0f;
        float band = 1.5f * density, r = CORNER_DP * density, small = HINGE_DP * density;
        rect.set(left, 0f, right, px(PHONE_DP));
        round(body, rect, roundLeft ? r : closed ? small : 0f, roundRight ? r : 0f);
        paint.setColor(dark ? 0xFF6A6A70 : 0xFFA9A9B0);
        canvas.drawPath(body, paint);
        rect.inset(0f, band);
        rect.left += left < 0f || closed ? band : 0f;
        rect.right -= right > 0f ? band : 0f;
        round(bezel, rect, roundLeft ? r - band : closed ? small - band : 0f, roundRight ? r - band : 0f);
        paint.setColor(0xFF050506);
        canvas.drawPath(bezel, paint);
    }

    private static void round(Path path, RectF r, float left, float right) {
        path.rewind();
        path.addRoundRect(r, new float[]{left, left, right, right, right, right, left, left}, Path.Direction.CW);
    }

    /** A half turned away from the light. */
    private void shade(Canvas canvas, float amount) {
        if (amount <= 0.004f) return;
        paint.setColor(Color.BLACK);
        paint.setAlpha(Math.round(255 * amount));
        canvas.drawPath(body, paint);
        paint.setAlpha(255);
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    /** Instagram's own tabs at the side of a wide screen, over the page's left. */
    static final class Rail extends View {
        static final int WIDTH_DP = 84;
        private final NavbarPreview stage;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF rect = new RectF();
        private final LinearGradient avatar = new LinearGradient(4f, 4f, 20f, 20f, 0xFFFFB86C, 0xFFFF5E8A,
                Shader.TileMode.CLAMP);

        Rail(NavbarPreview stage) {
            super(stage.getContext());
            this.stage = stage;
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float d = stage.density, w = getWidth(), h = getHeight();
            paint.setStyle(Paint.Style.FILL);
            // Not drawColor: nothing here keeps it to this view.
            paint.setColor(stage.dark ? Color.BLACK : Color.WHITE);
            canvas.drawRect(0f, 0f, w, h, paint);
            paint.setColor(stage.dark ? 0xFF2A2A2C : 0xFFE4E4E8);
            canvas.drawRect(w - d, 0f, w, h, paint);
            int n = stage.bar.getChildCount();
            float step = 78f * d, size = 30f * d, y = h / 2f - (n - 1) / 2f * step;
            for (int i = 0; i < n; i++, y += step) {
                View icon = ((ViewGroup) stage.bar.getChildAt(i)).getChildAt(0);
                int type = ((ExpressiveBar.Icon) icon).tab();
                canvas.save();
                canvas.translate((w - size) / 2f, y - size / 2f);
                canvas.scale(size / 24f, size / 24f);
                paint.setColor(stage.dark ? Color.WHITE : SystemColors.INK_ON_LIGHT);
                paint.setStrokeWidth(2f);
                paint.setStyle(i == 0 ? Paint.Style.FILL_AND_STROKE : Paint.Style.STROKE);
                path.reset();
                if (type < ExpressivePainter.PROFILE) {
                    TabGlyphs.draw(canvas, paint, path, rect, type, i == 0);
                } else {
                    paint.setStyle(Paint.Style.FILL);
                    paint.setShader(avatar);
                    canvas.drawCircle(12f, 12f, 10f, paint);
                    paint.setShader(null);
                }
                canvas.restore();
            }
        }
    }
}
