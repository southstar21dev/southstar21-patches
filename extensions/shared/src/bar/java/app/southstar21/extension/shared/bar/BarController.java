package app.southstar21.extension.shared.bar;

import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;

import app.southstar21.extension.shared.liquidglass.BackdropSampler;
import app.southstar21.extension.shared.liquidglass.SideBar;
import app.southstar21.extension.shared.liquidglass.SurfaceSnapshots;
import app.southstar21.extension.shared.settings.Dims;

/**
 * Makes a row of tabs the floating bar and keeps it so: its background is the glass, the selection
 * lies over it and a blur fades in behind it towards the bottom edge. On each pre-draw it follows
 * the settings, the insets and what is behind the bar.
 * <p>
 * The bar's siblings below it are what shows through the glass, so its parent has to hold the
 * pages too, and they have to run on under it.
 */
final class BarController implements ViewTreeObserver.OnPreDrawListener, Guard.Frame {
    /** On tablets and landscape the pill stops growing at this width. */
    private static final int MAX_PILL_WIDTH_DP = 520;

    private final BarView bar;
    private final BarStyle.Source styleSource;
    private final GlassDrawable glass;
    private final GlassLens lens;
    private final BackdropSampler sampler;
    /** Copies of videos playing under the bar, which the glass can't record (see SurfaceSnapshots). */
    private final SurfaceSnapshots snapshots;
    private final android.graphics.RectF snapshotRegion = new android.graphics.RectF();
    private final android.graphics.Rect sampleRect = new android.graphics.Rect();
    private final float density;
    /** Progressive blur behind the pill. */
    private EdgeBlurView bottomBlur;
    private final int[] location = new int[2];
    /** How far the bar's parent stops short of the screen bottom for the navigation bar. */
    private int bottomInset;

    /** The height given to the bar. */
    private int appliedHeight = Integer.MIN_VALUE;
    /** The room kept clear at the bar's sides and bottom for the system, as last applied. */
    private int clearLeft = -1, clearRight = -1, clearBottom = -1;
    private int appliedForWidth = -1;
    /** The BarStyle version the shadow was last applied for. */
    private int appliedStyleVersion = -1;
    /** The sizes and margins the padding was last applied for. */
    private long appliedGeometry = Long.MIN_VALUE;
    /** The width the Expressive bar asked for when the padding was last applied. */
    private int appliedExpressiveWidth;
    /** Driving a preview in the settings rather than the app's bar. */
    private boolean preview;
    /** After an error the glass stopped for good, and isn't put back on a new attach. */
    final Guard guard = new Guard(this::stopped);
    /** This pre-draw changed a size or margin, so the frame about to be drawn is stale. */
    private boolean relaidOut;
    private final SkippedFrames skipped = new SkippedFrames();
    /** The selected tab last frame, to notice a page switch. */
    private View lastTab;
    /** After a page switch, the videos under the bar aren't copied for this long. */
    private static final long SWITCH_COPY_PAUSE_MS = 300;
    /** Told once a pre-draw threw, when the bar can't go on (see {@link FloatingBar}). */
    Runnable onFailed;

    BarController(BarView bar) {
        this(bar, BarStyle::get);
    }

    /** @param styleSource where the bar's look comes from: the settings, or a garage's draft */
    BarController(BarView bar, BarStyle.Source styleSource) {
        this.styleSource = styleSource;
        this.bar = bar;
        this.density = bar.getResources().getDisplayMetrics().density;
        this.glass = new GlassDrawable(bar, density, styleSource);
        this.lens = new GlassLens(bar.getContext(), bar, glass, density, styleSource);
        this.sampler = new BackdropSampler(bar, glass::setBackdropLuminance);
        this.snapshots = new SurfaceSnapshots(bar);
        glass.setSnapshots(snapshots);
        bar.beside = lens::tabUnder;
    }

    GlassLens lens() {
        return lens;
    }

