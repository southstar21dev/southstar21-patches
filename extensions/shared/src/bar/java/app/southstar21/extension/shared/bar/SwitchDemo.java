package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/**
 * {@link BarSettings#SWITCH_AFTER_GLIDE}: a tab is tapped, and then another. Off, the page is there first and
 * the selection comes late; on, the selection glides over and the page opens as it arrives.
 */
@SuppressLint("ViewConstructor")
final class SwitchDemo extends OptionDemo {
    private static final long REST = 900, PAUSE = 320, TURN = 1700;
    private static final int FROM = 1, TO = 3;

    private final Pages pages;
    private final BarDemo bar;

    SwitchDemo(Activity activity, boolean dark) {
        super(activity, dark);
        pages = new Pages(activity, dark);
        bar = new BarDemo(activity, pages, dark);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        picture(screen);
    }

    @Override
    protected long length() {
        return 2 * TURN;
    }

    @Override
    protected long still() {
        return REST + 2 * PAUSE;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        boolean second = at >= TURN;
        long now = second ? at - TURN : at;
        boolean early = now >= REST, late = now >= REST + PAUSE;
        // Before the tap, what the one before it left.
        bar.select((on ? early : late) != second ? TO : FROM);
        pages.open((on ? late : early) != second);
        bar.moved();
    }

    /** Two pages that can't be mistaken for each other: lines, and tiles. */
    private static final class Pages extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int back, ink;
        private final float density;
        private boolean other;

        Pages(Context context, boolean dark) {
            super(context);
            density = getResources().getDisplayMetrics().density;
            back = dark ? 0xFF000000 : 0xFFFFFFFF;
            ink = dark ? 0xFF4A4D52 : 0xFFC3C7CC;
        }

        void open(boolean other) {
            if (this.other == other) return;
            this.other = other;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(back);
            float side = 24 * density, width = getWidth(), height = getHeight();
            if (!other) {
                int row = 0;
                for (float y = 20 * density; y < height; y += 22 * density, row++) {
                    paint.setColor(row % 5 == 2 ? 0xFF1D9BF0 : ink);
                    canvas.drawRoundRect(side, y, width - side - 40 * (row % 3) * density, y + 10 * density, 5 * density, 5 * density, paint);
                }
                return;
            }
            float gap = 12 * density, tile = (width - 2 * side - 2 * gap) / 3f;
            int n = 0;
            for (float y = 20 * density; y < height; y += tile + gap) {
                for (int i = 0; i < 3; i++, n++) {
                    float x = side + i * (tile + gap);
                    paint.setColor(n % 4 == 1 ? 0xFFF0883E : ink);
                    canvas.drawRoundRect(x, y, x + tile, y + tile, 14 * density, 14 * density, paint);
                }
            }
        }
    }
}
