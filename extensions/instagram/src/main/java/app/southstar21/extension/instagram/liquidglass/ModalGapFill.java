package app.southstar21.extension.instagram.liquidglass;

import android.app.Activity;
import android.app.Application;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.Window;

import java.lang.ref.WeakReference;
import java.util.WeakHashMap;

/**
 * A chat opened from the inbox, and a profile opened from that chat, are in an activity of their own
 * (TransparentModalActivity) whose window is see-through and whose pages end above the navigation bar.
 * In the strip below them the main activity shows: plain black or white in stock Instagram, but with the
 * floating bar the bottom of its pill, over the inbox running on behind it (#191, #234). Instagram paints
 * the window of its other modal activities in the page's color itself, just not this one's. Here the
 * window's background paints that strip in the page's own color, and moves with a page that is swiped
 * away. It is under everything in the window, so what does reach down there (the chat's glass, a
 * reel) is drawn over it. A window without an opaque page, or with a background of its own, is
 * left alone. The page is looked for again only when the window was laid out.
 */
final class ModalGapFill implements ViewTreeObserver.OnGlobalLayoutListener, ViewTreeObserver.OnPreDrawListener {
    /** A taller strip isn't the navigation bar's: the keyboard, or a page that ends early. */
    private static final float MAX_GAP_DP = 64f;
    private static final int MAX_DEPTH = 24;

    private static boolean hooked;
    private static final WeakHashMap<Activity, Boolean> watched = new WeakHashMap<>();

    private final Window window;
    private final View decor;
    private final int maxGap;
    private final Strip strip = new Strip();
    private final int[] location = new int[2];
    private boolean failed;
    /** What {@link #findPage} found: the page's color and its bottom edge in the window. */
    private int pageColor, pageBottom;
    private WeakReference<View> page = new WeakReference<>(null);

    private ModalGapFill(Activity activity) {
        window = activity.getWindow();
        decor = window.getDecorView();
        maxGap = Math.round(MAX_GAP_DP * activity.getResources().getDisplayMetrics().density);
    }

    /** Registers once for the modal activities as they come up. */
    static void watch(Application app) {
        if (hooked) return;
        hooked = true;
        app.registerActivityLifecycleCallbacks(new Hosts());
    }

    @Override
    public void onGlobalLayout() {
        if (failed) return;
        try {
            Drawable own = decor.getBackground();
            if (own != strip && !seeThrough(own)) return;
            // On its way in or out: it was, or will be, looked at in place.
            View last = page.get();
            if (own == strip && last != null && last.isShown() && left(last) != 0) return;
            int bottom = decor.getHeight();
            int top = findPage(decor, 0) ? stripTop(pageBottom, bottom, maxGap) : bottom;
            if (top >= bottom) {
                if (own == strip) strip.set(bottom, 0);
                return;
            }
            strip.set(top, pageColor);
            if (own != strip) window.setBackgroundDrawable(strip);
        } catch (Throwable t) {
            failed = true;
            Log.e(LiquidGlassNavBarPatch.TAG, "Couldn't fill the strip under a chat's pages", t);
        }
    }

    /** The strip goes along with its page: Instagram slides a page in and out over the one below. */
    @Override
    public boolean onPreDraw() {
        if (failed || !strip.shows()) return true;
        View under = page.get();
        if (under != null && under.isAttachedToWindow()) strip.setLeft(left(under));
        return true;
    }

    private int left(View view) {
        view.getLocationInWindow(location);
        return location[0];
    }

    /** Where the strip under a page ending at {@code pageBottom} starts; the window's bottom for none. */
    static int stripTop(int pageBottom, int windowBottom, int maxGap) {
        int gap = windowBottom - pageBottom;
        return gap > 0 && gap <= maxGap ? pageBottom : windowBottom;
    }

    private static boolean seeThrough(Drawable background) {
        return background == null || background instanceof ColorDrawable
                && Color.alpha(((ColorDrawable) background).getColor()) == 0;
    }

    /**
     * The topmost page with an opaque color: as wide as the window and at least half as tall, in place.
     * A page counts before what is in it: a profile's list has a color too, and runs on below the window.
     */
    private boolean findPage(View view, int depth) {
        if (view.getVisibility() != View.VISIBLE || view.getAlpha() < 1f || depth > MAX_DEPTH
                || view.getWidth() < decor.getWidth() || view.getHeight() < decor.getHeight() / 2) {
            return false;
        }
        int color = view == decor ? 0 : opaqueColor(view.getBackground());
        if (color != 0) {
            view.getLocationInWindow(location);
            // Sliding in or out: the page under it is the one to go by.
            if (location[0] != 0) return false;
            pageColor = color;
            page = new WeakReference<>(view);
            pageBottom = location[1] + view.getHeight();
            return true;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = group.getChildCount() - 1; i >= 0; i--) {
                if (findPage(group.getChildAt(i), depth + 1)) return true;
            }
        }
        return false;
    }

    /** The background's color if it is a plain opaque one, else 0. */
    private static int opaqueColor(Drawable background) {
        int color = 0;
        if (background instanceof ColorDrawable) {
            color = ((ColorDrawable) background).getColor();
        } else if (background instanceof GradientDrawable) {
            ColorStateList list = ((GradientDrawable) background).getColor();
            if (list != null) color = list.getDefaultColor();
        } else if (background instanceof LayerDrawable) {
            LayerDrawable layers = (LayerDrawable) background;
            for (int i = layers.getNumberOfLayers() - 1; i >= 0; i--) {
                int layer = opaqueColor(layers.getDrawable(i));
                if (layer != 0) return layer;
            }
        }
        return Color.alpha(color) == 0xFF ? color : 0;
    }

    /** The window's background: nothing but the strip. */
    private static final class Strip extends Drawable {
        private final Paint paint = new Paint();
        private int top, left;

        void set(int top, int color) {
            if (this.top == top && paint.getColor() == color) return;
            this.top = top;
            paint.setColor(color);
            invalidateSelf();
        }

        boolean shows() {
            return paint.getAlpha() != 0 && top < getBounds().bottom;
        }

        void setLeft(int left) {
            if (this.left == left) return;
            this.left = left;
            invalidateSelf();
        }

        @Override
        public void draw(Canvas canvas) {
            if (!shows()) return;
            canvas.drawRect(getBounds().left + left, top, getBounds().right + left, getBounds().bottom, paint);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            // The window stays see-through above the strip.
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class Hosts implements Application.ActivityLifecycleCallbacks {
        @Override
        public void onActivityResumed(Activity activity) {
            try {
                if (!ModalReels.modal(activity) || watched.containsKey(activity)
                        || !LiquidGlassNavBarPatch.barActive()) return;
                watched.put(activity, Boolean.TRUE);
                ModalGapFill fill = new ModalGapFill(activity);
                ViewTreeObserver observer = fill.decor.getViewTreeObserver();
                observer.addOnGlobalLayoutListener(fill);
                observer.addOnPreDrawListener(fill);
            } catch (Throwable t) {
                Log.e(LiquidGlassNavBarPatch.TAG, "Couldn't watch a chat's pages", t);
            }
        }

        @Override
        public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
        }

        @Override
        public void onActivityStarted(Activity activity) {
        }

        @Override
        public void onActivityPaused(Activity activity) {
        }

        @Override
        public void onActivityStopped(Activity activity) {
        }

        @Override
        public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
        }

        @Override
        public void onActivityDestroyed(Activity activity) {
        }
    }
}
