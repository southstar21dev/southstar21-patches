package app.southstar21.extension.instagram.liquidglass;

import android.app.Activity;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import app.southstar21.extension.instagram.Health;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.WeakHashMap;

/**
 * Material 3 Expressive on Instagram's own buttons: tonal shapes behind the ones in the header and
 * the ones beside a reel. Only backgrounds are set, on views that have none, and taken away again
 * when the style changes. It looks for the buttons after a layout or, for the next reel, a scroll,
 * a few times a second at most; a screen that holds still costs nothing.
 */
final class ExpressiveScreen implements ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnScrollChangedListener {
    private static final Health.Feature FEATURE = Health.feature("Navigation bar", "Expressive buttons");
    private static final long EVERY_MS = 150;
    private static final float HEADER_BUTTON_DP = 40, REEL_BUTTON_DP = 40;

    private static final WeakHashMap<Activity, ExpressiveScreen> watched = new WeakHashMap<>();

    private final WeakReference<Activity> activity;
    private final View decor;
    private final float density;
    private final int[] headers, containers, buttons;
    private final int pagerId, reelButtonsId;
    private final ArrayList<WeakReference<View>> dressed = new ArrayList<>();
    private WeakReference<View> pager;
    private ExpressiveColors header, reels;
    private long lookedAt;
    private boolean waiting, failed;
    private final Runnable look = this::look;

    /** Starts watching an activity's window. Safe to call repeatedly. */
    static void watch(Activity activity) {
        if (watched.containsKey(activity)) return;
        ExpressiveScreen s = new ExpressiveScreen(activity);
        watched.put(activity, s);
        s.decor.getViewTreeObserver().addOnGlobalLayoutListener(s);
        s.decor.getViewTreeObserver().addOnScrollChangedListener(s);
    }

    private ExpressiveScreen(Activity activity) {
        this.activity = new WeakReference<>(activity);
        decor = activity.getWindow().getDecorView();
        Resources res = activity.getResources();
        density = res.getDisplayMetrics().density;
        headers = new int[]{id(res, "main_feed_action_bar"), id(res, "explore_action_bar")};
        containers = new int[]{id(res, "action_bar_buttons_container_left"), id(res, "action_bar_buttons_container_right")};
        buttons = new int[]{id(res, "explore_action_bar_secondary_button_stub"), id(res, "explore_action_bar_right_button_stub")};
        pagerId = id(res, "clips_viewer_view_pager");
        reelButtonsId = id(res, "clips_ufi_component");
    }

    private int id(Resources res, String name) {
        int id = res.getIdentifier(name, "id", "com.instagram.android");
        return id != 0 ? id : res.getIdentifier(name, "id", decor.getContext().getPackageName());
    }

    @Override
    public void onGlobalLayout() {
        soon();
    }

    @Override
    public void onScrollChanged() {
        // Only the next reel comes in without a layout of the whole window.
        View p = pager == null ? null : pager.get();
        if (p != null && p.isShown()) soon();
    }

    private void soon() {
        if (failed || waiting) return;
        long wait = lookedAt + EVERY_MS - SystemClock.uptimeMillis();
        if (wait <= 0) {
            // Before this frame is drawn, so a new page never shows without them.
            look();
        } else {
            waiting = true;
            decor.postDelayed(look, wait);
        }
    }

