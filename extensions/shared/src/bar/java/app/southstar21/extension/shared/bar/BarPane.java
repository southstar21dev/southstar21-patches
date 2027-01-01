package app.southstar21.extension.shared.bar;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

import java.util.Collections;

/**
 * A part of the app's own in the bar's material and with its corners, a player that stands above it say: the
 * background of that part's view. It follows the bar's style and its garages. Whoever has one calls
 * {@link #update} before each frame it is on screen, and it is drawn again only when something changed.
 */
public final class BarPane extends Drawable implements Drawable.Callback {
    /** There are words on it: the glass is never clearer than this, in percent, however clear the bar is. */
    private static final int LEAST_OPACITY = 60;
    /** Frames drawn after a layout (see {@link #laidOut}). */
    private static final int SETTLE_FRAMES = 4;

    private final View view;
    private final GlassDrawable glass;
    private final BarBackdrop behind;
    private final ChangeWatch watch = new ChangeWatch();
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF near = new RectF(), card = new RectF();
    private final Rect place = new Rect();
    private final float density;

    private BarStyle from, style;
    private BarLook look;
    private boolean dark;
    private float round = 1f, tilt;
    private int settling;

    /**
     * @param view  the one it is the background of
     * @param pages what is behind it, and neither holds it nor is in it; null for its siblings below it
     */
    public BarPane(View view, View pages) {
        this.view = view;
        density = view.getResources().getDisplayMetrics().density;
        glass = new GlassDrawable(view, density, this::style);
        glass.setCallback(this);
        behind = pages == null ? null : BarBackdrop.of(pages);
        glass.setBehind(behind);
        glass.named("pane");
    }

    private BarStyle style() {
        BarStyle now = BarStyle.get();
        if (now != from) {
            from = now;
            style = now.solid || now.opacity >= LEAST_OPACITY / 100f ? now
                    : BarStyle.withOverrides(Collections.singletonMap(BarStyle.OPACITY.key, LEAST_OPACITY));
        }
        return style;
    }

    /**
     * Where it is and what it looks like, before a frame.
     *
     * @param where in the view's coordinates
     * @param round how much of the bar's roundness it has, 0..1
     */
    public void update(Rect where, float round, boolean dark) {
        BarStyle before = style;
        BarStyle now = style();
        boolean colors = look == null || before != now || this.dark != dark;
        boolean changed = colors || this.round != round || !place.equals(where);
        place.set(where);
        this.round = round;
        this.dark = dark;
        glass.setDark(dark);
        glass.setSouthstar21(now.southstar21);
        glass.setRound(round);
        glass.setBounds(place);
        if (colors) look = BarLook.now(view.getContext(), dark);
        if (changed) {
            glass.invalidateSelf();
        } else if (now.solid) {
            settling = 0;
            return;
        } else if (behindChanged() || settling > 0) {
            glass.invalidateSelf();
        } else if (now.tiltLight && now.tilt() != tilt) {
            glass.invalidateLook();
        }
        tilt = now.tilt();
        if (settling > 0 && --settling > 0) view.postInvalidateOnAnimation();
    }

    /** Something in the window was laid out: pages may still move after this frame was looked at, so it draws a few more. */
    public void laidOut() {
        settling = SETTLE_FRAMES;
    }

    private boolean behindChanged() {
        if (!(view.getParent() instanceof ViewGroup)) return false;
        ViewGroup parent = (ViewGroup) view.getParent();
        // As far as the glass bends what is around it in.
        float more = 32 * density;
        near.set(place);
        near.offset(view.getLeft() + view.getTranslationX(), view.getTop() + view.getTranslationY());
        near.inset(-more, -more);
        return behind != null ? behind.takeChange(parent, near) : watch.changed(parent, 0, parent.indexOfChild(view), near, null);
    }

    /** Its corners now, in px. */
    public float radius() {
        return look == null ? 0f : place.height() / 2f * look.round * round;
    }

    /** Lets go of what it recorded of the page: it isn't drawn any more. */
    public void release() {
        glass.discardRecordings();
    }

    @Override
    public void draw(Canvas canvas) {
        if (place.isEmpty() || look == null) return;
        if (look.style == BarMenu.EXPRESSIVE) {
            // The bar's card rather than its own color, for what is on it keeps the app's colors.
            paint.setColor(look.card);
            card.set(place);
            canvas.drawRoundRect(card, radius(), radius(), paint);
            return;
        }
        if (behind != null) behind.ground = (View) view.getParent();
        glass.setBounds(place);
        glass.draw(canvas);
    }

    // region A drawable in a drawable

    @Override
    public void invalidateDrawable(Drawable who) {
        invalidateSelf();
    }

    @Override
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        scheduleSelf(what, when);
    }

    @Override
    public void unscheduleDrawable(Drawable who, Runnable what) {
        unscheduleSelf(what);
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

    @Override
    public boolean getPadding(Rect padding) {
        // The view keeps its own.
        padding.set(0, 0, 0, 0);
        return false;
    }

    // endregion
}
