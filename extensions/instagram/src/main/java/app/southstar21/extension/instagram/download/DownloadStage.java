package app.southstar21.extension.instagram.download;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.view.accessibility.AccessibilityManager;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.window.OnBackInvokedCallback;
import android.window.OnBackInvokedDispatcher;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.instagram.Health;
import app.southstar21.extension.instagram.liquidglass.FloatingGlass;
import app.southstar21.extension.instagram.menu.MenuColors;
import app.southstar21.extension.instagram.settings.MenuLanguage;
import app.southstar21.extension.shared.settings.ColorMath;
import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.HeroView;
import app.southstar21.extension.shared.settings.Tr;

/**
 * The download sheet and everything it turns into. A drop falls out of a post's Download button and
 * becomes the sheet; saving, its button becomes a ring; done, the sheet draws in to a small banner over
 * the navigation bar and melts back into the button. Closed early, the ring goes on in the button and
 * the banner comes out of it.
 * <p>
 * It's one shape from the first tap to the last, so it's one view over the whole window and not a window
 * of its own like the menu's sheets. Touches beside it go on to Instagram while only the banner shows.
 * Sizes and places in here are in dp.
 */
@SuppressLint("ViewConstructor")
final class DownloadStage extends FrameLayout implements Job.Listener, SheetBody.Host {
    private static final String TAG = "southstar21/Download";
    private static final Health.Feature SHEET = Health.feature("Download button", "The sheet");

    /** Half of what the arrow needs around it, and half the drop where it comes out of the button and goes back in. */
    private static final int BUTTON = 20, DROP = 8;
    private static final int GAP = 8, RADIUS = 32, WIDEST = 420;
    private static final int BANNER_HEIGHT = 56, BANNER_WIDTH = 280, BANNER_LIFT = 16;
    private static final int SHOWN_MS = 3400, SHOWN_FAILED_MS = 8000;
    /** Between two photos on their way into the ring, and from one leaving to its check mark. */
    private static final int FLIGHT_GAP_MS = 190, FLIGHT_MS = 330;
    /** Over the mascot, under the note after a crash. */
    private static final int ELEVATION = 8, CARD_ELEVATION = 12;
    private static final float ARROW_LINE = 2f;

    private enum Phase { OPEN, SAVING, FAILED, DONE, CLOSED }

    private enum Banner { NONE, SAVED, FAILED }

    /** The ones on screen: a second post can be saved while the first still loads. */
    private static final List<DownloadStage> live = new ArrayList<>();

    private final Activity activity;
    private final Job job;
    private final Fluid.Palette palette;
    private final float density;
    private final int buttonColor;
    private final Springs springs = new Springs(!HeroView.lively());
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF shape = new RectF(), arc = new RectF();
    private final int[] at = new int[2], own = new int[2];

    /** The shape's edges, and how far it was pulled. */
    private final Springs.Spring left = springs.add(0f), right = springs.add(0f), top = springs.add(0f),
            bottom = springs.add(0f), pulled = springs.add(0f);
    /** On its way back it's a drop: its middle, half its size, and how much of it is left to see. */
    private final Springs.Spring midX = springs.add(0f), midY = springs.add(0f), halfW = springs.add(0f),
            halfH = springs.add(0f), solid = springs.add(0f);
    /** The dark behind it, what's in the sheet, and what's in the banner. */
    private final Springs.Spring dim = springs.add(0f), inside = springs.add(0f), inBanner = springs.add(0f);
    /** The arrow: where, how large, turned into a check mark, and a bounce. */
    private final Springs.Spring glyphX = springs.add(0f), glyphY = springs.add(0f), glyphSize = springs.add(1f),
            checked = springs.add(0f), bounce = springs.add(1f);
    /** The ring around it: there or not, how large, and how full. */
    private final Springs.Spring ring = springs.add(0f), ringSize = springs.add(0.58f), full = springs.add(0f);

    private final Card card;
    /** The shape's glass with the style Liquid Glass, else null and it's the palette's card. */
    private final FloatingGlass glass;
    private SheetBody body;
    private BannerView banner;
    /** The button in the post. Null once Instagram took it away. */
    private View button;
    private float buttonAlpha = 1f;
    private Mark mark;
    /** The button's own icon; null where it can't be copied: then an arrow like it is drawn. */
    private ButtonIcon icon;
    private Object back;

    private Phase phase = Phase.OPEN;
    private Banner shown = Banner.NONE;
    private boolean open, circle, sharing;
    /** The arrow is on its own way back, not kept inside the shape. */
    private boolean free;
    /** The arrow is back in the post: it's drawn there from here on, and scrolls with it. */
    private boolean inPost;
    /** The shape is a drop on its way back, and it has reached the button. */
    private boolean homing, landed, drawnInPost;
    /** The drop is on its way out, or there's something to see of it. */
    private boolean shapeShown;
    private boolean ended;
    /** The window's size, the sheet's and the banner's places. */
    private float width, height, sheetLeft, sheetRight, sheetTop, sheetBottom, bannerWidth = BANNER_WIDTH, bannerTop;
    /** The middle of the button, or of a place under the screen when it's not on screen. */
    private float homeX, homeY;
    private boolean home;
    /** It's on its way to that place under the screen: a button that comes back doesn't call it off. */
    private boolean below;
    /** Counts the steps of what's going on: a newer one ends the older. */
    private int run;
    private long nextFlight;
    private boolean ticking;
    private long lastFrame;
    private float seconds, bob;

    // region Coming and going

