package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import android.view.animation.PathInterpolator;

/**
 * {@link BarSettings#BOTTOM_LIFT}: the bottom of a phone that says it keeps less free than its gesture line
 * takes. Off, the bar lies on the line; on, it stands above it.
 */
@SuppressLint("ViewConstructor")
final class LiftDemo extends OptionDemo {
    private static final long REST = 700, MOVE = 700, HOLD = 1600;
    /** How far above the bottom the bar is off, and what is added when the slider is still at none. */
    private static final int LOW_DP = 4, SHOWN_DP = 18;
    private static final PathInterpolator EASE = new PathInterpolator(0.3f, 0f, 0.1f, 1f);

    private final BarDemo bar;

    LiftDemo(Activity activity, boolean dark) {
        super(activity, dark);
        bar = new BarDemo(activity, new DemoPage(activity, dark), dark);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        screen.fill(new Line(activity, dark));
        picture(screen);
    }

    @Override
    protected long length() {
        return REST + MOVE + HOLD + MOVE;
    }

    @Override
    protected long still() {
        return REST + MOVE;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        long back = REST + MOVE + HOLD;
        float up = !on ? 0f : at < back ? EASE.getInterpolation(part(at, REST, MOVE))
                : 1f - EASE.getInterpolation(part(at, back, MOVE));
        int set = BarSettings.BOTTOM_LIFT.get();
        int raise = set > 0 ? set : SHOWN_DP;
        // The bar stands at the screen's own gap in a picture: from there down to where it lies, then up.
        bar.lift(dp(LOW_DP + up * raise - BarStyle.get().bottomGapDp));
    }

    /** The system's gesture line, over everything. */
    private static final class Line extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float density;

        Line(Context context, boolean dark) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            paint.setColor(dark ? 0xFFFFFFFF : 0xFF1B1C1E);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float half = 60 * density, middle = getWidth() / 2f, low = getHeight() - 7 * density;
            canvas.drawRoundRect(middle - half, low - 5 * density, middle + half, low, 3 * density, 3 * density, paint);
        }
    }
}
