package app.southstar21.extension.instagram.liquidglass;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Consumer;

import app.southstar21.extension.instagram.preview.Demo;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.shared.settings.SystemColors;
import app.southstar21.extension.shared.settings.Tr;

/**
 * What Hide status bar does: a phone whose feed scrolls down and back up, with the clock and the icons
 * at its top going away and coming back, or staying. The page is a live stage with the user's own bar,
 * which does what it does while scrolling.
 */
@SuppressLint("ViewConstructor")
final class StatusBarStage extends FrameLayout implements Demo {
    private static final int HEIGHT_DP = 296;
    /** The feed goes down, rests, comes back up and rests at the top. */
    private static final long DOWN = 900, RESTS = 2300, UP = 4100, TOP = 5500, LOOP = 6300;
    private static final long SLIDE_MS = 260;
    private static final float PHONE_W_DP = 236f, PHONE_H_DP = 272f, EDGE_DP = 5f, CORNER_DP = 30f;
    /** How wide the page on it is, how far it scrolls, and the room at its top for the status bar. */
    private static final int PAGE_DP = 300;
    private static final float SCROLL_DP = 420f, STATUS_DP = 24f;

    private final float density;
    private final boolean dark;
    private final NavbarPreview page;
    private final View box;
    private boolean on = true;
    private boolean down;
    /** How far the status bar is gone, 0 to 1. */
    private float gone;
    private long start = SystemClock.uptimeMillis(), lastFrame;
    private Consumer<Boolean> onToggled;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint words = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final Path screen = new Path(), wifi = new Path();
    private LinearGradient ground;
    private int groundH;

    StatusBarStage(Activity activity) {
        super(activity);
        density = getResources().getDisplayMetrics().density;
        Map<String, Integer> values = new HashMap<>();
        values.put(LiquidGlassNavBarPatch.HAPTICS.key, 0);
        NavbarStyle style = NavbarStyle.withOverrides(values);
        page = NavbarPreview.home(activity, () -> style);
        page.feedSpeed(0f);
        dark = page.dark;
        box = PhoneFrame.scaled(activity, page, page.dp(PAGE_DP));
        addView(box, new LayoutParams(px(PHONE_W_DP - 2 * EDGE_DP), px(PHONE_H_DP - 2 * EDGE_DP)));
        words.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        paint.setStrokeCap(Paint.Cap.ROUND);
        setLayoutDirection(LAYOUT_DIRECTION_LTR);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        describe();
    }

    private void describe() {
        setContentDescription(Tr.t(LiquidGlassNavBarPatch.HIDE_STATUS_BAR.title) + "  " + Tr.t(on ? "On" : "Off"));
    }

    @Override
    public int heightDp() {
        return HEIGHT_DP;
    }

    @Override
    public void force(BooleanSetting changed, boolean value) {
        if (changed != LiquidGlassNavBarPatch.HIDE_STATUS_BAR || on == value) return;
        on = value;
        describe();
        // From the top again, unless the feed is on its way down or there: it shows right away then.
        if (clock() >= UP) start = SystemClock.uptimeMillis() - DOWN + 250;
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
        force(LiquidGlassNavBarPatch.HIDE_STATUS_BAR, !on);
        if (onToggled != null) onToggled.accept(on);
        return super.performClick();
    }

