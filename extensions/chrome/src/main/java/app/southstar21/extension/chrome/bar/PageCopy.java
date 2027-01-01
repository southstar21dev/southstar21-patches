package app.southstar21.extension.chrome.bar;

import android.annotation.TargetApi;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.Choreographer;
import android.view.PixelCopy;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;

import java.util.Arrays;

import app.southstar21.extension.chrome.ChromeHooks;
import app.southstar21.extension.shared.bar.BarBackdrop;
import app.southstar21.extension.shared.liquidglass.Siblings;

/**
 * The page behind the bar. Chrome draws web pages into a surface of their own, which no recording of its
 * views holds, so a small copy of the strip under the bar stands in for it. It stays in memory, is
 * written over by the next one, and there is none while the page must not be copied.
 */
@TargetApi(32) // What this Chrome needs itself.
final class PageCopy extends BarBackdrop {
    /** The copy is this many times smaller on each side: it is blurred anyway. */
    static final int DOWNSCALE = 4;
    /** After a copy that failed. */
    private static final long RETRY_MS = 1000;

    /** What the copy needs to know of the bar, each time anew. */
    interface Source {
        /** Whether the page may be copied, and something of the bar shows it now. */
        boolean wanted();

        /** Whether the open tab is one of Chrome's own pages, which are views. */
        boolean nativePage();

        /** How much of the host's bottom the bar and its blur cover, in px. */
        int strip();

        /** There is another copy, {@code width} wide, of what is at {@code place} in the host. */
        void copied(int[] pixels, int width, Rect place);
    }

    private final ViewGroup host, pages;
    private final Source source;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final PageColor color = new PageColor();
    private final CopyPace pace = new CopyPace();
    private final int[] at = new int[2], from = new int[2];
    private final RectF into = new RectF();
    /** Where the shown copy belongs, in the host's coordinates. */
    private final Rect place = new Rect(), nextPlace = new Rect();

    private SurfaceView surface;
    private Bitmap shown, spare;
    private int[] pixels = new int[0], before = new int[0];
    private boolean running, inFlight;

    PageCopy(ViewGroup host, ViewGroup pages, Source source) {
        this.host = host;
        this.pages = pages;
        this.source = source;
    }

    /** Copies from now on, for as long as it's wanted. Often called: costs nothing while it runs. */
    void run() {
        if (running || !source.wanted()) return;
        running = true;
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** A finger is on the page. */
    void touched() {
        pace.wake(SystemClock.uptimeMillis());
        if (!running || inFlight) return;
        handler.removeCallbacks(later);
        Choreographer.getInstance().removeFrameCallback(frame);
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** The page's color at the bottom, opaque, or 0 while nothing was copied. */
    int color() {
        return color.get();
    }

    /** Lets go of the copy at once: the page may not be shown any more. */
    void forget() {
        boolean showed = shown != null;
        color.forget();
        shown = null;
        spare = null;
        if (pixels.length > 0) pixels = before = new int[0];
        if (showed) changed();
    }

    private final Choreographer.FrameCallback frame = nanos -> step();
    private final Runnable later = this::step;

    private void step() {
        if (!source.wanted()) {
            running = false;
            forget();
            return;
        }
        long wait = pace.untilNext(SystemClock.uptimeMillis());
        if (wait > 0) {
            handler.postDelayed(later, wait);
        } else if (source.nativePage() || !copy()) {
            handler.postDelayed(later, RETRY_MS);
        }
    }

    private boolean copy() {
        if (inFlight) return true;
        SurfaceView view = surface();
        if (view == null) return false;
        view.getLocationInWindow(at);
        host.getLocationInWindow(from);
        int bottom = Math.min(at[1] + view.getHeight(), from[1] + host.getHeight());
        int top = Math.max(at[1], from[1] + host.getHeight() - source.strip());
        if (bottom - top < DOWNSCALE || view.getWidth() < DOWNSCALE) return false;
        nextPlace.set(at[0] - from[0], top - from[1], at[0] - from[0] + view.getWidth(), bottom - from[1]);
        int w = nextPlace.width() / DOWNSCALE, h = nextPlace.height() / DOWNSCALE;
        if (spare == null || spare.getWidth() != w || spare.getHeight() != h) {
            spare = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        }
        Bitmap target = spare;
        inFlight = true;
        try {
            PixelCopy.request(view, new Rect(0, top - at[1], view.getWidth(), bottom - at[1]), target,
                    result -> guarded(() -> finished(target, result)), handler);
            return true;
        } catch (RuntimeException e) {
            // A surface torn down between the check and the copy.
            inFlight = false;
            return false;
        }
    }

    private void finished(Bitmap target, int result) {
        inFlight = false;
        long now = SystemClock.uptimeMillis();
        if (!source.wanted()) {
            running = false;
            forget();
            return;
        }
        if (result != PixelCopy.SUCCESS) {
            forget();
            pace.copied(now, false);
            handler.postDelayed(later, RETRY_MS);
            return;
        }
        boolean moved = !place.equals(nextPlace) | differs(target);
        // Until it is there the copies go on.
        moved |= color.look(pixels);
        source.copied(pixels, target.getWidth(), nextPlace);
        if (moved || shown == null) {
            Bitmap old = shown;
            shown = target;
            spare = old;
            place.set(nextPlace);
            changed();
        }
        pace.copied(now, moved);
        Choreographer.getInstance().postFrameCallback(frame);
    }

    /** Whether the page looks different from the last copy. */
    private boolean differs(Bitmap copy) {
        int size = copy.getWidth() * copy.getHeight();
        int[] now = before.length == size ? before : new int[size];
        copy.getPixels(now, 0, copy.getWidth(), 0, 0, copy.getWidth(), copy.getHeight());
        boolean differs = !Arrays.equals(now, pixels);
        before = pixels;
        pixels = now;
        return differs;
    }

    private SurfaceView surface() {
        if (surface == null || !surface.isAttachedToWindow()) surface = find(pages);
        return surface != null && surface.getVisibility() == View.VISIBLE && surface.getHeight() > 0
                && surface.getHolder().getSurface() != null && surface.getHolder().getSurface().isValid() ? surface : null;
    }

    private static SurfaceView find(View view) {
        if (view instanceof SurfaceView) return view.getVisibility() == View.VISIBLE ? (SurfaceView) view : null;
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            SurfaceView found = find(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }

    @Override
    public boolean draw(Canvas canvas) {
        if (!source.wanted()) return false;
        if (source.nativePage()) {
            pages.getLocationInWindow(at);
            host.getLocationInWindow(from);
            int save = canvas.save();
            canvas.translate(at[0] - from[0] - pages.getLeft() - pages.getTranslationX(),
                    at[1] - from[1] - pages.getTop() - pages.getTranslationY());
            Siblings.draw(canvas, pages, true);
            canvas.restoreToCount(save);
            return true;
        }
        if (shown == null) return false;
        into.set(place);
        canvas.drawBitmap(shown, null, into, paint);
        return true;
    }

    private void guarded(Runnable work) {
        try {
            work.run();
        } catch (Throwable t) {
            Log.e(ChromeHooks.TAG, "Page copy failed", t);
            running = false;
            forget();
        }
    }
}
