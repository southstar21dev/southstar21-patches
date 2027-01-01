package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.PathInterpolator;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.DemoScreen;
import app.southstar21.extension.shared.bar.OptionDemo;
import app.southstar21.extension.shared.settings.HeroView;

/**
 * {@link SearchButton#ON}: a thumb opens search. Off, it goes all the way up to the icon at the top; on, there's a
 * button beside the bar.
 */
@SuppressLint("ViewConstructor")
final class SearchDemo extends OptionDemo {
    private static final long REST = 800, REACH = 900, CLOSE = 320, TAP = 260, OPEN = 280, HOLD = 1000, BACK = 280, END = 400, SETTLES = 1500;
    private static final PathInterpolator MOVE = new PathInterpolator(0.45f, 0f, 0.15f, 1f), EASE = new PathInterpolator(0.25f, 0.8f, 0.3f, 1f);
    private static final int WIDTH_DP = 375, ROUND_DP = 24;
    private static final float SCALE = 0.7f;
    private final Screen screen;

    SearchDemo(Activity activity, boolean dark) {
        super(activity, dark);
        screen = new Screen(activity, dark);
        picture(screen);
    }

    @Override
    protected long length() {
        return REST + REACH + TAP + OPEN + HOLD + BACK + END;
    }

    @Override
    protected long still() {
        return REST + CLOSE + TAP / 2;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        long there = REST + (on ? CLOSE : REACH), opens = there + TAP, closes = opens + OPEN + HOLD;
        float press = part(at, there, TAP);
        float open = EASE.getInterpolation(part(at, opens, OPEN)) - EASE.getInterpolation(part(at, closes, BACK));
        // The button comes out of the bar, or goes back into it: the stage would rest before that's done.
        if (at < SETTLES) screen.moved();
        // Lifted once search is open.
        float seen = part(at, REST / 2, 200) - part(at, opens, 160);
        screen.show(on, MOVE.getInterpolation(part(at, REST, there - REST)), 1f - Math.abs(2f * press - 1f), seen, open);
    }

    /** Reddit's screen with the real bar, the thumb over it and what the tap opens. */
    private static final class Screen extends DemoScreen {
        private final BarDemo bar;
        private final View search, thumb;
        private final RectF button = new RectF();
        private Boolean on;

        Screen(Activity activity, boolean dark) {
            super(activity, dark);
            bar = new BarDemo(activity, new DemoPage(activity, dark), dark);
            bar.side(null, true);
            fill(bar.view());
            search = new SearchPage(activity, dark);
            search.setVisibility(INVISIBLE);
            fill(search);
            thumb = new Thumb(activity, dark);
            thumb.setVisibility(INVISIBLE);
            int size = Math.round(Thumb.SIZE_DP * density);
            inside.addView(thumb, new LayoutParams(size, size, android.view.Gravity.TOP | android.view.Gravity.LEFT));
        }

        void moved() {
            bar.moved();
        }

        void show(boolean on, float reach, float press, float seen, float open) {
            if (this.on == null || this.on != on) {
                this.on = on;
                bar.side(on ? SearchButton.side(getContext()) : null, !HeroView.lively());
            }
            float width = inside.getWidth(), height = inside.getHeight();
            boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
            // Where a thumb rests, and the icon it's after.
            float fromX = width - 70 * density, fromY = height - 130 * density;
            float toX = width - DemoPage.searchFromEnd() * density, toY = DemoPage.HEADER_DP / 2f * density;
            if (rtl) {
                fromX = width - fromX;
                toX = width - toX;
            }
            if (on && bar.side(button)) {
                toX = button.centerX();
                toY = button.centerY();
            }
            float half = thumb.getWidth() / 2f, size = 1f - 0.18f * press;
            thumb.setTranslationX(fromX + (toX - fromX) * reach - half);
            thumb.setTranslationY(fromY + (toY - fromY) * reach - half);
            thumb.setScaleX(size);
            thumb.setScaleY(size);
            show(thumb, seen);
            search.setTranslationY((1f - open) * 40 * density);
            show(search, open);
        }

        private static void show(View view, float alpha) {
            view.setAlpha(alpha);
            int now = alpha > 0f ? VISIBLE : INVISIBLE;
            if (view.getVisibility() != now) view.setVisibility(now);
        }
    }

    /** Where the finger is. */
    static final class Thumb extends DemoPage {
        static final int SIZE_DP = 56;
        private final int ring, inside;

        Thumb(Context context, boolean dark) {
            super(context, dark);
            ring = dark ? 0xE6FFFFFF : 0xB3000000;
            inside = dark ? 0x59FFFFFF : 0x40000000;
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            dot(canvas, width / 2, height / 2, 22, inside);
            paint.setStyle(android.graphics.Paint.Style.STROKE);
            paint.setStrokeWidth(2.4f);
            dot(canvas, width / 2, height / 2, 22, ring);
            paint.setStyle(android.graphics.Paint.Style.FILL);
        }
    }

    /** Reddit's search, just opened. */
    private static final class SearchPage extends DemoPage {
        SearchPage(Context context, boolean dark) {
            super(context, dark);
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            fill(canvas, SIDE_DP, 12, width - SIDE_DP, 56, 22, line);
            glass(canvas, SIDE_DP + 24, 34);
            fill(canvas, SIDE_DP + 46, 24, SIDE_DP + 48, 44, 1, 0xFFFF4500);
            fill(canvas, SIDE_DP + 56, 30, SIDE_DP + 176, 38, 4, soft);
            float y = 84;
            for (int i = 0; y < height; i++, y += 46) {
                dot(canvas, SIDE_DP + 12, y + 8, 10, line);
                fill(canvas, SIDE_DP + 36, y + 3, SIDE_DP + 36 + (i % 3 == 0 ? 190 : i % 3 == 1 ? 140 : 226), y + 13, 5, soft);
            }
        }
    }
}