    private long clock() {
        return (SystemClock.uptimeMillis() - start) % LOOP;
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);
        int left = Math.round((r - l - box.getMeasuredWidth()) / 2f), top = Math.round((b - t - box.getMeasuredHeight()) / 2f);
        box.layout(left, top, left + box.getMeasuredWidth(), top + box.getMeasuredHeight());
        rect.set(left, top, left + box.getMeasuredWidth(), top + box.getMeasuredHeight());
        float radius = (CORNER_DP - EDGE_DP) * density;
        screen.rewind();
        screen.addRoundRect(rect, radius, radius, Path.Direction.CW);
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        boolean animated = ValueAnimator.areAnimatorsEnabled();
        long now = SystemClock.uptimeMillis(), t = animated ? clock() : RESTS;
        float at = t < DOWN ? 0f : t < RESTS ? WideStage.ease((t - DOWN) / (float) (RESTS - DOWN))
                : t < UP ? 1f : t < TOP ? 1f - WideStage.ease((t - UP) / (float) (TOP - UP)) : 0f;
        page.feed.scroll = at * SCROLL_DP * page.density;
        boolean scrolled = t >= DOWN + 150 && t < UP + 150;
        if (scrolled != down) {
            down = scrolled;
            page.controller.lens().onContentScroll(scrolled ? -1f : 1f);
        }
        float to = on && scrolled ? 1f : 0f, step = lastFrame == 0 || !animated ? 1f : (now - lastFrame) / (float) SLIDE_MS;
        gone = to > gone ? Math.min(to, gone + step) : Math.max(to, gone - step);
        lastFrame = now;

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

        float edge = EDGE_DP * density, band = 1.5f * density, corner = CORNER_DP * density;
        rect.set(box.getLeft() - edge, box.getTop() - edge, box.getRight() + edge, box.getBottom() + edge);
        paint.setColor(dark ? 0xFF6A6A70 : 0xFFA9A9B0);
        canvas.drawRoundRect(rect, corner, corner, paint);
        rect.inset(band, band);
        paint.setColor(0xFF050506);
        canvas.drawRoundRect(rect, corner - band, corner - band, paint);

        canvas.save();
        canvas.clipPath(screen);
        drawChild(canvas, box, getDrawingTime());
        canvas.translate(box.getLeft(), box.getTop());
        float scale = box.getWidth() / (float) PAGE_DP;
        canvas.scale(scale, scale);
        drawStatus(canvas, WideStage.ease(gone));
        canvas.restore();

        if (isShown() && animated || gone != to) postInvalidateOnAnimation();
    }

    /** The clock, the signal and the battery, in the page's dp: sliding up and out as they go. */
    private void drawStatus(Canvas c, float away) {
        if (away >= 1f) return;
        int ink = dark ? Color.WHITE : SystemColors.INK_ON_LIGHT;
        int alpha = Math.round(255 * (1f - away));
        float y = STATUS_DP * (0.62f - away), right = PAGE_DP - 22f;
        words.setColor(ink);
        words.setAlpha(alpha);
        words.setTextSize(13f);
        c.drawText("9:41", 22f, y + 4.5f, words);

        paint.setColor(ink);
        paint.setAlpha(alpha);
        // The battery, with its cap.
        rect.set(right - 21f, y - 4.8f, right - 2f, y + 4.8f);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.2f);
        c.drawRoundRect(rect, 3f, 3f, paint);
        paint.setStyle(Paint.Style.FILL);
        rect.inset(2f, 2f);
        rect.right -= 4f;
        c.drawRoundRect(rect, 1.4f, 1.4f, paint);
        rect.set(right - 0.9f, y - 1.8f, right + 0.6f, y + 1.8f);
        c.drawRoundRect(rect, 0.7f, 0.7f, paint);
        // Wi-Fi.
        float wx = right - 33f, foot = y + 4.6f;
        wifi.rewind();
        wifi.moveTo(wx, foot);
        rect.set(wx - 12f, foot - 12f, wx + 12f, foot + 12f);
        wifi.arcTo(rect, 225f, 90f);
        wifi.close();
        c.save();
        c.scale(0.86f, 0.86f, wx, foot);
        c.drawPath(wifi, paint);
        c.restore();
        // The signal.
        for (int i = 0; i < 4; i++) {
            float x = right - 60f + i * 4.2f, tall = 3.4f + i * 2.1f;
            rect.set(x, foot - tall, x + 2.8f, foot);
            c.drawRoundRect(rect, 0.9f, 0.9f, paint);
        }
        paint.setAlpha(255);
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }
}
