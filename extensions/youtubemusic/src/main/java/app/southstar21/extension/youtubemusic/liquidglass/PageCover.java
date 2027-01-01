package app.southstar21.extension.youtubemusic.liquidglass;

import android.annotation.SuppressLint;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewParent;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * The full player's blurred cover, carried on in the lyrics over it. YouTube Music paints those in the
 * song's flat color with a blurred picture of their own in the middle, which comes in late: beside the
 * page's cover that was three colors, and a flicker as they opened. Each of their backgrounds shows
 * the part of the page's cover behind it instead, a little darker, like the queue sheet.
 * <p>
 * Called for every frame the lyrics show: {@link #begin}, each view, {@link #end}, which gives the
 * views left out their own look back.
 */
@SuppressLint("NewApi")
public final class PageCover {
    private static WeakReference<View> pageRef = new WeakReference<>(null);
    private static WeakReference<MiniPlayerBackground> backgroundRef = new WeakReference<>(null);
    private static final List<Piece> pieces = new ArrayList<>();

    private PageCover() {
    }

    static void of(View page, MiniPlayerBackground background) {
        pageRef = new WeakReference<>(page);
        backgroundRef = new WeakReference<>(background);
    }

    /** Whether the player is open over a blurred cover. */
    public static boolean ready() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || LiquidGlassNavBarPatch.miniPlayerShown() >= 1f
                || !LiquidGlassNavBarPatch.blurredPlayer()) return false;
        View page = pageRef.get();
        MiniPlayerBackground background = backgroundRef.get();
        return page != null && page.isAttachedToWindow() && background != null && background.hasBackdrop();
    }

    /** Whether any view shows the cover. */
    public static boolean used() {
        return !pieces.isEmpty();
    }

    /** Whether {@code view} is the blurred picture, with the cover over all of it. */
    public static boolean isArt(View view) {
        Piece piece = find(view, true);
        return piece != null && piece.original == null;
    }

    public static void begin() {
        for (Piece piece : pieces) piece.kept = false;
    }

    /** The cover in place of {@code view}'s background, in its shape: a plain color, or a shape with one. */
    public static void behind(View view) {
        Piece piece = find(view, false);
        if (piece == null || view.getBackground() != piece.drawable) {
            if (piece != null) pieces.remove(piece);
            Drawable original = view.getBackground();
            piece = new Piece(view, original, false);
            if (original instanceof ColorDrawable) piece.drawable = new Plain(piece, (ColorDrawable) original);
            else if (original instanceof GradientDrawable) piece.drawable = new Shaped(piece, (GradientDrawable) original);
            else return;
            pieces.add(piece);
            view.setBackground(piece.drawable);
        }
        piece.follow();
    }

    /** The cover over what {@code view} draws: all of it, or only as much as {@code shape} has of its color. */
    public static void over(View view, Drawable shape) {
        Piece piece = find(view, true);
        if (piece == null || piece.original != shape || view.getForeground() != piece.drawable) {
            if (piece != null) pieces.remove(piece);
            Drawable mask = null;
            if (shape != null) {
                Drawable.ConstantState state = shape.getConstantState();
                if (state == null) return;
                mask = state.newDrawable().mutate();
            }
            float alpha = piece == null ? view.getAlpha() : piece.alpha;
            piece = new Piece(view, shape, true);
            piece.alpha = alpha;
            piece.drawable = new Over(piece, mask);
            pieces.add(piece);
            view.setForeground(piece.drawable);
        }
        // The blurred picture is see-through, over a grey: the cover isn't.
        if (shape == null && view.getAlpha() != 1f) view.setAlpha(1f);
        piece.follow();
    }

    /**
     * YouTube Music keeps the lyrics see-through until they're all the way up, and fills them in from one
     * frame to the next: they start as bright as the page shows through them then, and darken from there.
     */
    private static boolean solid;
    private static long solidSince;
    private static final long DARKEN_MS = 300;

    private static float darkened() {
        return solid ? CoverBlend.smooth((SystemClock.uptimeMillis() - solidSince) / (float) DARKEN_MS) : 0f;
    }

    private static void fill() {
        boolean now = false;
        for (Piece piece : pieces) if (!piece.over && piece.drawable.getAlpha() > 0) now = true;
        if (now && !solid) solidSince = SystemClock.uptimeMillis();
        solid = now;
    }

    public static void end() {
        for (Iterator<Piece> i = pieces.iterator(); i.hasNext(); ) {
            Piece piece = i.next();
            if (piece.kept) continue;
            i.remove();
            piece.giveBack();
        }
        fill();
    }

    private static WeakReference<View> fadedIn = new WeakReference<>(null);
    private static long fadeSince;
    private static float fadeTo;

    /**
     * Without the cover the blurred picture stays, and comes in over a moment instead of at once. Called for
     * every frame with the picture there is, or null.
     */
    public static void fadeIn(View picture) {
        View last = fadedIn.get();
        if (picture != last) {
            // Used again elsewhere, as it was.
            if (last != null && fadeSince != 0) last.setAlpha(fadeTo);
            fadedIn = new WeakReference<>(picture);
            fadeSince = picture == null ? 0 : SystemClock.uptimeMillis();
            if (picture != null) fadeTo = picture.getAlpha();
        }
        if (picture == null || fadeSince == 0) return;
        float t = CoverBlend.smooth((SystemClock.uptimeMillis() - fadeSince) / (float) DARKEN_MS);
        picture.setAlpha(fadeTo * t);
        if (t >= 1f) fadeSince = 0;
        else picture.postInvalidateOnAnimation();
    }

    private static Piece find(View view, boolean over) {
        for (Piece piece : pieces) if (piece.over == over && piece.view.get() == view) return piece;
        return null;
    }

    /** One view that shows the cover. */
    private static final class Piece {
        final WeakReference<View> view;
        /** The background it had; over the view, the shape it was given. */
        final Drawable original;
        final boolean over;
        Drawable drawable;
        float alpha = 1f;
        boolean kept;
        /** From the page to the view, as last drawn. */
        private final Matrix toView = new Matrix();
        private static final Matrix way = new Matrix(), back = new Matrix();
        private int version = -1;
        private boolean faded;

        Piece(View view, Drawable original, boolean over) {
            this.view = new WeakReference<>(view);
            this.original = original;
            this.over = over;
        }

        /** Drawn again when the view has moved over the page, or the page's cover changed. */
        void follow() {
            kept = true;
            View page = pageRef.get(), at = view.get();
            MiniPlayerBackground background = backgroundRef.get();
            if (page == null || background == null || at == null) return;
            way.reset();
            for (View v = at; v != page; ) {
                way.postConcat(v.getMatrix());
                way.postTranslate(v.getLeft(), v.getTop());
                ViewParent p = v.getParent();
                if (!(p instanceof View)) return;
                v = (View) p;
                way.postTranslate(-v.getScrollX(), -v.getScrollY());
            }
            if (!way.invert(back)) return;
            boolean fading = background.fading() || solid && darkened() < 1f;
            if (back.equals(toView) && version == background.version() && !fading && !faded) return;
            toView.set(back);
            version = background.version();
            faded = fading;
            drawable.invalidateSelf();
            // Until it's all in, whatever else moves.
            if (fading) at.postInvalidateOnAnimation();
        }

        void giveBack() {
            View at = view.get();
            if (at == null) return;
            if (!over) {
                if (at.getBackground() == drawable) at.setBackground(original);
                return;
            }
            if (at.getForeground() == drawable) at.setForeground(null);
            if (original == null && at.getAlpha() == 1f) at.setAlpha(alpha);
        }

        /** The cover as it is behind the view, over whatever is there while the first one still comes in. */
        void paint(Canvas canvas, Rect bounds, Paint layer) {
            View page = pageRef.get();
            MiniPlayerBackground background = backgroundRef.get();
            if (page == null || background == null || !canvas.isHardwareAccelerated()) return;
            int save = layer == null ? canvas.save()
                    : canvas.saveLayer(bounds.left, bounds.top, bounds.right, bounds.bottom, layer);
            canvas.clipRect(bounds);
            canvas.concat(toView);
            whole.set(0, 0, page.getWidth(), page.getHeight());
            int now = background.slot(), before = now ^ 1;
            float t = background.fade();
            if (t < 1f && background.drawable(before)) slot(canvas, background, before, 1f);
            if (background.drawable(now)) slot(canvas, background, now, t);
            canvas.restoreToCount(save);
        }

        private static final Rect whole = new Rect();

        private static void slot(Canvas canvas, MiniPlayerBackground background, int slot, float alpha) {
            background.drawSlot(canvas, slot, alpha, whole);
            float dark = (1f - FullScreenCover.sheetDim(background.brightness(slot))) * darkened();
            canvas.drawColor(Color.argb(Math.round(255 * dark * alpha), 0, 0, 0));
        }
    }

    /** Only where something is drawn already. */
    private static final Paint ATOP = new Paint();

    static {
        ATOP.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.SRC_ATOP));
    }

    /** For a plain color. Still one itself: YouTube Music goes on coloring it. */
    private static final class Plain extends ColorDrawable {
        private final Piece piece;

        Plain(Piece piece, ColorDrawable original) {
            super(original.getColor());
            this.piece = piece;
        }

        @Override
        public void draw(Canvas canvas) {
            super.draw(canvas);
            piece.paint(canvas, getBounds(), Color.alpha(getColor()) == 255 ? null : ATOP);
        }
    }

    /** For a color in a shape, with round corners say. */
    private static final class Shaped extends GradientDrawable {
        private final Piece piece;

        Shaped(Piece piece, GradientDrawable original) {
            this.piece = piece;
            setShape(original.getShape());
            float[] radii;
            try {
                radii = original.getCornerRadii();
            } catch (NullPointerException none) {
                // Before Android 14 it can't say that there are none.
                radii = null;
            }
            if (radii != null) setCornerRadii(radii);
            else setCornerRadius(original.getCornerRadius());
            ColorStateList color = original.getColor();
            if (color != null) setColor(color);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            int save = canvas.saveLayer(b.left, b.top, b.right, b.bottom, null);
            super.draw(canvas);
            piece.paint(canvas, b, ATOP);
            canvas.restoreToCount(save);
        }
    }

    /** Over a view: the blurred picture, or a fade in the shape of its own. */
    private static final class Over extends Drawable {
        private final Piece piece;
        private final Drawable mask;

        Over(Piece piece, Drawable mask) {
            this.piece = piece;
            this.mask = mask;
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            if (mask != null) mask.setBounds(bounds);
        }

        @Override
        public void draw(Canvas canvas) {
            if (mask == null) {
                piece.paint(canvas, getBounds(), null);
                return;
            }
            Rect b = getBounds();
            int save = canvas.saveLayer(b.left, b.top, b.right, b.bottom, null);
            mask.draw(canvas);
            piece.paint(canvas, b, ATOP);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
