package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

/** The moving picture of an option for wide screens: a phone that unfolds and folds up again. */
@SuppressLint("ViewConstructor")
public abstract class FoldDemo extends OptionDemo {
    private static final long REST = 700, MOVE = 1100, OPEN = 2300;
    private static final PathInterpolator EASE = new PathInterpolator(0.45f, 0f, 0.12f, 1f);
    private final Foldable phone;

    /**
     * @param outer the app on the folded phone
     * @param off   on the wide screen with the option off
     * @param on    and with it on
     */
    protected FoldDemo(Activity activity, boolean dark, View outer, View off, View on) {
        super(activity, dark);
        phone = new Foldable(activity, dark, outer, off, on);
        picture(phone);
    }

    @Override
    protected final long length() {
        return REST + MOVE + OPEN + MOVE;
    }

    @Override
    protected final long still() {
        return REST + MOVE;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        long folds = REST + MOVE + OPEN;
        float open = at < folds ? EASE.getInterpolation(part(at, REST, MOVE)) : 1f - EASE.getInterpolation(part(at, folds, MOVE));
        phone.show(open, on);
    }

    /**
     * The phone, opening like a book: the outer screen's half turns around the hinge at its left, and has the left
     * half of the wide screen on its back. The screens are views of the size the app would have there, drawn smaller.
     */
    private static final class Foldable extends FrameLayout {
        private static final int HIGH_DP = 500, NARROW_DP = 280;
        /** Around the phone: its shadow, and the half that comes closer as it turns. */
        private static final int ROOM_DP = 18;
        private static final float FRAME_DP = 4f, ROUND_DP = 17f;
        /** How far away the eye is, in halves of the phone. */
        private static final float FAR = 10f;

        private final float density;
        private final View outer, off, on;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), shade = new Paint(), crease = new Paint();
        private final Matrix turn = new Matrix();
        private final float[] from = new float[8], to = new float[8];
        private final Path path = new Path();
        private final float[] corners = new float[8];
        private final int body, rim;
        private float open = -1f;
        private boolean isOn;

        // Of the frame being drawn, px.
        private float hinge, top, bottom, half, scale;

        Foldable(Activity activity, boolean dark, View outer, View off, View on) {
            super(activity);
            this.outer = outer;
            this.off = off;
            this.on = on;
            density = getResources().getDisplayMetrics().density;
            setWillNotDraw(false);
            setClipChildren(false);
            body = dark ? 0xFF2B2D31 : 0xFF3A3C41;
            rim = dark ? 0xFF55585E : 0xFF6B6E75;
            shade.setColor(0xFF000000);
            for (View screen : new View[]{outer, off, on}) {
                screen.setVisibility(INVISIBLE);
                addView(screen);
            }
        }

        void show(float open, boolean isOn) {
            if (this.open == open && this.isOn == isOn) return;
            this.open = open;
            this.isOn = isOn;
            // Only what shows draws its glass.
            visible(outer, open < 0.5f);
            visible(on, open > 0f && isOn);
            visible(off, open > 0f && !isOn);
            invalidate();
        }

        private static void visible(View view, boolean visible) {
            int now = visible ? VISIBLE : INVISIBLE;
            if (view.getVisibility() != now) view.setVisibility(now);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            setMeasuredDimension(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
            int high = exactly(HIGH_DP), narrow = exactly(NARROW_DP), broad = exactly(2 * NARROW_DP);
            outer.measure(narrow, high);
            off.measure(broad, high);
            on.measure(broad, high);
        }

        private int exactly(int dp) {
            return MeasureSpec.makeMeasureSpec(Math.round(dp * density), MeasureSpec.EXACTLY);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            for (int i = 0; i < getChildCount(); i++) {
                View screen = getChildAt(i);
                screen.layout(0, 0, screen.getMeasuredWidth(), screen.getMeasuredHeight());
            }
        }

        @Override
        protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            float reach = 9 * density;
            crease.setShader(new LinearGradient(-reach, 0, reach, 0, new int[]{0x00000000, 0x24000000, 0x14FFFFFF, 0x00FFFFFF},
                    new float[]{0f, 0.48f, 0.56f, 1f}, Shader.TileMode.CLAMP));
        }