    /**
     * Installs on the bar, which has to have its parent by now.
     *
     * @param preview a preview in the settings: the caller routes touches to the lens itself,
     *                and the backdrop isn't sampled (the window behind is the app's)
     */
    void install(boolean preview) {
        this.preview = preview;
        lens.setPreview(preview);
        lens.setBelowScreen(() -> bottomInset);
        lens.guard = guard;
        bar.guard = guard;
        bar.setBackground(glass);

        FrameLayout parent = (FrameLayout) bar.getParent();
        FrameLayout.LayoutParams over = new FrameLayout.LayoutParams((FrameLayout.LayoutParams) bar.getLayoutParams());
        over.height += lens.extraTop;
        parent.addView(lens, parent.indexOfChild(bar) + 1, over);
        // In the southstar21 style the pressed drop swells past the bar's top and bottom.
        if (parent.getClipChildren()) parent.setClipChildren(false);
        bottomBlur = new EdgeBlurView(bar.getContext(), density);
        bottomBlur.setSnapshots(snapshots);
        bottomBlur.guard = guard;
        parent.addView(bottomBlur, parent.indexOfChild(bar),
                new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.BOTTOM));

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
            // Soft system shadow cast by the pill outline. The glass is opaque on 12+, so the
            // shadow can't show through it (on older versions the tint is translucent: skip).
            bar.setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    android.graphics.RectF pill = glass.getPill();
                    outline.setRoundRect(Math.round(pill.left), Math.round(pill.top),
                            Math.round(pill.right), Math.round(pill.bottom), glass.cornerRadius());
                    outline.setAlpha(Math.min(1f, styleSource.get().shadow));
                }
            });
            // Elevation (and the lens above it) is set from the Shadow setting in enforceGeometry().
            lens.setOutlineProvider(null);
        }

        android.view.Window window = BackdropSampler.windowOf(bar.getContext());
        if (window != null && !preview) TouchRouter.install(window, lens);

        if (!preview) REAL.add(this);
        if (bar.isAttachedToWindow()) bar.getViewTreeObserver().addOnPreDrawListener(this);
        bar.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                if (guard.broken()) return;
                v.getViewTreeObserver().removeOnPreDrawListener(BarController.this);
                v.getViewTreeObserver().addOnPreDrawListener(BarController.this);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(BarController.this);
                glass.discardRecordings();
            }
        });
        if (!preview) bar.postDelayed(rehearse, REHEARSE_MS);
        enforce(true);
    }

    /** After the app's own start (see {@link GlassLens#rehearse}). */
    private static final long REHEARSE_MS = 2000;
    private final Runnable rehearse = this::rehearse;

    private void rehearse() {
        if (guard.broken()) return;
        try {
            if (!lens.rehearse()) bar.postDelayed(rehearse, REHEARSE_MS);
        } catch (Throwable t) {
            guard.caught(t);
        }
    }

    /** Takes everything it put beside the bar away again. The bar itself is its owner's. */
    void uninstall() {
        bar.getViewTreeObserver().removeOnPreDrawListener(this);
        guard.close();
        REAL.remove(this);
        bar.removeCallbacks(sampleLater);
        bar.removeCallbacks(rehearse);
        for (View v : new View[]{lens, bottomBlur, topBlur}) {
            if (v != null && v.getParent() instanceof ViewGroup) ((ViewGroup) v.getParent()).removeView(v);
        }
        if (behind != null && behind.owner == this) behind.owner = null;
    }

    /** An error in the bar's own code, wherever it was: told once, and the bar goes. */
    private void stopped(Throwable error) {
        BarKit.report("Floating bar", error);
        // Not from here: this may be in the middle of a frame, over the very views that go.
        if (onFailed != null) bar.post(onFailed);
    }

    /** What the app says is behind the bar (see {@link BarBackdrop}); null for the host's views below it. */
    void setBackdrop(BarBackdrop backdrop) {
        if (behind == backdrop) return;
        if (behind != null) behind.owner = null;
        behind = backdrop;
        if (backdrop != null) backdrop.owner = this;
        glass.setBehind(backdrop);
        bottomBlur.setBehind(backdrop);
        if (topBlur != null) topBlur.setBehind(backdrop);
        snapshots.lookIn(backdrop != null ? backdrop.content() : null);
        wake();
    }

    private BarBackdrop behind;

    ViewGroup host() {
        return (ViewGroup) bar.getParent();
    }

    /** Asks for a frame, on which the glass is drawn again. */
    void backdropChanged() {
        bar.postInvalidateOnAnimation();
    }

    /** Something changed that no view behind the bar shows (a setting, the theme): redraw. */
    void refresh() {
        if (guard.broken()) return;
        wake();
        glass.recolor();
        bar.redraw();
        bar.invalidate();
        lens.invalidate();
        if (bottomBlur != null) bottomBlur.invalidate();
        if (topBlur != null) topBlur.invalidate();
    }

    /** A still preview that has settled: nothing it shows changes, so its frames are skipped. */
    private boolean frozen;

    void freeze(boolean frozen) {
        if (this.frozen == frozen) return;
        this.frozen = frozen;
        // A frozen preview draws nothing new: the glint mustn't redraw it either.
        lens.setTiltFrozen(frozen);
        if (!frozen) glass.invalidateSelf();
    }

    /** The app's own bars (not previews), for {@link #pauseReal}. */
    private static final java.util.Set<BarController> REAL =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /**
     * What covers the app right now (the settled settings menu): each a view of ours on a window
     * over it. Weak, and checked every frame (see {@link #pausedByCover}), so a cover that went
     * away without saying so (its window torn down with a recreated activity) can't keep the
     * bars paused.
     */
    private static final java.util.Set<View> COVERS =
            java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    /** This bar sat out its last frame for a cover (see {@link #pausedByCover}). */
    private boolean paused;

    /**
     * While something of ours covers the app completely (the settings menu, settled), its bar
     * has nothing to show anyone: it stops following what's behind it. {@code cover} is a view
     * of the covering window; covers can stack, and the last one gone wakes the bars, which
     * catch up on their next frame. A cover only pauses the bars of its own activity, and only
     * while it is attached and shown.
     */
    static void pauseReal(View cover, boolean pause) {
        if (cover == null) return;
        if (pause) {
            if (!COVERS.add(cover)) return;
            // The glint needs no sensor while nobody sees the bar.
            for (BarController c : new java.util.ArrayList<>(REAL)) {
                if (c.pausedByCover()) c.setPaused(true);
            }
            return;
        }
        if (!COVERS.remove(cover)) return;
        for (BarController c : new java.util.ArrayList<>(REAL)) {
            if (c.paused && !c.pausedByCover()) c.setPaused(false);
        }
    }

    /** Whether a live cover in this bar's activity hides it. Drops covers that have gone. */
    private boolean pausedByCover() {
        if (COVERS.isEmpty()) return false;
        android.app.Activity mine = activityOf(bar.getContext());
        boolean covered = false;
        for (java.util.Iterator<View> it = COVERS.iterator(); it.hasNext(); ) {
            View cover = it.next();
            if (cover == null) continue;
            if (!cover.isAttachedToWindow()) {
                it.remove();
                continue;
            }
            if (mine != null && activityOf(cover.getContext()) == mine && cover.isShown()) covered = true;
        }
        return covered;
    }

    private void setPaused(boolean paused) {
        if (this.paused == paused) return;
        this.paused = paused;
        lens.setTiltPaused(paused);
        if (!paused) wake();
    }

    static android.app.Activity activityOf(android.content.Context context) {
        while (context instanceof android.content.ContextWrapper) {
            if (context instanceof android.app.Activity) return (android.app.Activity) context;
            context = ((android.content.ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    /** Back from a pause: catch up on whatever changed behind the bar meanwhile. */
    private void wake() {
        forceFrames(WAKE_FRAMES);
        glass.invalidateSelf();
    }

    /**
     * The app's bar redraws its glass on the frames where what's behind it changed (see
     * onPreDraw). A few events (back from a pause, a relayout of ours) also redraw it for this
     * many frames after, for what moves on once they're done.
     */
    private static final int WAKE_FRAMES = 4;
    /** Frames still to redraw the glass on whether or not anything changed (see {@link #forceFrames}). */
    private int forcedFrames;

    private void forceFrames(int frames) {
        if (forcedFrames < frames) forcedFrames = frames;
    }

    /** Takes one sample of what's behind the bar once changes have stopped (see onPreDraw). */
    private final Runnable sampleLater = this::sampleSettled;
    private boolean samplePosted;
    /** When (uptime ms) something behind the bar last changed. */
    private long lastChange;
    /** A sample is taken this long after the last change. */
    private static final long SETTLED_SAMPLE_MS = 150;

    private void sampleSoon() {
        lastChange = android.os.SystemClock.uptimeMillis();
        if (samplePosted) return;
        samplePosted = true;
        bar.postDelayed(sampleLater, SETTLED_SAMPLE_MS);
    }

    private void sampleSettled() {
        samplePosted = false;
        if (guard.broken()) return;
        long since = android.os.SystemClock.uptimeMillis() - lastChange;
        if (since < SETTLED_SAMPLE_MS) {
            samplePosted = true;
            bar.postDelayed(sampleLater, SETTLED_SAMPLE_MS - since);
            return;
        }
        if (paused || !bar.isAttachedToWindow() || bar.getVisibility() != View.VISIBLE || lens.isOut()
                || styleSource.get().solid || turn != 0f) return;
        glass.getPill().round(sampleRect);
        // What the window shows now has the last change in it: the samples taken while it
        // changed copied the frame before.
        if (!sampler.sampleNow(sampleRect, dp(20))) {
            samplePosted = true;
            bar.postDelayed(sampleLater, 50);
        }
    }

    @Override
    public boolean onPreDraw() {
        // Every preview on a page hears every frame the page draws; a settled still sits them out.
        return frozen || guard.frame(this);
    }

    @Override
    public boolean there() {
        return host() != null;
    }

    @Override
    public boolean beforeFrame() {
        // One that's hidden (a preview's page put away, the garage's twin while there's no line, the
        // app's own container the bar stands in) shows nothing: invalidating its glass would only keep its window drawing empty frames.
        if (preview ? !bar.isShown() : !host().isShown()) {
            // Nor does the glint need the sensor there.
            lens.setTiltUnseen(true);
            return true;
        }
        if (!preview) {
            // Covered by the settled menu: nobody sees the bar. Checked every frame, so a cover
            // that went away without a word (its window torn down) never leaves it stopped.
            if (pausedByCover()) {
                setPaused(true);
                return true;
            }
            setPaused(false);
        }
        // The app's bar redraws its glass only on the frames where what's behind it changed (a
        // view below the bar invalidated, scrolled or moved). Invalidating it from here asks for
        // another frame, so doing it on frames where nothing changed would keep the window
        // drawing. Our own views (the lens, the bar's tint and glint, the edge blur) don't count:
        // they ask for their own frames. Checked before anything here invalidates.
        boolean live = true;
        boolean forced = true;
        boolean barDirty = false;
        if (!preview) {
            barDirty = bar.isDirty();
            forced = forcedFrames > 0;
            live = contentChanged(forced);
            if (forced) {
                forcedFrames--;
                live = true;
            }
        }
        relaidOut = false;
        enforce(live);
        // A solid bar shows nothing of what's behind it: no copies, redraws or sampling for it.
        boolean solid = styleSource.get().solid;
        // Nor does one that is slid off the screen: only the blur along the bottom stays.
        boolean seen = bar.getVisibility() == View.VISIBLE && !lens.isOut();
        lens.setTiltUnseen(!seen);
        if (bar.getVisibility() == View.VISIBLE && !preview && !solid) {
            // Copy the videos under the bar, its glass and lens (which pokes out above it) and
            // the edge blur, down to the bottom of the screen.
            ViewGroup parent = (ViewGroup) bar.getParent();
            float top = bar.getTop() + bar.getTranslationY() - dp(100);
            snapshotRegion.set(bar.getLeft(), top, bar.getRight(), Math.max(top, parent.getHeight() + bottomInset));
            if (turn != 0f) aroundBar(snapshotRegion);
            // A copy of a playing video changes every frame without the views knowing.
            if (!live && snapshots.copying(snapshotRegion)) {
                live = true;
                if (bottomBlur != null && bottomBlur.getVisibility() == View.VISIBLE) bottomBlur.invalidate();
            }
            if (live) snapshots.update(snapshotRegion);
        }
        if (seen && !solid && live) {
            // Content behind the bar may have changed this frame: record it again.
            glass.invalidateSelf();
        }
        // The solid bar's lens shows nothing of what's behind the bar, only the bar itself.
        lens.sync((live && !solid && seen) || barDirty);
        View tab = lens.selectedTabView();
        if (tab != lastTab) {
            boolean switched = lastTab != null && tab != null;
            lastTab = tab;
            if (switched && !preview) {
                // A new page is coming in: keep video copies off the render thread while it draws.
                SurfaceSnapshots.pauseCopies(SWITCH_COPY_PAUSE_MS);
            }
        }
        if (seen && !preview && !solid && live && turn == 0f) {
            glass.getPill().round(sampleRect);
            sampler.maybeSample(sampleRect, dp(20));
            // These samples copy the frame before this one: one more once it has settled.
            sampleSoon();
        }
        // A size or margin changed: the frames after it may still move things.
        if (relaidOut && !preview) forceFrames(WAKE_FRAMES);
        // A frame drawn now would still show the old layout. Skip it and draw once the new layout
        // is in; the cap keeps this from ever stalling drawing. A preview draws every frame, which
        // keeps a slider being dragged in step with the finger.
        return !skipped.skip(relaidOut && !preview);
    }

    /** The state of the views below the bar last frame (see {@link #contentChanged}). */
    private long contentState;

    /**
     * Whether what the glass shows may have changed since the last frame: a view below the bar
     * (the pages) was invalidated, scrolled or moved, or one came or went, or the bar itself
     * moved. Their positions and looks are compared too, as changing them doesn't mark the view
     * itself dirty. Only what was redrawn near the bar counts (see {@link ChangeWatch}).
     *
     * @param forced the frame is redrawn anyway: only keep the bookkeeping up to date
     */
    private boolean contentChanged(boolean forced) {
        ViewGroup parent = (ViewGroup) bar.getParent();
        int barIndex = parent.indexOfChild(bar);
        boolean changed = false;
        boolean dirty = false;
        long state = barIndex;
        for (int i = 0; i < barIndex && behind == null; i++) {
            View child = parent.getChildAt(i);
            if (child instanceof EdgeBlurView) continue;
            if (child.isDirty()) dirty = true;
            state = state * 31 + System.identityHashCode(child);
            state = state * 31 + child.getVisibility();
            state = state * 31 + child.getLeft();
            state = state * 31 + child.getTop();
            state = state * 31 + child.getRight();
            state = state * 31 + child.getBottom();
            state = state * 31 + Float.floatToIntBits(child.getTranslationX());
            state = state * 31 + Float.floatToIntBits(child.getTranslationY());
            state = state * 31 + Float.floatToIntBits(child.getAlpha());
            state = state * 31 + Float.floatToIntBits(child.getScaleX());
            state = state * 31 + Float.floatToIntBits(child.getScaleY());
        }
        // The bar moved over what's behind it (slid away by another patch, say): what shows through
        // it is somewhere else now.
        state = state * 31 + bar.getLeft();
        state = state * 31 + bar.getTop();
        state = state * 31 + Float.floatToIntBits(bar.getTranslationX());
        state = state * 31 + Float.floatToIntBits(bar.getTranslationY());
        // The glass, the lens poking out above it and the blur along the bottom of the screen.
        // All a solid bar shows of the page is that blur.
        float top = styleSource.get().solid ? parent.getHeight() : bar.getTop() + bar.getTranslationY() - dp(100);
        if (bottomBlur != null && bottomBlur.getVisibility() == View.VISIBLE) {
            top = Math.min(top, bottomBlur.getTop() + bottomBlur.getTranslationY());
        }
        watchRegion.set(0, top, parent.getWidth(), parent.getHeight() + bottomInset);
        if (turn != 0f) aroundBar(watchRegion);
        if (behind != null) {
            // The host may move over it, with the app's own container.
            parent.getLocationInWindow(location);
            state = (state * 31 + location[0]) * 31 + location[1];
            changed = behind.takeChange(parent, watchRegion);
        }
        if (state != contentState) {
            contentState = state;
            changed = true;
        }
        topLive = changed || forced;
        if (topLive) {
            contentWatch.markChanged();
            topWatch.markChanged();
            return true;
        }
        if (!dirty) return false;
        if (topEdge > 0 && topBlur != null) {
            watchRegion.bottom = topBlur.getHeight();
            watchRegion.top = 0;
            watchRegion.left = 0;
            watchRegion.right = parent.getWidth();
            topLive = topWatch.changed(parent, 0, barIndex, watchRegion, null);
            watchRegion.set(0, top, parent.getWidth(), parent.getHeight() + bottomInset);
            if (turn != 0f) aroundBar(watchRegion);
        }
        return contentWatch.changed(parent, 0, barIndex, watchRegion, null);
    }

    /** What changed near the bar (see {@link #contentChanged}). */
    private final ChangeWatch contentWatch = new ChangeWatch();
    /** The same at the screen's top, looked at only while there's a band there. */
    private final ChangeWatch topWatch = new ChangeWatch();
    private boolean topLive;
    private final android.graphics.RectF watchRegion = new android.graphics.RectF();
    /** @param live whether what's behind the bar may have changed this frame (see onPreDraw) */
    private void enforce(boolean live) {
        boolean dark = isDark();
        glass.setDark(dark);
        bar.setDark(dark);
        updateSystemBarInsets();
        enforceSide();
        enforceGeometry();
        placeAtSide();
        stepSide();
        // Before the blur, so it sees this frame's slide.
        lens.applyScrollHide();
        enforceEdgeBlur(live, dark);
        enforceTopEdge(dark);
    }

    /** The band behind the status bar and that one's height, for an app that asked for it: else null and 0. */
    private EdgeBlurView topBlur;
    private int topEdge;
    private static final long TOP_FADE_MS = 150;

    void setTopEdge(int statusBar) {
        if (topEdge == statusBar || preview) return;
        topEdge = statusBar;
        if (topBlur == null) {
            topBlur = new EdgeBlurView(bar.getContext(), density, true);
            topBlur.guard = guard;
            topBlur.setBehind(behind);
            topBlur.setAlpha(0f);
            topBlur.setVisibility(View.GONE);
            host().addView(topBlur, host().indexOfChild(bottomBlur),
                    new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, Gravity.TOP));
        }
        topBlur.animate().cancel();
        if (statusBar > 0) {
            topBlur.setVisibility(View.VISIBLE);
            topBlur.animate().alpha(1f).setDuration(TOP_FADE_MS).withEndAction(null);
        } else {
            topBlur.animate().alpha(0f).setDuration(TOP_FADE_MS).withEndAction(() -> topBlur.setVisibility(View.GONE));
        }
        forceFrames(WAKE_FRAMES);
    }

    private void enforceTopEdge(boolean dark) {
        if (topBlur == null || topBlur.getVisibility() != View.VISIBLE) return;
        BarStyle style = styleSource.get();
        topBlur.setLip(style.edgeOnly);
        topBlur.setPlain(!style.frostedEdge || style.lightweight);
        topBlur.setDark(dark, BarKit.app().page(dark));
        // On its way out it keeps the height it had.
        int height = topEdge > 0 ? topEdge + topBlur.tailPx() : topBlur.getLayoutParams().height;
        if (topBlur.getLayoutParams().height != height) {
            topBlur.getLayoutParams().height = height;
            topBlur.requestLayout();
            relaidOut = true;
        }
        // Without the blur nothing in it is the page's.
        if (topLive && style.frostedEdge && !style.lightweight) topBlur.invalidate();
    }

    private android.view.WindowInsets reachInsets;
    private int reach;
    /** The room below the host its parents were last let draw in. */
    private int unclippedFor;

    /**
     * Where the bar's parent stops above the navigation bar, measures that gap (0 where the
     * parent, or the window itself, reaches as far as it can).
     */
    private void updateSystemBarInsets() {
        // A preview sits inside a page, never on the navigation bar. Moving (a page zooming in)
        // it can pass near the screen bottom, and unclipping its parents then lets their
        // scrolling content draw outside them.
        if (preview) {
            bottomInset = 0;
            return;
        }
        ViewGroup parent = (ViewGroup) bar.getParent();
        android.view.WindowInsets insets = bar.getRootWindowInsets();
        if (insets == null || parent.getHeight() == 0) return;
        // The same object until something about them changes, and reading them makes new ones.
        if (insets != reachInsets) {
            reachInsets = insets;
            reach = navigationReach(insets);
        }
        int navBottom = reach;
        placeAtRest(parent);
        int slack = dp(4);
        int bottom = bar.getRootView().getHeight() - (location[1] + parent.getHeight());
        int newBottom = navBottom > 0 && bottom > 0 && bottom <= navBottom + slack ? bottom : 0;
        // Only the blur and the docked bar go on below the host at rest: else its parents are left as they are.
        if (newBottom > 0 && newBottom != unclippedFor && (edgeBlurs() || !floats())) {
            unclippedFor = newBottom;
            unclipBelow(parent);
        }
        bottomInset = newBottom;
    }

    /**
     * Where {@code view} is laid out in its window, into {@link #location}: without the slides of what holds
     * it. A container the app slides away keeps the bar in it as it was.
     */
    private void placeAtRest(View view) {
        int x = 0, y = 0;
        for (View v = view; v != null; ) {
            x += v.getLeft();
            y += v.getTop();
            if (!(v.getParent() instanceof View)) break;
            v = (View) v.getParent();
            x -= v.getScrollX();
            y -= v.getScrollY();
        }
        location[0] = x;
        location[1] = y;
    }

    /** How far up from the screen's bottom an app may end its pages to keep clear of the navigation area. */
    static int navigationReach(android.view.WindowInsets insets) {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.R) {
            return insets.getSystemWindowInsetBottom();
        }
        int nav = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
        int gestures = insets.getInsets(android.view.WindowInsets.Type.mandatorySystemGestures()).bottom;
        int tappable = insets.getInsets(android.view.WindowInsets.Type.tappableElement()).bottom;
        return Math.max(nav, Math.max(gestures, tappable));
    }

    /** Lets the bar's container draw below its parents' bounds, down to the screen bottom. */
    private void unclipBelow(ViewGroup view) {
        int screenBottom = view.getRootView().getHeight();
        for (android.view.ViewParent p = view; p instanceof ViewGroup; p = p.getParent()) {
            ViewGroup g = (ViewGroup) p;
            if (g.getClipChildren()) g.setClipChildren(false);
            if (g.getClipToPadding()) g.setClipToPadding(false);
            g.getLocationInWindow(location);
            if (location[1] + g.getHeight() >= screenBottom) break;
        }
    }

    private void enforceEdgeBlur(boolean live, boolean dark) {
        // Layout height, not the hide translation and not the shrunk scale: the blur stays where
        // it is while the bar slides off. Edge only: a lip at the bottom of the screen instead.
        BarStyle style = styleSource.get();
        bottomBlur.setLip(style.edgeOnly);
        bottomBlur.setPlain(style.lightweight);
        // A solid bar copies no videos: they stay sharp holes for a strip it mostly covers.
        bottomBlur.setSnapshots(style.solid ? null : snapshots);
        int height = style.edgeOnly ? bottomBlur.lipPx() : bar.getHeight() + bottomInset + bottomBlur.extraTop;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bottomBlur.getLayoutParams();
        if (lp.height != height || lp.bottomMargin != -bottomInset) {
            lp.height = height;
            lp.bottomMargin = -bottomInset;
            bottomBlur.setLayoutParams(lp);
            relaidOut = true;
        }
        // The previews' pages are the kit's own.
        bottomBlur.setDark(dark, preview ? 0 : BarKit.app().page(dark));
        boolean shown = bar.getVisibility() == View.VISIBLE && bar.getHeight() > 0 && edgeBlurs() && turn == 0f;
        if (shown && !preview) unclipAbove(height - bottomInset);
        int visibility = shown ? View.VISIBLE : View.GONE;
        if (bottomBlur.getVisibility() != visibility) bottomBlur.setVisibility(visibility);
        float alpha = bar.getAlpha() * edgeAmount;
        if (bottomBlur.getAlpha() != alpha) bottomBlur.setAlpha(alpha);
        // Records what's behind it again, like the glass: only while that may have changed.
        if (shown && live && !style.lightweight) bottomBlur.invalidate();
    }

    /** How high the blur was when the parents that end below its top were last let draw above themselves. */
    private int unclippedAbove, unclippedHost;
    private View unclippedIn;

    /** In a host only as high as the bar, the blur ({@code height} px from its bottom) is drawn over what's above it. */
    private void unclipAbove(int height) {
        if (height == unclippedAbove && bar.getParent() == unclippedIn && unclippedIn.getHeight() == unclippedHost) return;
        unclippedAbove = height;
        unclippedIn = (View) bar.getParent();
        unclippedHost = unclippedIn.getHeight();
        int bottom = unclippedHost;
        for (android.view.ViewParent p = bar.getParent(); p instanceof ViewGroup && bottom < height; p = p.getParent()) {
            ViewGroup g = (ViewGroup) p;
            if (g.getClipChildren()) g.setClipChildren(false);
            if (g.getClipToPadding()) g.setClipToPadding(false);
            // From here on, the same line in the parent's place.
            bottom += g.getTop();
        }
    }

    /** Whether the app has the pages blur towards the screen's bottom behind the bar, where the user wants it. */
    private boolean edgeBlur = true;

    /** Whether anything the bar draws shows what's behind it. */
    boolean showsBackdrop() {
        return bar.getVisibility() == View.VISIBLE && (!styleSource.get().solid || edgeBlurs());
    }

    private boolean edgeBlurs() {
        return edgeBlur && styleSource.get().frostedEdge;
    }

    /** How far above the bar that blur reaches, in px, 0 without it. */
    int edgeBlurAbove() {
        // The lip is lower than the bar.
        return edgeBlurs() && !styleSource.get().edgeOnly ? bottomBlur.extraTop - bottomBlur.clearPx() : 0;
    }

    /** That blur reaches at most {@code px} above the bar. */
    void setEdgeRoom(int px) {
        bottomBlur.setClear(bottomBlur.extraTop - px);
    }

    /** How much of the blur shows, 0 to 1 (see {@link FloatingBar#setEdgeAmount}). */
    private float edgeAmount = 1f;

    void setEdgeAmount(float amount) {
        edgeAmount = Math.max(0f, Math.min(1f, amount));
    }

    void setEdgeBlur(boolean on) {
        if (edgeBlur == on) return;
        edgeBlur = on;
        // Measured again: with it back, the parents it is drawn over may have to be unclipped.
        bottomInset = unclippedFor = unclippedAbove = 0;
        refresh();
    }

    // region The button beside the bar

    /** Made for the first button an app gives: without one, nothing of this runs. */
    private SideButton side;
    private BarSide sideAsked;
    private boolean sideFits;
    /** What the button takes of the bar's width, as last laid out. */
    private int appliedRoom;

    /** What the bar leaves free at its right end for something of the app's, px (see {@link FloatingBar#setRoom}). */
    private int room, appliedBeside;

    void setRoom(int px) {
        if (room == px) return;
        room = bar.room = lens.room = px;
        lens.expressive().setDockedRoom(px);
        appliedForWidth = -1;
        glass.invalidateSelf();
    }

    /** What a tab takes in a bar that is as wide as its tabs need. */
    private static final int FIT_TAB_DP = 80;
    private boolean fit;
    private int appliedFitTabs;

    void setFit(boolean on) {
        if (fit == on) return;
        fit = on;
        appliedForWidth = -1;
        glass.invalidateSelf();
    }

    /** How much of the way to that width it goes: a demo moves it there and back. */
    private float fitBy = 1f;

    void fitBy(float amount) {
        if (fitBy == amount) return;
        fitBy = amount;
        appliedForWidth = -1;
        glass.invalidateSelf();
        bar.postInvalidateOnAnimation();
    }

    private int shownTabs() {
        int tabs = 0;
        for (int i = 0; i < bar.getChildCount(); i++) if (bar.getChildAt(i).getVisibility() == View.VISIBLE) tabs++;
        return tabs;
    }

    /** From the bar's end to the edge it is measured from, were {@code room} px beside it taken: see {@link FloatingBar#margin}. */
    int marginWith(int room) {
        BarStyle style = styleSource.get();
        int usable = bar.getWidth() - Math.max(0, clearLeft) - Math.max(0, clearRight) - (style.docked() ? 0 : room);
        if (bar.getWidth() <= 0 || style.docked()) return 0;
        return margin(style, usable, style.expressive == ExpressiveLayout.NONE ? 0
                : lens.expressive().widthIn(style, usable));
    }

    /** @param expressive how wide the Expressive bar wants to be, 0 for another */
    private int margin(BarStyle style, int usable, int expressive) {
        if (expressive > 0) return Math.max(0, (usable - expressive) / 2);
        int margin = dp(style.sideMarginDp);
        if (fit && !style.docked()) {
            int wanted = shownTabs() * dp(FIT_TAB_DP) + 2 * dp(style.tabInsetDp);
            margin += Math.round(fitBy * Math.max(0, (usable - wanted) / 2 - margin));
        }
        int maxPill = turn != 0f ? sideLength : dp(MAX_PILL_WIDTH_DP);
        return usable - 2 * margin > maxPill ? (usable - maxPill) / 2 : margin;
    }

    void setSide(BarSide asked, boolean still) {
        if (asked == null && side == null) return;
        if (side == null) {
            side = new SideButton(density);
            glass.setSide(side);
            lens.side = side;
        }
        sideAsked = asked;
        sideStill = still;
        glass.invalidateSelf();
        bar.postInvalidateOnAnimation();
    }

    private boolean sideStill;

    boolean hasRoomForSide() {
        return side == null ? !styleSource.get().docked() : sideFits;
    }

    boolean side(android.graphics.RectF into) {
        if (side == null || !side.wanted() || !side.visible() || bar.getVisibility() != View.VISIBLE) return false;
        glass.getPill();
        into.set(side.place);
        SideBar.toParent(bar, into);
        return true;
    }

    /** What the button takes of the width of a bar {@code alone} px wide once it's there: 0 for none. */
    private int sideRoom(BarStyle style, int pill, int usable, int alone) {
        if (side == null) return 0;
        side.left = bar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        int room = Math.round(side.room(pill)), tabs = 0;
        for (int i = 0; i < bar.getChildCount(); i++) if (bar.getChildAt(i).getVisibility() == View.VISIBLE) tabs++;
        float beside = style.expressive == ExpressiveLayout.NONE ? alone - room
                : Math.min(alone, lens.expressive().available(style, usable) - room);
        sideFits = tabs > 0 && !style.docked()
                && (beside - 2 * dp(style.tabInsetDp)) / tabs >= SideButton.LEAST_TAB_DP * density;
        // Hidden or not laid out yet, there's nobody to show the way to.
        side.want(sideFits ? sideAsked : null, bar.getContext(), sideStill || !bar.isShown());
        side.beside = beside;
        return side.wanted() ? room : 0;
    }

    /** Before a frame: the button moves on, and the bar with it. */
    private void stepSide() {
        if (side == null || !side.step()) return;
        // What's behind the bar is the same: only the shape changes.
        glass.invalidateLook();
        bar.invalidateOutline();
        bar.postInvalidateOnAnimation();
    }

    // endregion

    /** Takes the bar and what's beside it over to another host in the same window, as they are. */
    void moveTo(ViewGroup host) {
        ViewGroup from = host();
        View[] all = {topBlur, bottomBlur, bar, lens};
        for (View v : all) if (v != null) from.removeView(v);
        for (View v : all) if (v != null) host.addView(v);
        if (host.getClipChildren()) host.setClipChildren(false);
        bottomInset = unclippedFor = unclippedAbove = 0;
        clearLeft = clearRight = clearBottom = appliedForWidth = -1;
        wake();
    }

    /** Light or dark regardless of the app; null to follow it. */
    void forceDark(Boolean dark) {
        if (java.util.Objects.equals(forcedDark, dark)) return;
        forcedDark = dark;
        bar.invalidate();
        // Recorded on the other base color.
        glass.invalidateSelf();
        forceFrames(WAKE_FRAMES);
    }

    private Boolean forcedDark;

    void setOverMedia(boolean overMedia) {
        glass.setOverMedia(overMedia);
    }

    private boolean isDark() {
        return forcedDark != null ? forcedDark : BarKit.app().dark(bar.getContext());
    }

    /** The bar's shape in its view while nothing is pressed or shrunk. */
    android.graphics.RectF restingPill() {
        return glass.getFullPill();
    }

    /** How much room the bar takes at its parent's bottom, in px: its own height, with its gap. */
    int reserved() {
        if (turn != 0f) return 0;
        return appliedHeight > 0 ? appliedHeight : restingHeight(styleSource.get(), density, preview);
    }

    /** The bar's height with its gap, over a host that ends above the navigation bar. */
    static int restingHeight(BarStyle style, float density, boolean preview) {
        // The pill is the bar less its bottom padding, and never lower than its tabs.
        return gap(style, density, preview)
                + Dims.dp(density, Math.max(style.heightDp, BarView.HEIGHT_DP));
    }

    private static int gap(BarStyle style, float density, boolean preview) {
        if (preview || !BarKit.app().padsBelow()) return Dims.dp(density, style.bottomGapDp);
        return style.docked() ? 0 : Dims.dp(density, BarSettings.BOTTOM_LIFT.get());
    }

    float size() {
        return glass.currentScale();
    }

    float wholeHeight() {
        return glass.getFullPill().height();
    }

    /** The bar's shape right now, in its host's coordinates. */
    void bounds(android.graphics.RectF into) {
        into.set(glass.getPill());
        SideBar.toParent(bar, into);
    }

    boolean floats() {
        return !styleSource.get().docked();
    }

    // region At the side

    /** The app wants the bar at the side of a wide screen (see {@link FloatingBar#setAtSide}). */
    private boolean atSide;
    /** How far the bar is turned while it stands there (see {@link SideBar}), 0 at the bottom. */
    private float turn;
    /** How long the standing bar may be, in px. */
    private int sideLength;
    /** How far the system bars and the cutout reach into the bar's host: left, top, right, bottom. */
    private final int[] sideInsets = new int[4];
    private final float[] sidePivot = new float[2];

    void setAtSide(boolean on) {
        if (atSide == on) return;
        atSide = on;
        bar.postInvalidateOnAnimation();
    }

    /** Whether the bar stands or lies now: a fold, a split screen, the style or the app can change it at any time. */
    private void enforceSide() {
        boolean stand = atSide && styleSource.get().expressive == ExpressiveLayout.NONE
                && (preview || bar.getResources().getConfiguration().smallestScreenWidthDp >= SideBar.WIDE_DP);
        float want = stand ? SideBar.turn(bar.getLayoutDirection() == View.LAYOUT_DIRECTION_RTL) : 0f;
        if (want != turn) {
            turn = want;
            // Where Hide had it, before the pivot goes.
            lens.setTurn(want);
            lens.applyScrollHide();
            bar.setRotation(want);
            if (!stand) SideBar.pivotBack(bar);
            // Nothing of the page is behind it there.
            if (stand) glass.setBackdropLuminance(-1f);
            appliedForWidth = -1;
            relaidOut = true;
        }
        bar.turnTabs(-want);
        if (!stand) return;
        ViewGroup parent = (ViewGroup) bar.getParent();
        readSideInsets(parent);
        int length = Math.min(dp(MAX_PILL_WIDTH_DP), parent.getHeight() - sideInsets[1] - sideInsets[3]
                - 2 * dp(styleSource.get().sideMarginDp));
        if (length != sideLength) {
            sideLength = length;
            appliedForWidth = -1;
        }
    }

    private void readSideInsets(ViewGroup parent) {
        if (preview) return;
        android.view.WindowInsets insets = bar.getRootWindowInsets();
        if (insets == null) return;
        int left, top, right, bottom;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.graphics.Insets i = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout());
            left = i.left;
            top = i.top;
            right = i.right;
            bottom = i.bottom;
        } else {
            left = insets.getStableInsetLeft();
            top = insets.getStableInsetTop();
            right = insets.getStableInsetRight();
            bottom = insets.getStableInsetBottom();
        }
        View root = bar.getRootView();
        placeAtRest(parent);
        sideInsets[0] = Math.max(0, left - location[0]);
        sideInsets[1] = Math.max(0, top - location[1]);
        sideInsets[2] = Math.max(0, right - (root.getWidth() - location[0] - parent.getWidth()));
        sideInsets[3] = Math.max(0, bottom - (root.getHeight() - location[1] - parent.getHeight()));
    }

    /** Turns the bar and the lens over it into place: the middle of the bar's bottom at the middle of the edge. */
    private void placeAtSide() {
        if (turn == 0f || bar.getWidth() <= 0) return;
        ViewGroup parent = (ViewGroup) bar.getParent();
        boolean right = turn < 0f;
        int top = sideInsets[1], bottom = parent.getHeight() - sideInsets[3];
        int tx = (right ? parent.getWidth() - sideInsets[2] : sideInsets[0]) - bar.getLeft();
        int ty = (top + bottom) / 2 - bar.getTop();
        // On whole pixels, or every icon would be a little soft.
        int middle = bar.getWidth() / 2;
        if (((tx + bar.getHeight() + ty - middle) & 1) != 0) ty++;
        SideBar.pivot(middle, bar.getHeight(), tx, ty, right, sidePivot);
        if (bar.getPivotX() != sidePivot[0] || bar.getPivotY() != sidePivot[1]) {
            bar.setPivotX(sidePivot[0]);
            bar.setPivotY(sidePivot[1]);
            forceFrames(WAKE_FRAMES);
        }
        // The lens is the bar's size and extraTop, half of it on each side (see GlassLens.sync).
        float lensY = sidePivot[1] + lens.extraTop / 2f;
        if (lens.getPivotX() != sidePivot[0]) lens.setPivotX(sidePivot[0]);
        if (lens.getPivotY() != lensY) lens.setPivotY(lensY);
    }

    /** The page's room for the bar beside it, 0 while it lies: the bar with its gap, and that gap again. */
    int beside() {
        return turn == 0f ? 0 : sideInsets[turn < 0f ? 2 : 0] + (appliedHeight > 0 ? appliedHeight : restingHeight(styleSource.get(), density, preview)) + dp(styleSource.get().bottomGapDp);
    }

    /** What's around the standing bar, in its host's coordinates. */
    private void aroundBar(android.graphics.RectF out) {
        out.set(glass.around());
        SideBar.toParent(bar, out);
        out.inset(-dp(24), -dp(24));
    }

    // endregion

    private void enforceGeometry() {
        int width = bar.getWidth();
        if (width <= 0) return;
        // Its place comes from its size, which Android only tells it as it is first drawn: too late for the
        // shadow, the selection and the first frame.
        glass.setBounds(0, 0, width, bar.getHeight());
        BarStyle style = styleSource.get();
        if (style.version != appliedStyleVersion) {
            appliedStyleVersion = style.version;
            // Only a size or margin needs the padding again. A preview dragging a slider makes a
            // new version every frame, and a needless relayout would throw that frame away.
            long geometry = ((long) style.sideMarginDp << 48) ^ ((long) style.tabInsetDp << 32)
                    ^ ((long) style.bottomGapDp << 16) ^ style.heightDp ^ ((long) style.expressive << 56);
            if (geometry != appliedGeometry) {
                appliedGeometry = geometry;
                appliedForWidth = -1;
            }
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                // 3dp at the default 50%; the lens stays just above the bar.
                float elevation = 6f * density * style.shadow;
                bar.setElevation(elevation);
                lens.setElevation(elevation + 0.1f);
                bar.invalidateOutline();
            }
        }
        measureClear();

        int gap = gap(style, density, preview);
        int want = clearBottom + restingHeight(style, density, preview);
        int pill = want - clearBottom - gap;
        if (appliedHeight != want) {
            appliedHeight = want;
            appliedForWidth = -1;
            ViewGroup.LayoutParams lp = bar.getLayoutParams();
            lp.height = want;
            bar.setLayoutParams(lp);
            ViewGroup.LayoutParams lensLp = lens.getLayoutParams();
            lensLp.height = want + lens.extraTop;
            lens.setLayoutParams(lensLp);
            relaidOut = true;
        }

        // The docked bar goes on under what's beside its tabs; the others end before it.
        int beside = style.docked() ? 0 : room;
        int usable = width - clearLeft - clearRight - beside;
        // The Expressive bars are as wide as their tabs need, which can change with them.
        int expressiveWidth = style.expressive == ExpressiveLayout.NONE ? 0
                : lens.expressive().width(style, usable);
        if (expressiveWidth != appliedExpressiveWidth) {
            appliedExpressiveWidth = expressiveWidth;
            appliedForWidth = -1;
        }
        int fitTabs = fit ? shownTabs() : 0;
        if (fitTabs != appliedFitTabs) {
            appliedFitTabs = fitTabs;
            appliedForWidth = -1;
        }
        int margin = margin(style, usable, expressiveWidth);
        int button = sideRoom(style, pill, usable, usable - 2 * margin);
        boolean sideMoved = button != appliedRoom && appliedForWidth == width || room != appliedBeside;
        if (button != appliedRoom) {
            appliedRoom = button;
            appliedForWidth = -1;
        }
        appliedBeside = room;
        if (appliedForWidth == width) return;
        appliedForWidth = width;
        if (!preview && style.frostedEdge) checkWidth();

        int inner = dp(style.tabInsetDp);
        int grow = pill - dp(BarView.HEIGHT_DP);
        glass.setPillInsets(clearLeft + margin, clearRight + beside + margin, clearBottom + gap);
        int left = clearLeft + margin + inner, right = clearRight + room + margin + inner;
        if (button > 0) {
            // The tabs are laid out for where the button will be, and drawn on their way there (see GlassLens).
            int start = Math.round((usable - side.beside - button) / 2f), end = start + button;
            left = clearLeft + inner + (side.left ? end : start);
            right = clearRight + beside + inner + (side.left ? start : end);
        }
        int top = grow / 2, bottom = clearBottom + gap + (grow - grow / 2);
        if (bar.getPaddingLeft() != left || bar.getPaddingTop() != top || bar.getPaddingRight() != right
                || bar.getPaddingBottom() != bottom) {
            bar.setPadding(left, top, right, bottom);
            if (sideMoved && bar.getWidth() == width && bar.getHeight() > 0) {
                // At once: a host that lays out its views only as it draws would show the tabs for a frame where
                // they're going to be.
                bar.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(bar.getHeight(), View.MeasureSpec.EXACTLY));
                bar.layout(bar.getLeft(), bar.getTop(), bar.getRight(), bar.getBottom());
            } else {
                relaidOut = true;
            }
        }
        bar.invalidateOutline();
    }

    /** The blur ends where the host does. Looked at only as the bar is laid out anew. */
    private void checkWidth() {
        View host = (View) bar.getParent();
        int missing = host.getRootView().getWidth() - host.getWidth();
        if (missing > 0 && missing != toldMissing) {
            android.util.Log.w(BarKit.TAG, "The bar's host is " + missing + " px narrower than its window: "
                    + "the frosted edge doesn't reach the screen's sides");
        }
        toldMissing = missing;
    }

    private int toldMissing;
    private android.view.WindowInsets clearInsets;
    private int insetLeft, insetRight, nav;

    private void readClear(android.view.WindowInsets insets) {
        clearInsets = insets;
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            android.graphics.Insets i = insets.getInsets(android.view.WindowInsets.Type.systemBars()
                    | android.view.WindowInsets.Type.displayCutout());
            insetLeft = i.left;
            insetRight = i.right;
            nav = insets.getInsets(android.view.WindowInsets.Type.navigationBars()).bottom;
        } else {
            insetLeft = insets.getStableInsetLeft();
            insetRight = insets.getStableInsetRight();
            nav = insets.getStableInsetBottom();
        }
    }

    /** What the bar has to keep clear of: the navigation bar under it, and in landscape a bar or a cutout beside it. */
    private void measureClear() {
        // Standing, it's kept clear of all that by where it's put (see placeAtSide).
        android.view.WindowInsets insets = preview || turn != 0f ? null : bar.getRootWindowInsets();
        int left = 0, right = 0, bottom = 0;
        if (insets != null) {
            if (insets != clearInsets) readClear(insets);
            // Where its parent is, without any slide of the bar's own.
            View parent = (View) bar.getParent();
            placeAtRest(parent);
            View root = bar.getRootView();
            left = Math.max(0, insetLeft - location[0]);
            right = Math.max(0, insetRight - (root.getWidth() - location[0] - parent.getWidth()));
            bottom = Math.max(0, location[1] + parent.getHeight() - (root.getHeight() - nav));
        }
        if (left == clearLeft && right == clearRight && bottom == clearBottom) return;
        clearLeft = left;
        clearRight = right;
        clearBottom = bottom;
        appliedForWidth = -1;
    }

    private int dp(int value) {
        return Dims.dp(density, value);
    }
}
