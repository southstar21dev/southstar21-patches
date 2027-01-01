package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Rect;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.TextView;

import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.HeroView;
import app.southstar21.extension.shared.settings.Motion;
import app.southstar21.extension.shared.settings.Tr;

/**
 * A moving picture of a switch for its "?" sheet ({@link Setting#preview}): what the app is like with it
 * off, then on, over and over, with the one it shows in words under it. It moves only while it can be
 * seen, and stands still, on, while the phone's animations are off.
 */
@SuppressLint("ViewConstructor")
public abstract class OptionDemo extends FrameLayout {
    /** A good height for one, in dp. */
    public static final int HEIGHT_DP = 300;
    /** Under the picture, for the words. */
    private static final int WORDS_DP = 40;

    protected final float density;
    protected final boolean dark;
    private final TextView words;
    /** The time it has moved for, ms: it goes on from where it stopped. */
    private long clock, last;
    private Boolean said;
    private boolean posted, ready;
    /** A picture that stands still is shown a few times over: a bar in it finds its place with its first frames. */
    private static final int STILL_FRAMES = 12;
    private int still;

    protected OptionDemo(Context context, boolean dark) {
        super(context);
        this.dark = dark;
        density = getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        words = Fluid.text(context, "", 14, 0xFFFFFFFF, Fluid.MEDIUM);
        words.setGravity(Gravity.CENTER);
        words.setIncludeFontPadding(false);
        words.setBackground(Fluid.pill(0xE6000000));
        words.setPadding(dp(16), dp(7), dp(16), dp(7));
        addView(words, new LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL));
    }

    /** Puts the picture above the words. The last thing a subclass's constructor does. */
    protected final void picture(View view) {
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        lp.bottomMargin = dp(WORDS_DP);
        addView(view, 0, lp);
        ready = true;
    }

    /** How long it shows the switch off, and then on, in ms. Both start and end alike. */
    protected abstract long length();

    /** What is said under it: a choice has its two options there. */
    protected String word(boolean on) {
        return Tr.t(on ? "On" : "Off");
    }

    /** The moment that tells the most, for a picture that stands still. */
    protected abstract long still();

    /**
     * Before a frame: the picture {@code at} ms after the switch was turned {@code on} or off.
     *
     * @param first the first time round, when nothing was turned yet
     */
    protected abstract void show(long at, boolean on, boolean first);

    private void step() {
        if (!ready || getWidth() == 0) return;
        boolean moves = HeroView.lively();
        long now = SystemClock.uptimeMillis();
        // A slow frame holds the picture up rather than making it jump.
        if (moves && last != 0) clock += Math.min(50, now - last);
        last = now;
        long length = length();
        boolean on = !moves || clock / length % 2 == 1;
        say(on);
        show(moves ? clock % length : still(), on, moves && clock < length);
    }

    private void say(boolean on) {
        if (said != null && said == on) return;
        boolean pop = said != null && HeroView.lively();
        said = on;
        words.setText(word(on));
        if (!pop) return;
        words.setScaleX(0.9f);
        words.setScaleY(0.9f);
        words.animate().scaleX(1f).scaleY(1f).setDuration(Motion.BASE).setInterpolator(Motion.SPRING).start();
    }

    // region Frames

    private final Choreographer.FrameCallback frame = nanos -> {
        posted = false;
        if (!isAttachedToWindow() || !seen()) {
            last = 0;
            return;
        }
        step();
        if (HeroView.lively() || still++ < STILL_FRAMES) post();
    };

    private void post() {
        if (posted) return;
        posted = true;
        Choreographer.getInstance().postFrameCallback(frame);
    }

    private final Rect part = new Rect();

    private boolean seen() {
        return getWindowVisibility() == VISIBLE && isShown() && getGlobalVisibleRect(part);
    }

    /** With each frame its window draws: goes on once it can be seen again. */
    private final ViewTreeObserver.OnPreDrawListener wake = () -> {
        if (!posted && (HeroView.lively() || still < STILL_FRAMES) && seen()) post();
        return true;
    };

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        still = 0;
        post();
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        getViewTreeObserver().addOnPreDrawListener(wake);
        post();
    }

    @Override
    protected void onDetachedFromWindow() {
        getViewTreeObserver().removeOnPreDrawListener(wake);
        Choreographer.getInstance().removeFrameCallback(frame);
        posted = false;
        last = 0;
        super.onDetachedFromWindow();
    }

    // endregion

    /** Nothing in it is for tapping. */
    @Override
    public boolean onInterceptTouchEvent(MotionEvent event) {
        return true;
    }

    protected final int dp(float value) {
        return Dims.dp(density, value);
    }

    /** How far something is that moves for {@code length} ms from {@code start} on, 0 to 1. */
    protected static float part(long at, long start, long length) {
        return Math.max(0f, Math.min(1f, (at - start) / (float) length));
    }
}