    /** Shows {@code job} for a tap on {@code button}, or saves at once when {@code quick}. */
    static void show(Activity activity, View button, int color, Job job, boolean quick) {
        ViewGroup decor = (ViewGroup) activity.getWindow().getDecorView();
        MenuLanguage.apply(activity);
        MenuColors.apply(activity, (activity.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES);
        DownloadStage stage = new DownloadStage(activity, button, color, job);
        for (DownloadStage other : new ArrayList<>(live)) other.stepAside();
        live.add(stage);
        decor.addView(stage, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        stage.begin(decor.getWidth(), decor.getHeight(), quick);
    }

    /** A tap on the button of a post that's still being saved or just was. @return whether it is one */
    static boolean again(String id) {
        for (DownloadStage s : new ArrayList<>(live)) {
            if (!s.job.id.equals(id)) continue;
            if (s.phase == Phase.CLOSED) {
                // Still on its way back: a new one begins.
                s.end();
                return false;
            }
            if (!s.open && s.phase == Phase.SAVING && s.shown == Banner.NONE) s.reopen();
            return true;
        }
        return false;
    }

    private DownloadStage(Activity activity, View button, int color, Job job) {
        super(activity);
        this.activity = activity;
        this.job = job;
        this.button = button;
        buttonColor = color;
        density = Dims.density(activity);
        palette = Fluid.Palette.of(activity);
        Dims.inMenuDirection(this);
        setClipChildren(false);
        setWillNotDraw(false);
        setOutlineProvider(null);
        setElevation(ELEVATION * density);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        card = new Card(activity);
        glass = FloatingGlass.wanted(activity)
                ? new FloatingGlass(card, this, density, palette.dark, palette.card) : null;
        addView(card, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    private void begin(int w, int h, boolean quick) {
        measureWindow(w, h);
        if (glass != null) glass.follow(activity.findViewById(android.R.id.content));
        findHome();
        glyphX.snap(homeX);
        glyphY.snap(homeY);
        shapeAt(homeX, homeY);
        if (button != null) {
            buttonAlpha = button.getAlpha();
            icon = ButtonIcon.of(button);
            mark = new Mark();
            mark.attach();
        }
        if (quick) {
            save();
            return;
        }
        // Its sheet was lost while it was saving: it opens where that is now.
        if (Job.running(job.id) == job) save();
        reopen();
    }

    private void measureWindow(int w, int h) {
        width = w / density;
        height = h / density;
        WindowInsets insets = activity.getWindow().getDecorView().getRootWindowInsets();
        float under = insets == null ? 0f : insets.getStableInsetBottom() / density;
        float above = insets == null ? 24f : insets.getStableInsetTop() / density;
        // The gesture handle lies over the sheet's edge. Three buttons need their own room.
        sheetBottom = height - (under > 32f ? under + GAP : GAP);
        float wide = Math.min(width - 2 * GAP, WIDEST);
        sheetLeft = (width - wide) / 2f;
        sheetRight = sheetLeft + wide;
        sheetTop = above + 12f;
    }

    /** Without the view, saving goes on and says so itself. */
    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        restore();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        // Turned or folded: the sheet was made for the other size. What's being saved goes on.
        if (oldw > 0 && (Math.abs(w - oldw) > 2 || Math.abs(h - oldh) > 120 * density)) post(this::end);
    }

    private void end() {
        restore();
        if (getParent() instanceof ViewGroup) ((ViewGroup) getParent()).removeView(this);
    }

    /** Puts everything back as it was. */
    private void restore() {
        if (ended) return;
        ended = true;
        run++;
        live.remove(this);
        if (job.listener == this) job.listener = null;
        listenForBack(false);
        hideRest(false);
        if (mark != null) mark.detach();
        mark = null;
        if (glass != null) glass.stop();
    }

    /** Another post's sheet opens: this one's banner goes, and what's being saved goes on in its button. */
    private void stepAside() {
        if (shown != Banner.NONE) melt();
        else if (open) close();
    }

    // endregion

    // region The motion

    private void shapeAt(float x, float y) {
        homing = false;
        left.snap(x - DROP);
        right.snap(x + DROP);
        top.snap(y - DROP);
        bottom.snap(y + DROP);
        solid.snap(0f);
    }

    /** From here on the shape goes by its edges again, from where the drop is and as fast as it was. */
    private void byEdges() {
        homing = false;
        solid.to(1f, 620f, 1f);
    }

    /** The edges of the drop, for whoever draws it or takes it from here. */
    private void edges() {
        edge(left, midX, halfW, -1f);
        edge(right, midX, halfW, 1f);
        edge(top, midY, halfH, -1f);
        edge(bottom, midY, halfH, 1f);
    }

    private static void edge(Springs.Spring edge, Springs.Spring middle, Springs.Spring half, float side) {
        edge.snap(middle.x + side * half.x);
        edge.v = middle.v + side * half.v;
    }

    private static void between(Springs.Spring middle, Springs.Spring half, Springs.Spring from, Springs.Spring to) {
        middle.snap((from.x + to.x) / 2f);
        middle.v = (from.v + to.v) / 2f;
        half.snap((to.x - from.x) / 2f);
        half.v = (to.v - from.v) / 2f;
    }

    /** The arrow swells a little and settles, from the size and speed it has. */
    private void bump(float push) {
        bounce.to(1f, 320f, 0.5f);
        bounce.v += push;
    }

    /** The sheet comes out of the button, also while it's saving. */
    private void reopen() {
        if (body == null) {
            body = new SheetBody(activity, springs, palette, glass != null, job, sheetRight - sheetLeft,
                    sheetBottom - sheetTop, this);
            sheetTop = sheetBottom - body.height;
            card.addView(body, 0, new LayoutParams(px(body.width), px(body.height), Gravity.TOP | Gravity.LEFT));
            if (phase == Phase.SAVING) {
                body.round(true);
                words();
                for (ShotView s : body.shots) {
                    if (s.part.state != Job.State.SAVED) continue;
                    s.fly.snap(1f);
                    s.saved.snap(1f);
                }
            }
        }
        if (!shapeShown) {
            findHome();
            shapeAt(homeX, homeY);
            glyphX.snap(homeX);
            glyphY.snap(homeY);
        }
        open = shapeShown = true;
        free = inPost = false;
        byEdges();
        bump(-6f);
        // The drop falls first, then spreads, then its top rises: that order is what makes it look liquid.
        bottom.to(sheetBottom, 250f, 0.8f);
        right.to(sheetRight, 190f, 0.8f, 0.05f);
        left.to(sheetLeft, 170f, 0.76f, 0.07f);
        top.to(sheetTop, 150f, 0.74f, 0.12f);
        dim.to(1f, 110f, 1f);
        inside.to(1f, 95f, 0.86f, 0.11f);
        placeGlyph(130f);
        hideRest(true);
        listenForBack(true);
        setAccessibilityPaneTitle(Tr.t("Save to gallery"));
        requestFocus();
        wake();
    }

    /** The shape draws in to the button again. */
    private void fold() {
        open = false;
        findHome();
        takeGlyph();
        dim.to(0f, 130f, 1f);
        inside.to(0f, 420f, 1f);
        pulled.to(0f, 260f, 1f);
        // First it gathers to a drop, which swings over to the button and is gone as it gets there. Nothing of
        // it swings past: that would be seen as a jolt where it meets the button.
        if (!homing) {
            between(midX, halfW, left, right);
            between(midY, halfH, top, bottom);
            homing = true;
            landed = false;
        }
        halfW.to(DROP, 320f, 1f);
        // The flat banner keeps its height longer than its width, for a round drop. The sheet is as high as wide.
        halfH.to(DROP, halfH.x > 60f ? 320f : 150f, 1f);
        midX.to(homeX, 150f, 0.9f);
        midY.to(homeY, 195f, 0.9f);
        solid.to(0f, 230f, 1f, 0.27f);
        placeGlyph(150f);
        hideRest(false);
        listenForBack(false);
        wake();
    }

    /** Draws the arrow over everything again, from where the post was scrolled to in the meantime. */
    private void takeGlyph() {
        if (!inPost) return;
        inPost = false;
        // Beside the drop, not inside it.
        free = true;
        glyphX.snap(homeX);
        glyphY.snap(homeY);
    }

    /** Sends the arrow to where it belongs now: the post's button, or the sheet's Save button. */
    private void placeGlyph(float stiffness) {
        if (open) {
            glyphX.to(sheetLeft + body.arrow(), stiffness, 0.8f);
            glyphY.to(sheetTop + body.pillMiddle, stiffness, 0.8f);
            glyphSize.to(circle ? 0.9f : 0.77f, 150f, 0.82f);
            ringSize.to(1f, 130f, 0.8f);
        } else {
            // Up a little faster than across: a curve, and no swinging past its place in the post.
            glyphX.to(homeX, stiffness, 0.9f);
            glyphY.to(homeY, stiffness * 1.3f, 0.9f);
            glyphSize.to(circle ? 0.6f : 1f, 150f, 1f);
            ringSize.to(0.58f, 190f, 1f);
        }
    }

    private void close() {
        if (!open) return;
        if (phase == Phase.SAVING || phase == Phase.DONE) {
            fold();
            return;
        }
        run++;
        phase = Phase.CLOSED;
        circle = false;
        ring.to(0f, 150f, 1f);
        fold();
    }

    private void circle(boolean on) {
        circle = on;
        if (body != null) body.round(on);
        ring.to(on ? 1f : 0f, 220f, 1f);
        placeGlyph(130f);
    }

    /** Where the button is right now. It scrolls with its post, and can be gone. */
    private void findHome() {
        findHome(false);
    }

    private void findHome(boolean following) {
        View b = button;
        if (b != null && (!b.isAttachedToWindow() || b.getRootView() != activity.getWindow().getDecorView())) {
            if (mark != null) mark.detach();
            mark = null;
            button = b = null;
        }
        home = false;
        if (b != null && b.isShown()) {
            b.getLocationInWindow(at);
            getLocationInWindow(own);
            homeX = (at[0] - own[0] + b.getWidth() / 2f) / density;
            homeY = (at[1] - own[1] + b.getHeight() / 2f) / density;
            home = homeX > 0f && homeX < width && homeY > 0f && homeY < height;
            // Scrolled off the screen on its way back: it leaves with its post.
            if (following && !below) return;
        }
        if (home && !(following && below)) {
            below = false;
            return;
        }
        home = false;
        below = true;
        // Off the screen: it comes and goes under the navigation bar.
        homeX = width / 2f;
        homeY = height + 2.5f * BUTTON;
    }

    private void wake() {
        if (ticking || ended) return;
        ticking = true;
        lastFrame = 0;
        quick(true);
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** Phones with a screen of 120 pictures a second go down to 60 soon after a touch, in the middle of this. */
    private void quick(boolean on) {
        if (Build.VERSION.SDK_INT < 35) return;
        setRequestedFrameRate(on ? REQUESTED_FRAME_RATE_CATEGORY_HIGH : REQUESTED_FRAME_RATE_CATEGORY_DEFAULT);
    }

    private final Choreographer.FrameCallback frame = this::tick;

    /** @param now when this frame began, in nanoseconds: whole milliseconds are too coarse for even steps */
    private void tick(long now) {
        ticking = false;
        if (ended) return;
        try {
            float dt = lastFrame == 0 ? 0.008f : Math.max(0f, (now - lastFrame) / 1e9f);
            lastFrame = now;
            seconds += dt;
            if (!open) followHome();
            if (phase == Phase.SAVING) full.to(job.progress(), 120f, 0.95f);
            bob = phase == Phase.SAVING && HeroView.lively() ? (float) Math.sin(seconds * 7f) * 1.7f : 0f;
            boolean moving = springs.step(dt) || phase == Phase.SAVING;
            if (homing) edges();
            if (!open) arrive();
            place();
            if (!moving && phase == Phase.CLOSED) {
                end();
                return;
            }
            if (moving) {
                ticking = true;
                Choreographer.getInstance().postFrameCallback(frame);
            } else {
                quick(false);
            }
        } catch (Throwable t) {
            Health.report(SHEET, t);
            Log.w(TAG, "The sheet stopped", t);
            end();
        }
    }

    /** The post can be scrolled while the shape or the arrow is on its way back to it. */
    private void followHome() {
        float x = homeX, y = homeY;
        if (!shapeShown && !free) below = false;
        boolean was = below;
        findHome(true);
        if (!was && !below) {
            // What's on its way back moves along with the post, it doesn't run after it.
            glyphX.x += homeX - x;
            glyphY.x += homeY - y;
            if (homing) {
                midX.x += homeX - x;
                midY.x += homeY - y;
            }
        }
        glyphX.follow(homeX);
        glyphY.follow(homeY);
        if (homing) {
            midX.follow(homeX);
            midY.follow(homeY);
        }
    }

    /**
     * What's back is handed over to the post, once: the arrow from where it is, however little that is off, and
     * the drop once nothing of it is left to see.
     */
    private void arrive() {
        if (homing && !landed && Math.hypot(midX.x - homeX, midY.x - homeY) < 1.5f * BUTTON) {
            landed = true;
            if (phase != Phase.CLOSED) bump(3.6f);
        }
        boolean there = near(glyphX) && near(glyphY);
        if (homing && solid.part() < 0.01f && near(midX) && near(midY)) {
            homing = shapeShown = false;
            solid.snap(0f);
            // Whoever stopped in the middle of it is drawn over the post until it's there too.
            free = true;
        }
        // Not under the drop, which would darken it.
        if (there && home && !homing) {
            inPost = true;
            free = false;
        } else if (there && !shapeShown) {
            free = false;
        }
        if (!home) inPost = false;
    }

    private static boolean near(Springs.Spring s) {
        return Math.abs(s.x - s.to) < 1f && Math.abs(s.v) < 25f;
    }

    /** Puts everything where it is in this frame. */
    private void place() {
        float up = Math.min(0f, pulled.x);
        shape.set(left.x, top.x + pulled.x, right.x, bottom.x + Math.max(0f, pulled.x));
        if (shape.width() < 2 * DROP) shape.inset((shape.width() - 2 * DROP) / 2f, 0f);
        if (shape.height() < 2 * DROP) shape.inset(0f, (shape.height() - 2 * DROP) / 2f);
        card.setAlpha(solid.part());
        float q = inside.part();
        // What there is to read on it: the sheet's words, or the banner's.
        float words = Math.min(1f, 1.4f * Math.max(body == null ? 0f : q, banner == null ? 0f : inBanner.part()));
        card.shape(shapeShown, shape, Math.min(RADIUS, Math.min(shape.width(), shape.height()) / 2f), words);
        if (body != null) {
            float alpha = Math.max(0f, q * 1.6f - 0.6f), z = 0.94f + 0.06f * q;
            body.setVisibility(alpha <= 0f ? INVISIBLE : VISIBLE);
            body.setAlpha(alpha);
            body.setScaleX(z);
            body.setScaleY(z);
            body.setTranslationX((shape.centerX() - body.width / 2f) * density);
            body.setTranslationY((shape.top + (1f - q) * 34f - up * 0.5f) * density);
            body.place(q, full.part());
        }
        if (banner != null) banner.place(shape);
        invalidate();
        // In the post once more after it left, too.
        if (mark != null && (inPost || drawnInPost)) mark.invalidateSelf();
        drawnInPost = inPost;
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    /** The next step of what's going on, unless something else begins before. */
    private void after(long ms, Runnable step) {
        later(HeroView.lively() ? ms : Math.min(ms, 500), step);
    }

    /** The same, never shortened: a wait somebody reads in. */
    private void later(long ms, Runnable step) {
        int mine = run;
        postDelayed(() -> {
            if (mine == run && !ended) step.run();
        }, ms);
    }

    // endregion

    // region Drawing

    @Override
    protected void onDraw(Canvas c) {
        float d = dim.part() * Math.max(0.25f, 1f - Math.max(0f, pulled.x) / 420f);
        if (d > 0.002f) c.drawColor(ShotView.alpha(glass != null ? 0x4D000000 : 0x80000000, d));
    }

    @Override
    protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if (inPost || !shapeShown && !free) return;
        float up = Math.min(0f, pulled.x), x = glyphX.x, y = glyphY.x + (open ? pulled.x - up * 0.5f : 0f);
        if (!free) {
            // It rides inside the drop.
            x = keep(x, shape.left, shape.right);
            y = keep(y, shape.top, shape.bottom);
        }
        int color, track = palette.text;
        if (free) {
            color = track = ColorMath.mix(palette.text, buttonColor, Math.max(0f, 1f - Math.abs(glyphY.x - homeY) / 60f));
        } else {
            float q = open ? Math.max(0f, Math.min(1f, (inside.x - 0.35f) / 0.3f)) : 0f;
            color = ColorMath.mix(palette.text, body == null ? palette.text : body.ink(), q);
            // As the drop goes, the post is what it stands on.
            if (homing) color = track = ColorMath.mix(buttonColor, palette.text, solid.part());
        }
        // With the post gone there's nowhere to go back to.
        float there = free && !home ? inside.part() : 1f;
        if (there > 0.01f) glyph(c, x * density, y * density, ShotView.alpha(color, there), ShotView.alpha(track, there));
    }

    private static float keep(float v, float from, float to) {
        float middle = (from + to) / 2f;
        return Math.max(Math.min(from + BUTTON, middle), Math.min(Math.max(to - BUTTON, middle), v));
    }

    /** The arrow, the check mark it turns into, and the ring around it. */
    private void glyph(Canvas c, float x, float y, int color, int track) {
        float d = density, r = ring.part();
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStyle(Paint.Style.STROKE);
        if (r > 0.01f) {
            float radius = 32f * ringSize.x * d;
            paint.setStrokeWidth(4f * ringSize.x * d);
            paint.setColor(ShotView.alpha(track, 0.2f * r));
            c.drawCircle(x, y, radius, paint);
            float part = full.part();
            if (part > 0.004f) {
                arc.set(x - radius, y - radius, x + radius, y + radius);
                boolean done = phase == Phase.DONE && shown != Banner.FAILED;
                paint.setColor(ShotView.alpha(done ? ShotView.GREEN : palette.accent, r));
                c.drawArc(arc, -90f, 360f * part, false, paint);
            }
        }
        float s = glyphSize.x * bounce.x * d, k = checked.part(), arrow = 1f - Math.min(1f, k * 2.4f);
        if (icon != null && arrow > 0.01f) {
            icon.draw(c, x, y, glyphSize.x * bounce.x, bob * d, ShotView.alpha(color, arrow));
            arrow = 0f;
        }
        c.save();
        c.translate(x - 12f * s, y - 12f * s);
        c.scale(s, s);
        if (arrow > 0.01f) {
            paint.setColor(ShotView.alpha(color, arrow));
            paint.setStrokeWidth(ARROW_LINE);
            path.rewind();
            // As large as Instagram's own.
            path.moveTo(12f, 2f + bob);
            path.lineTo(12f, 14.9f + bob);
            path.moveTo(7.9f, 11f + bob);
            path.lineTo(12f, 15f + bob);
            path.lineTo(16.1f, 11f + bob);
            path.moveTo(3.25f, 22f);
            path.lineTo(20.75f, 22f);
            c.drawPath(path, paint);
        }
        if (k > 0.01f) {
            // Narrower than the arrow in the same space.
            c.scale(1.2f, 1.2f, 12f, 12f);
            paint.setColor(color);
            paint.setStrokeWidth(2.6f);
            ShotView.mark(path, k);
            c.drawPath(path, paint);
        }
        c.restore();
    }

    /** The drop, the sheet and the banner: one shape cut out of a view as large as the window. */
    private final class Card extends FrameLayout {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF at = new RectF(), was = new RectF();
        private float radius, wasRadius, wasWords;

        Card(Activity activity) {
            super(activity);
            setWillNotDraw(false);
            setClipChildren(false);
            setVisibility(INVISIBLE);
            setElevation(CARD_ELEVATION * density);
            setClipToOutline(true);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(Math.round(at.left), Math.round(at.top), Math.round(at.right),
                            Math.round(at.bottom), radius);
                }
            });
        }

        /** Faded only when it's a drop with nothing in it: no need to draw all of the window apart first. */
        @Override
        public boolean hasOverlappingRendering() {
            return false;
        }

        void shape(boolean shown, RectF dp, float radiusDp, float words) {
            setVisibility(shown ? VISIBLE : INVISIBLE);
            at.set(dp.left * density, dp.top * density, dp.right * density, dp.bottom * density);
            radius = radiusDp * density;
            // At rest nothing of it is drawn again: the glass would record what's behind for nothing.
            if (at.equals(was) && radius == wasRadius && words == wasWords) return;
            was.set(at);
            wasRadius = radius;
            wasWords = words;
            if (glass != null) glass.shape(at, radius, words);
            invalidateOutline();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            if (glass != null) glass.draw(c);
            else c.drawColor(palette.card);
        }

        @Override
        protected void dispatchDraw(Canvas c) {
            super.dispatchDraw(c);
            // The glass has its own rim.
            if (palette.rim == 0 || glass != null && !glass.failed()) return;
            float line = Math.max(1f, density);
            fill.setStyle(Paint.Style.STROKE);
            fill.setStrokeWidth(line);
            fill.setColor(palette.rim);
            c.drawRoundRect(at.left + line / 2f, at.top + line / 2f, at.right - line / 2f, at.bottom - line / 2f,
                    radius - line / 2f, radius - line / 2f, fill);
        }
    }

    /**
     * The arrow or the ring in the post's own button, in place of Instagram's icon. Drawn by the button's
     * parent, so it scrolls with the post and goes under whatever covers it.
     */
    private final class Mark extends Drawable {
        private final View view = button;
        private final ViewGroup parent = view.getParent() instanceof ViewGroup ? (ViewGroup) view.getParent() : null;

        void attach() {
            if (parent == null) return;
            setBounds(0, 0, Math.max(1, parent.getWidth()), Math.max(1, parent.getHeight()));
            parent.getOverlay().add(this);
            view.setAlpha(0f);
        }

        void detach() {
            if (parent != null) parent.getOverlay().remove(this);
            view.setAlpha(buttonAlpha);
        }

        @Override
        public void draw(Canvas c) {
            if (!inPost) return;
            // The last bit of the way it still goes, instead of a jump to the end of it.
            glyph(c, view.getX() + view.getWidth() / 2f + (glyphX.x - homeX) * density,
                    view.getY() + view.getHeight() / 2f + (glyphY.x - homeY) * density, buttonColor, buttonColor);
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

    // endregion

    // region Saving

    @Override
    public void onPicked() {
        placeGlyph(260f);
        wake();
    }

    @Override
    public void onSave() {
        if (phase != Phase.OPEN && phase != Phase.FAILED) return;
        sharing = false;
        save();
    }

    @Override
    public void onShare() {
        if (phase != Phase.OPEN && phase != Phase.FAILED) return;
        sharing = true;
        save();
    }

    private void save() {
        run++;
        phase = Phase.SAVING;
        nextFlight = SystemClock.uptimeMillis() + 380;
        if (body != null) {
            for (ShotView s : body.shots) {
                s.failed = false;
                if (s.part.item.video && s.part.picked && s.part.state != Job.State.SAVED) s.veil.to(1f, 300f, 1f);
            }
        }
        circle(true);
        words();
        job.listener = this;
        job.start(activity);
        wake();
    }

    /** What the sheet says while it saves. */
    private void words() {
        if (body == null) return;
        int all = job.picked().size(), now = Math.min(all, job.count(Job.State.SAVED) + job.count(Job.State.FAILED) + 1);
        body.say(all == 1 ? Tr.t("Saving") : Tr.f("Saving %1$d of %2$d", now, all),
                Tr.t("You can close this, it keeps going"));
    }

    @Override
    public void onPart(Job.Part part) {
        words();
        ShotView shot = null;
        if (body != null) for (ShotView s : body.shots) if (s.part == part) shot = s;
        if (shot == null) return;
        ShotView s = shot;
        long now = SystemClock.uptimeMillis(), start = Math.max(now, nextFlight);
        nextFlight = start + FLIGHT_GAP_MS;
        after(start - now, () -> {
            if (open) body.reveal(s);
            if (part.state == Job.State.FAILED) {
                s.failed = true;
                s.shake.snap(8f);
                s.shake.to(0f, 700f, 0.16f);
                wake();
                return;
            }
            s.fly.to(1f, 95f, 0.95f);
            wake();
            after(FLIGHT_MS, () -> {
                s.saved.to(1f, 320f, 0.5f);
                bump(5.2f);
                wake();
            });
        });
    }

    @Override
    public void onEnd() {
        // The last one still has to arrive in the ring, and the ring to close.
        long flights = body == null ? 0 : Math.max(0, nextFlight - FLIGHT_GAP_MS - SystemClock.uptimeMillis()) + FLIGHT_MS;
        after(flights + 420, this::finished);
    }

    private void finished() {
        int failed = job.count(Job.State.FAILED), all = job.picked().size();
        if (failed == 0) {
            saved();
            return;
        }
        performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.REJECT : HapticFeedbackConstants.LONG_PRESS);
        if (!open) {
            whenFree(() -> banner(Banner.FAILED));
            return;
        }
        phase = Phase.FAILED;
        body.say(failed == all ? Tr.t("Couldn't save") : Tr.f("Saved %1$d of %2$d", all - failed, all),
                failed == all ? Tr.t(job.why().words)
                        : failed == 1 ? Tr.t("One of them didn't come through") : Tr.t("Some of them didn't come through"));
        body.relabel(Tr.t("Try again"));
        for (ShotView s : body.shots) s.veil.to(0f, 300f, 1f);
        circle(false);
        // The choices stay usable: pick another one, or try the same again.
        body.noSound();
        wake();
    }

    private void saved() {
        checked.to(1f, 120f, 1f);
        phase = Phase.DONE;
        full.to(1f, 120f, 0.95f);
        if (body != null) body.say(Tr.t("Saved"), Tr.f("In %s", body.folder()));
        performHapticFeedback(Build.VERSION.SDK_INT >= 30 ? HapticFeedbackConstants.CONFIRM : HapticFeedbackConstants.CONTEXT_CLICK);
        wake();
        after(open ? 620 : 260, () -> {
            if (sharing && share()) melt();
            else whenFree(() -> banner(Banner.SAVED));
        });
    }

    /** Waits while another post's sheet or banner is in the way. */
    private void whenFree(Runnable step) {
        for (DownloadStage other : live) {
            if (other != this && (other.open || other.shown != Banner.NONE)) {
                after(400, () -> whenFree(step));
                return;
            }
        }
        step.run();
    }

    // endregion

    // region The banner

    /** The sheet draws in to a small pill over the navigation bar. With the sheet closed, it comes out of the button. */
    private void banner(Banner kind) {
        boolean out = !open;
        findHome();
        takeGlyph();
        open = false;
        free = true;
        circle = false;
        shown = kind;
        phase = Phase.DONE;
        hideRest(false);
        listenForBack(false);
        if (banner != null) card.removeView(banner);
        banner = new BannerView(kind);
        card.addView(banner, new LayoutParams(px(bannerWidth), px(BANNER_HEIGHT), Gravity.TOP | Gravity.LEFT));
        inside.to(0f, 650f, 1f);
        dim.to(0f, 100f, 1f);
        ring.to(0f, 120f, 1f);
        pulled.to(0f, 260f, 1f);
        placeGlyph(150f);
        float l = (width - bannerWidth) / 2f, r = l + bannerWidth, b = bannerTop + BANNER_HEIGHT;
        if (out) {
            if (!shapeShown) shapeAt(homeX, homeY);
            // From a button far down the bottom has nearly no way, from one off the screen it's all way up.
            bottom.to(b, 230f, 0.76f);
            top.to(bannerTop, 190f, 0.76f, home ? 0.09f : 0f);
            left.to(l, 170f, 0.74f, 0.13f);
            right.to(r, 210f, 0.78f, 0.11f);
        } else {
            bottom.to(b, 170f, 0.78f);
            top.to(bannerTop, 130f, 0.8f);
            left.to(l, 150f, 0.72f);
            right.to(r, 150f, 0.72f);
        }
        shapeShown = true;
        byEdges();
        inBanner.to(1f, 190f, 1f, out ? 0.26f : 0.13f);
        banner.come();
        wake();
        later(readable(kind == Banner.FAILED ? SHOWN_FAILED_MS : SHOWN_MS), this::melt);
    }

    /** As long as somebody who needs more time asked the phone for. */
    private int readable(int ms) {
        AccessibilityManager m = activity.getSystemService(AccessibilityManager.class);
        if (Build.VERSION.SDK_INT < 29 || m == null) return ms;
        return m.getRecommendedTimeoutMillis(ms, AccessibilityManager.FLAG_CONTENT_TEXT
                | AccessibilityManager.FLAG_CONTENT_CONTROLS);
    }

    private void hush() {
        shown = Banner.NONE;
        inBanner.to(0f, 1500f, 1f);
        if (banner != null) banner.go();
    }

    /** The banner goes back into the button, and the check mark is an arrow again. */
    private void melt() {
        run++;
        phase = Phase.DONE;
        circle = false;
        ring.to(0f, 120f, 1f);
        hush();
        fold();
        after(900, () -> {
            checked.to(0f, 130f, 1f);
            wake();
        });
        after(1500, () -> {
            phase = Phase.CLOSED;
            wake();
        });
    }

    private void retry() {
        run++;
        hush();
        fold();
        phase = Phase.SAVING;
        circle(true);
        after(420, this::save);
    }

    private void act() {
        if (shown == Banner.FAILED) {
            retry();
        } else if (shown == Banner.SAVED) {
            open(saves());
            melt();
        }
    }

    private List<Job.Part> saves() {
        List<Job.Part> out = new ArrayList<>();
        for (Job.Part p : job.picked()) if (p.state == Job.State.SAVED && p.uri != null) out.add(p);
        return out;
    }

    private void open(List<Job.Part> parts) {
        if (parts.isEmpty()) return;
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW).setDataAndType(parts.get(0).uri, parts.get(0).mime)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Log.w(TAG, "Nothing opens it", e);
            Downloader.say(activity.getApplicationContext(), Tr.t("No app on this phone can open it"));
        }
    }