        @Override
        protected void dispatchDraw(Canvas canvas) {
            if (open < 0f || getHeight() == 0) return;
            float frame = FRAME_DP * density, room = ROOM_DP * density;
            top = Math.round(room);
            bottom = Math.round(getHeight() - room);
            scale = (bottom - top - 2 * frame) / outer.getHeight();
            // A narrow place: smaller, so the open phone fits.
            float fits = (getWidth() - 2 * room - 2 * frame) / off.getWidth();
            if (fits < scale) {
                float less = (scale - fits) * outer.getHeight() / 2f;
                scale = fits;
                top += less;
                bottom -= less;
            }
            half = outer.getWidth() * scale;
            hinge = Math.round(getWidth() / 2f - half / 2f * (1f - open));

            double angle = Math.PI * open;
            float cos = (float) Math.cos(angle), sin = (float) Math.sin(angle), reach = half + frame;
            // The shadow of the whole phone, under both halves.
            float far = hinge + reach * cos;
            paint.setColor(body);
            paint.setShadowLayer(11 * density, 0f, 4 * density, 0x59000000);
            canvas.drawRoundRect(Math.min(hinge, far), top, hinge + reach, bottom, ROUND_DP * density, ROUND_DP * density, paint);
            paint.clearShadowLayer();

            View inner = isOn ? on : off;
            if (open >= 1f) {
                screen(canvas, inner, hinge - half, hinge - half, hinge + half, true, true, 0f);
                fold(canvas, 1f);
                return;
            }
            if (open > 0f) screen(canvas, inner, hinge - half, hinge, hinge + half, open < 0.5f, true, 0.6f * (1f - open));
            // Seen from its edge there's nothing of it.
            if (Math.abs(cos) < 0.015f) return;
            boolean front = cos > 0f;
            float near = front ? hinge : hinge - reach, end = front ? hinge + reach : hinge;
            // The half as it lies flat, to where the turn takes its corners. What comes closer looks larger.
            float away = reach * FAR, larger = away / (away - reach * sin), middle = (top + bottom) / 2f;
            corners(from, hinge, front ? end : near, top, bottom);
            corners(to, hinge, hinge + reach * cos * larger, top, bottom);
            to[3] = middle + (top - middle) * larger;
            to[5] = middle + (bottom - middle) * larger;
            turn.setPolyToPoly(from, 0, to, 0, 4);
            canvas.save();
            canvas.concat(turn);
            if (front) screen(canvas, outer, hinge, hinge, hinge + half, true, true, 0.4f * sin);
            else screen(canvas, inner, hinge - half, hinge - half, hinge, true, false, 0.4f * sin);
            canvas.restore();
            if (open > 0.5f) fold(canvas, 2f * open - 1f);
        }

        /** Two corners at the hinge, two at the other side. */
        private static void corners(float[] into, float hinge, float end, float top, float bottom) {
            into[0] = into[6] = hinge;
            into[2] = into[4] = end;
            into[1] = into[3] = top;
            into[5] = into[7] = bottom;
        }

        /**
         * A part of the phone, {@code left} to {@code right} without its frame, with {@code screen} in it.
         *
         * @param x        where the screen starts, which may be further left than the part
         * @param endLeft  whether the phone ends there, rather than at the hinge
         */
        private void screen(Canvas canvas, View screen, float x, float left, float right, boolean endLeft, boolean endRight, float dim) {
            float frame = FRAME_DP * density;
            canvas.save();
            // On past the hinge and cut off there: the frame has no line down the middle.
            float past = 3 * density;
            if (!endLeft || !endRight) {
                canvas.save();
                canvas.clipRect(endLeft ? left - frame - past : left, top - past, endRight ? right + frame + past : right, bottom + past);
            }
            outline(left - (endLeft ? frame : past), top, right + (endRight ? frame : past), bottom, endLeft, endRight, 0f);
            paint.setColor(body);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(density);
            paint.setColor(rim);
            canvas.drawPath(path, paint);
            paint.setStyle(Paint.Style.FILL);
            if (!endLeft || !endRight) canvas.restore();
            outline(left, top + frame, right, bottom - frame, endLeft, endRight, frame);
            canvas.clipPath(path);
            canvas.save();
            canvas.translate(x, top + frame);
            canvas.scale(scale, scale);
            drawChild(canvas, screen, getDrawingTime());
            canvas.restore();
            if (dim > 0f) {
                shade.setAlpha(Math.round(255 * dim));
                canvas.drawRect(left, top, right, bottom, shade);
            }
            canvas.restore();
        }

        private void outline(float left, float top, float right, float bottom, boolean endLeft, boolean endRight, float inside) {
            float round = ROUND_DP * density - inside, l = endLeft ? round : 0f, r = endRight ? round : 0f;
            corners[0] = corners[1] = corners[6] = corners[7] = l;
            corners[2] = corners[3] = corners[4] = corners[5] = r;
            path.rewind();
            path.addRoundRect(left, top, right, bottom, corners, Path.Direction.CW);
        }

        /** The soft line down the middle of the wide screen. */
        private void fold(Canvas canvas, float amount) {
            float frame = FRAME_DP * density;
            crease.setAlpha(Math.round(255 * amount));
            canvas.save();
            canvas.translate(hinge, 0f);
            canvas.drawRect(-9 * density, top + frame, 9 * density, bottom - frame, crease);
            canvas.restore();
        }
    }
}
