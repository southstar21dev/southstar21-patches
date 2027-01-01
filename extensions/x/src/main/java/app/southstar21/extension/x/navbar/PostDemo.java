package app.southstar21.extension.x.navbar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.animation.PathInterpolator;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarSide;
import app.southstar21.extension.shared.bar.DemoScreen;
import app.southstar21.extension.shared.bar.OptionDemo;
import app.southstar21.extension.shared.settings.HeroView;

/** {@link PostButton#IN_BAR}: X's round button over the page, above the bar, or beside the bar. */
@SuppressLint("ViewConstructor")
final class PostDemo extends OptionDemo {
    private static final long LENGTH = 2400, MOVE = 320;
    private static final PathInterpolator EASE = new PathInterpolator(0.25f, 0.8f, 0.3f, 1f);
    private static final int THEIRS_DP = 56, FROM_END_DP = 16, ABOVE_DP = 16;

    private final Screen screen;

    PostDemo(Activity activity, boolean dark) {
        super(activity, dark);
        screen = new Screen(activity, dark);
        picture(screen);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return LENGTH / 2;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        float in = EASE.getInterpolation(part(at, 0, MOVE));
        // The first time round it was there all along.
        screen.show(on, on ? 1f - in : first ? 1f : in);
    }

    private static final class Screen extends DemoScreen {
        private final BarDemo bar;
        private final Button button;
        private final BarSide side;
        private final RectF place = new RectF();
        private Boolean on;

        Screen(Activity activity, boolean dark) {
            super(activity, dark);
            bar = new BarDemo(activity, new DemoPage(activity, dark), dark);
            BarIcon icon = PostButton.sample(activity);
            side = new BarSide(icon);
            fill(bar.view());
            button = new Button(activity, dark, icon);
            int size = Math.round(THEIRS_DP * density);
            inside.addView(button, new LayoutParams(size, size, Gravity.TOP | Gravity.END));
            button.setVisibility(INVISIBLE);
        }

        /** @param over how much of X's button is over the page */
        void show(boolean on, float over) {
            if (this.on == null || this.on != on) {
                this.on = on;
                bar.side(on ? side : null, !HeroView.lively());
            }
            bar.moved();
            bar.bar(place);
            if (place.isEmpty()) return;
            int margin = Math.round(FROM_END_DP * density);
            LayoutParams lp = (LayoutParams) button.getLayoutParams();
            if (lp.getMarginEnd() != margin) {
                lp.setMarginEnd(margin);
                button.setLayoutParams(lp);
            }
            button.setTranslationY(place.top - ABOVE_DP * density - button.getHeight());
            button.setAlpha(over);
            button.setScaleX(0.6f + 0.4f * over);
            button.setScaleY(0.6f + 0.4f * over);
            int now = over > 0f ? VISIBLE : INVISIBLE;
            if (button.getVisibility() != now) button.setVisibility(now);
        }
    }

    /** The button as X has it. */
    private static final class Button extends DemoPage {
        private static final int ICON_DP = 24;
        private final BarIcon icon;

        Button(Context context, boolean dark, BarIcon icon) {
            super(context, dark);
            this.icon = icon;
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            dot(canvas, width / 2f, height / 2f, Math.min(width, height) / 2f, accent);
            canvas.translate((width - ICON_DP) / 2f, (height - ICON_DP) / 2f);
            // Drawn in px: the page is in dp.
            canvas.scale(1f / density, 1f / density);
            icon.draw(canvas, Math.round(ICON_DP * density), 0xFFFFFFFF, false);
        }
    }
}