    private void look() {
        waiting = false;
        Activity a = activity.get();
        if (failed || a == null || a.isDestroyed()) return;
        lookedAt = SystemClock.uptimeMillis();
        try {
            boolean onHeader = InstagramStyle.expressive(InstagramStyle.HEADER);
            boolean onReels = InstagramStyle.expressiveReels();
            if (!onHeader && !onReels) {
                release();
                return;
            }
            if (onHeader) {
                boolean dark = (a.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                        == Configuration.UI_MODE_NIGHT_YES;
                header = ExpressiveColors.now(a, dark);
                for (int id : headers) header(id);
            }
            if (onReels) {
                // Their icons are white in both themes.
                reels = ExpressiveColors.now(a, true);
                reels();
            }
        } catch (Throwable t) {
            failed = true;
            release();
            Health.report(FEATURE, t);
        }
    }

    private void header(int id) {
        View h = id == 0 ? null : decor.findViewById(id);
        if (h == null || !h.isShown()) return;
        for (int i = 0; i < containers.length; i++) {
            View c = containers[i] == 0 ? null : h.findViewById(containers[i]);
            if (!(c instanceof ViewGroup)) continue;
            // What makes something is a rounded square, the rest is round.
            for (int n = 0; n < ((ViewGroup) c).getChildCount(); n++) button(((ViewGroup) c).getChildAt(n), i == 0);
        }
        for (int b : buttons) button(b == 0 ? null : h.findViewById(b), false);
    }

    private void button(View v, boolean square) {
        if (v == null || v.getVisibility() != View.VISIBLE || v.getWidth() == 0) return;
        // A button with words, or a badge as wide as the bar, isn't one of these.
        if (v.getWidth() > 72 * density) return;
        int color = square ? header.primaryContainer : header.secondaryContainer;
        Drawable now = v.getBackground();
        if (now instanceof ExpressiveTile) {
            ((ExpressiveTile) now).setColor(color);
            return;
        }
        if (now != null) return;
        float size = HEADER_BUTTON_DP * density;
        dress(v, new ExpressiveTile(color, size, square ? 14 * density : size / 2f, (square ? 8 : 12) * density, null));
    }

    private void reels() {
        if (pagerId == 0 || reelButtonsId == 0) return;
        View p = pager == null ? null : pager.get();
        if (p == null || !p.isAttachedToWindow() || !p.isShown()) {
            p = decor.findViewById(pagerId);
            pager = p == null ? null : new WeakReference<>(p);
        }
        if (!(p instanceof ViewGroup) || !p.isShown()) return;
        View list = ((ViewGroup) p).getChildCount() > 0 ? ((ViewGroup) p).getChildAt(0) : null;
        if (!(list instanceof ViewGroup)) return;
        // The reel on screen and the ones kept ready beside it.
        for (int i = 0; i < ((ViewGroup) list).getChildCount(); i++) {
            View column = ((ViewGroup) list).getChildAt(i).findViewById(reelButtonsId);
            if (column == null) continue;
            Drawable now = column.getBackground();
            if (now instanceof Discs) ((Discs) now).setColors(reels);
            else if (now == null) dress(column, new Discs((ViewGroup) column, reelButtonsId, density, reels));
        }
    }

    private void dress(View v, Drawable d) {
        int l = v.getPaddingLeft(), t = v.getPaddingTop(), r = v.getPaddingRight(), b = v.getPaddingBottom();
        v.setBackground(d);
        v.setPadding(l, t, r, b);
        for (int i = dressed.size() - 1; i >= 0; i--) if (dressed.get(i).get() == null) dressed.remove(i);
        dressed.add(new WeakReference<>(v));
    }

    private void release() {
        for (WeakReference<View> ref : dressed) {
            View v = ref.get();
            if (v != null && (v.getBackground() instanceof ExpressiveTile || v.getBackground() instanceof Discs)) {
                v.setBackground(null);
            }
        }
        dressed.clear();
    }

    /**
     * The discs behind a reel's buttons, all drawn by the column they're in: the buttons
     * themselves are Instagram's to reuse, and none of them is touched.
     */
    private static final class Discs extends Drawable {
        private final WeakReference<ViewGroup> column;
        private final int columnId;
        private final float density;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private int color;

        Discs(ViewGroup column, int columnId, float density, ExpressiveColors colors) {
            this.column = new WeakReference<>(column);
            this.columnId = columnId;
            this.density = density;
            color = colors.secondaryContainer;
        }

        void setColors(ExpressiveColors colors) {
            if (color == colors.secondaryContainer) return;
            color = colors.secondaryContainer;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            ViewGroup c = column.get();
            // Reused by Instagram for something else.
            if (c == null || c.getId() != columnId) return;
            paint.setColor(color);
            discs(canvas, c, 0f, 0f, 0);
        }

        private void discs(Canvas canvas, ViewGroup g, float x, float y, int depth) {
            for (int i = 0, n = g.getChildCount(); i < n; i++) {
                View v = g.getChildAt(i);
                if (v.getVisibility() != View.VISIBLE || v.getAlpha() == 0f) continue;
                float left = x + v.getLeft() + v.getTranslationX(), top = y + v.getTop() + v.getTranslationY();
                int w = v.getWidth(), h = v.getHeight();
                if (Math.abs(w - h) <= 2 && w >= 40 * density && w <= 56 * density) {
                    canvas.drawCircle(left + w / 2f, top + h / 2f, REEL_BUTTON_DP * density / 2f, paint);
                } else if (depth < 4 && v instanceof ViewGroup) {
                    discs(canvas, (ViewGroup) v, left, top, depth + 1);
                }
            }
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

        @Override
        public boolean getPadding(Rect padding) {
            padding.set(0, 0, 0, 0);
            return false;
        }
    }
}