    /** Hands the files to Android's own share sheet. @return whether it opened */
    private boolean share() {
        ArrayList<Uri> uris = new ArrayList<>();
        String type = null;
        for (Job.Part p : saves()) {
            uris.add(p.uri);
            type = type == null || type.equals(p.mime) ? p.mime : common(type, p.mime);
        }
        if (uris.isEmpty()) return false;
        try {
            Intent send = new Intent(uris.size() == 1 ? Intent.ACTION_SEND : Intent.ACTION_SEND_MULTIPLE).setType(type);
            if (uris.size() == 1) send.putExtra(Intent.EXTRA_STREAM, uris.get(0));
            else send.putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris);
            ClipData clip = ClipData.newRawUri(null, uris.get(0));
            for (int i = 1; i < uris.size(); i++) clip.addItem(new ClipData.Item(uris.get(i)));
            send.setClipData(clip);
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(send, null));
            return true;
        } catch (RuntimeException e) {
            Log.w(TAG, "Couldn't share", e);
            return false;
        }
    }

    /** A type both are: "image/*" for a JPEG and a WebP. */
    static String common(String a, String b) {
        String kind = a.substring(0, a.indexOf('/') + 1);
        return !kind.isEmpty() && b.startsWith(kind) ? kind + "*" : "*/*";
    }

    /** What the banner says. */
    private String said(Banner kind) {
        List<Job.Part> picked = job.picked();
        int all = picked.size(), saved = job.count(Job.State.SAVED);
        if (kind == Banner.FAILED) return saved == 0 ? Tr.t("Couldn't save") : Tr.f("%1$d of %2$d saved", saved, all);
        if (all == 1) {
            Job.Part p = picked.get(0);
            if (!p.item.video) return Tr.t("Photo saved");
            return Tr.t(p.keep == Job.Keep.SOUND ? "Sound saved" : p.keep == Job.Keep.COVER ? "Picture saved" : "Video saved");
        }
        boolean mixed = false;
        for (Job.Part p : picked) mixed |= p.item.video;
        return Tr.f(mixed ? "%d files saved" : "%d photos saved", all);
    }

    /** Puts the banner over the navigation bar and as wide as it, or wider if its words need it. */
    private void measureBanner(float needed) {
        View decor = activity.getWindow().getDecorView();
        WindowInsets insets = decor.getRootWindowInsets();
        float over = height - (insets == null ? 0f : insets.getStableInsetBottom() / density), wide = BANNER_WIDTH;
        int id = activity.getResources().getIdentifier("tab_bar", "id", activity.getPackageName());
        View bar = id == 0 ? null : decor.findViewById(id);
        if (bar != null && bar.isShown() && bar.getHeight() > 0 && bar.getAlpha() > 0.1f && bar.getRotation() == 0f) {
            bar.getLocationInWindow(at);
            getLocationInWindow(own);
            float y = (at[1] - own[1]) / density, w = bar.getWidth() / density;
            // A bar hidden by moving it off the screen doesn't count.
            if (y > height / 2f && y < over) over = y;
            // The floating bars, not one from edge to edge.
            if (w > 240f && w < 340f) wide = w;
        }
        bannerWidth = Math.min(width - 32f, Math.max(wide, needed));
        bannerTop = over - BANNER_LIFT - BANNER_HEIGHT;
    }

    /** What's in the banner: a small stack of what was saved, how it went, and a button. */
    private final class BannerView extends FrameLayout {
        private final float[] tilt = {-5f, 3f, 9f, 15f};
        private final List<Bitmap> pictures = new ArrayList<>();
        private final List<Springs.Spring> cards = new ArrayList<>();
        private final Paint image = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF to = new RectF();
        private final TextView words, act;
        private final boolean rtl = Dims.menuRtl(activity);

        BannerView(Banner kind) {
            super(activity);
            setWillNotDraw(false);
            if (body != null) {
                for (ShotView s : body.shots) {
                    if (s.part.picked && s.part.state == Job.State.SAVED && s.bitmap() != null && pictures.size() < 4) {
                        pictures.add(s.bitmap());
                    }
                }
            } else {
                // Saved right away: there was no sheet to load them for.
                for (Job.Part p : saves()) {
                    if (p.item.small == null || pictures.size() >= 4) continue;
                    int place = pictures.size();
                    pictures.add(null);
                    Previews.load(p.item.small, px(30), b -> {
                        pictures.set(place, b);
                        invalidate();
                    });
                }
            }
            while (cards.size() < pictures.size()) cards.add(springs.add(0f));
            float start = pictures.isEmpty() ? 22 : 24 + 30 + 3.5f * (pictures.size() - 1) + 12;
            words = Fluid.text(activity, "", 15, palette.text, Fluid.SEMIBOLD);
            words.setText(said(kind));
            words.setSingleLine(true);
            words.setGravity(Gravity.CENTER_VERTICAL | (rtl ? Gravity.RIGHT : Gravity.LEFT));
            words.setEllipsize(android.text.TextUtils.TruncateAt.END);
            words.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE);
            act = Fluid.text(activity, kind == Banner.FAILED ? "Try again" : sound() ? "Play" : "View", 14, palette.text, Fluid.SEMIBOLD);
            act.setSingleLine(true);
            act.setGravity(Gravity.CENTER);
            act.setPadding(px(17), 0, px(17), 0);
            act.setBackground(glass != null ? SheetBody.onGlass(palette, density) : Fluid.pill(palette.track));
            act.setClickable(true);
            act.setFocusable(true);
            act.setAccessibilityDelegate(new AccessibilityDelegate() {
                @Override
                public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setClassName("android.widget.Button");
                }
            });
            act.setOnClickListener(v -> act());
            boolean button = kind == Banner.FAILED || !saves().isEmpty();
            act.setVisibility(button ? VISIBLE : GONE);
            float wordsWidth = words.getPaint().measureText(said(kind)) / density,
                    actWidth = button ? act.getPaint().measureText(act.getText().toString()) / density + 34 : 0;
            measureBanner(start + wordsWidth + 14 + actWidth + 8);
            LayoutParams w = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
            w.setMarginStart(px(start));
            w.setMarginEnd(px(actWidth + 14));
            addView(words, w);
            LayoutParams a = new LayoutParams(LayoutParams.WRAP_CONTENT, px(44), Gravity.END | Gravity.CENTER_VERTICAL);
            a.setMarginEnd(px(6));
            addView(act, a);
        }

        /** Only a sound was saved: that's played, not viewed. */
        private boolean sound() {
            List<Job.Part> saved = saves();
            return saved.size() == 1 && saved.get(0).keep == Job.Keep.SOUND;
        }

        void come() {
            for (int i = 0; i < cards.size(); i++) cards.get(i).to(1f, 300f, 0.52f, 0.3f + 0.075f * i);
        }

        void go() {
            for (Springs.Spring s : cards) s.to(0f, 1500f, 1f);
        }

        void place(RectF shape) {
            float b = inBanner.part();
            setVisibility(b < 0.01f ? INVISIBLE : VISIBLE);
            setAlpha(b);
            setTranslationX((shape.centerX() - bannerWidth / 2f) * density);
            setTranslationY((homing ? shape.centerY() - BANNER_HEIGHT / 2f : shape.bottom - BANNER_HEIGHT) * density);
            words.setTranslationX((1f - b) * (rtl ? -14f : 14f) * density);
            act.setScaleX(0.7f + 0.3f * b);
            act.setScaleY(0.7f + 0.3f * b);
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            // The first one on top.
            for (int i = pictures.size() - 1; i >= 0; i--) {
                float s = Math.max(0f, cards.get(i).x), w = 30f, h = 37f;
                Bitmap b = pictures.get(i);
                if (s < 0.01f || b == null) continue;
                float x = 18f + w / 2f + 3.5f * i * s;
                c.save();
                c.translate((rtl ? bannerWidth - x : x) * density, BANNER_HEIGHT / 2f * density);
                c.rotate((rtl ? -1f : 1f) * tilt[pictures.size() == 1 ? 0 : i] * s);
                c.scale(s, s);
                to.set(-w / 2f * density, -h / 2f * density, w / 2f * density, h / 2f * density);
                BitmapShader shader = new BitmapShader(b, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
                Matrix m = new Matrix();
                float z = Math.max(to.width() / b.getWidth(), to.height() / b.getHeight());
                m.setScale(z, z);
                m.postTranslate(-b.getWidth() * z / 2f, -b.getHeight() * z / 2f);
                shader.setLocalMatrix(m);
                image.setShader(shader);
                c.drawRoundRect(to, 8f * density, 8f * density, image);
                // A thin edge, so two pictures of the same color stay apart.
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * density);
                paint.setColor(palette.card);
                c.drawRoundRect(to, 8f * density, 8f * density, paint);
                c.restore();
            }
        }
    }

    // endregion

    // region Touches, Back and TalkBack

    private float downX, downY;
    private boolean pulling, aside;
    private VelocityTracker speed;

    private boolean inShape(MotionEvent e) {
        return shapeShown && shape.contains(e.getX() / density, e.getY() / density);
    }

    /** Beside the banner, Instagram gets the touch. */
    @Override
    public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && !open && !(shown != Banner.NONE && inShape(e))) return false;
        return super.dispatchTouchEvent(e);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                pulling = false;
                aside = !inShape(e);
                follow(e, true);
                // Beside the sheet: a tap closes it.
                return aside;
            case MotionEvent.ACTION_MOVE:
                follow(e, false);
                float slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
                float dx = Math.abs(e.getX() - downX), dy = e.getY() - downY;
                if (Math.abs(dy) > slop && Math.abs(dy) > dx * 1.2f) {
                    pulling = true;
                    // It starts from where the finger is, without a jump by the distance it took to tell.
                    downY = e.getY() - pulled.x * density;
                    return true;
                }
                return false;
            default:
                return false;
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        follow(e, false);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_MOVE:
                if (!pulling && !aside && Math.abs(e.getY() - downY) > ViewConfiguration.get(getContext()).getScaledTouchSlop()) {
                    pulling = true;
                    downY = e.getY();
                }
                if (pulling) {
                    float y = (e.getY() - downY) / density;
                    // Upwards it gives way less and less.
                    pulled.snap(y < 0f ? -26f * (1f - (float) Math.exp(y / 90f)) : y);
                    place();
                }
                return true;
            case MotionEvent.ACTION_UP:
                if (pulling) letGo();
                else if (aside && open) close();
                pulling = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                if (pulling) {
                    pulled.to(0f, 260f, 0.62f);
                    wake();
                }
                pulling = false;
                return true;
            default:
                return true;
        }
    }

    private void follow(MotionEvent e, boolean start) {
        if (start) {
            if (speed != null) speed.recycle();
            speed = VelocityTracker.obtain();
        }
        if (speed != null) speed.addMovement(e);
    }

    private void letGo() {
        float v = 0f, y = pulled.x;
        if (speed != null) {
            speed.computeCurrentVelocity(1000);
            v = speed.getYVelocity() / density;
            speed.recycle();
            speed = null;
        }
        boolean small = shown != Banner.NONE;
        if (y > (small ? 22f : 100f) || y > (small ? 6f : 24f) && v > 500f) {
            // On from where the finger left it, as fast as it was.
            top.x += y;
            bottom.x += y;
            top.v = bottom.v = Math.max(-1200f, Math.min(1200f, v));
            if (!small) glyphY.x += y;
            pulled.snap(0f);
            if (small) melt();
            else close();
        } else {
            pulled.to(0f, 260f, 0.62f);
        }
        wake();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent e) {
        if (open && e.getKeyCode() == KeyEvent.KEYCODE_BACK) {
            if (e.getAction() == KeyEvent.ACTION_UP && !e.isCanceled()) close();
            return true;
        }
        return super.dispatchKeyEvent(e);
    }

    /** Newer phones ask for Back this way, where the app takes part in it. */
    private void listenForBack(boolean on) {
        if (Build.VERSION.SDK_INT < 33 || on == (back != null)) return;
        try {
            OnBackInvokedDispatcher dispatcher = activity.getOnBackInvokedDispatcher();
            if (on) {
                OnBackInvokedCallback callback = this::close;
                dispatcher.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback);
                back = callback;
            } else {
                dispatcher.unregisterOnBackInvokedCallback((OnBackInvokedCallback) back);
                back = null;
            }
        } catch (RuntimeException e) {
            Log.w(TAG, "Back stays with Instagram", e);
        }
    }

    private final List<View> hidden = new ArrayList<>();
    private final List<Integer> hiddenWas = new ArrayList<>();

    /** While the sheet is open, TalkBack reads only it. */
    private void hideRest(boolean hide) {
        if (!hide) {
            for (int i = 0; i < hidden.size(); i++) hidden.get(i).setImportantForAccessibility(hiddenWas.get(i));
            hidden.clear();
            hiddenWas.clear();
            return;
        }
        if (!hidden.isEmpty() || !(getParent() instanceof ViewGroup)) return;
        ViewGroup parent = (ViewGroup) getParent();
        for (int i = 0; i < parent.getChildCount(); i++) {
            View v = parent.getChildAt(i);
            if (v == this) continue;
            hidden.add(v);
            hiddenWas.add(v.getImportantForAccessibility());
            v.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        }
    }

    // endregion
}
