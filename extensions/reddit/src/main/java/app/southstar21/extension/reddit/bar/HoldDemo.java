package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.PathInterpolator;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.DemoScreen;
import app.southstar21.extension.shared.bar.OptionDemo;

/** {@link SidebarOpener#HOLD_HOME}: a finger stays on Home. Off, this menu opens; on, Reddit's sidebar. */
@SuppressLint("ViewConstructor")
final class HoldDemo extends OptionDemo {
    private static final long REST = 600, PRESS = 200, HELD = 700, OPEN = 340, STAY = 1300, BACK = 300, END = 300;
    private static final PathInterpolator EASE = new PathInterpolator(0.25f, 0.8f, 0.3f, 1f);
    private static final int SIDEBAR_DP = 290;

    private final Screen screen;

    HoldDemo(Activity activity, boolean dark) {
        super(activity, dark);
        screen = new Screen(activity, dark);
        picture(screen);
    }

    @Override
    protected long length() {
        return REST + PRESS + HELD + OPEN + STAY + BACK + END;
    }

    @Override
    protected long still() {
        return REST + PRESS + HELD + OPEN;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        long opens = REST + PRESS + HELD, closes = opens + OPEN + STAY;
        float press = part(at, REST, PRESS) - part(at, opens, OPEN);
        float open = EASE.getInterpolation(part(at, opens, OPEN)) - EASE.getInterpolation(part(at, closes, BACK));
        screen.show(on, press, open);
    }

    private static final class Screen extends DemoScreen {
        private final BarDemo bar;
        private final View menu, shade, sidebar, thumb;
        private final RectF place = new RectF();

        Screen(Activity activity, boolean dark) {
            super(activity, dark);
            bar = new BarDemo(activity, new DemoPage(activity, dark), dark);
            fill(bar.view());
            menu = new Menu(activity, dark);
            fill(menu);
            shade = new View(activity);
            shade.setBackgroundColor(0x80000000);
            fill(shade);
            sidebar = new Sidebar(activity, dark);
            inside.addView(sidebar, new LayoutParams(Math.round(SIDEBAR_DP * density), LayoutParams.MATCH_PARENT, Gravity.START));
            thumb = new SearchDemo.Thumb(activity, dark);
            int size = Math.round(SearchDemo.Thumb.SIZE_DP * density);
            inside.addView(thumb, new LayoutParams(size, size, Gravity.TOP | Gravity.LEFT));
            for (View view : new View[]{menu, shade, sidebar, thumb}) view.setVisibility(INVISIBLE);
        }

        void show(boolean on, float press, float open) {
            bar.moved();
            bar.bar(place);
            float home = bar.tabX(0), half = thumb.getWidth() / 2f, size = 1f - 0.18f * press;
            if (!place.isEmpty() && !Float.isNaN(home)) {
                thumb.setTranslationX(home - half);
                thumb.setTranslationY(place.centerY() - half);
            }
            thumb.setScaleX(size);
            thumb.setScaleY(size);
            alpha(thumb, place.isEmpty() ? 0f : press);
            menu.setTranslationY((1f - open) * 40 * density);
            alpha(menu, on ? 0f : open);
            alpha(shade, on ? open : 0f);
            float out = sidebar.getWidth() * (1f - open);
            sidebar.setTranslationX(getLayoutDirection() == LAYOUT_DIRECTION_RTL ? out : -out);
            int there = on && open > 0f ? VISIBLE : INVISIBLE;
            if (sidebar.getVisibility() != there) sidebar.setVisibility(there);
        }

        private static void alpha(View view, float alpha) {
            view.setAlpha(alpha);
            int now = alpha > 0f ? VISIBLE : INVISIBLE;
            if (view.getVisibility() != now) view.setVisibility(now);
        }
    }

    /** This menu: its stage and its rows. */
    private static final class Menu extends DemoPage {
        private final int card;

        Menu(Context context, boolean dark) {
            super(context, dark);
            card = dark ? 0xFF1C1F21 : 0xFFF0F2F4;
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            dot(canvas, SIDE_DP + 16, 30, 16, card);
            fill(canvas, width / 2f - 54, 66, width / 2f + 54, 80, 7, ink);
            fill(canvas, width / 2f - 34, 90, width / 2f + 34, 97, 3.5f, soft);
            float y = 120;
            for (int i = 0; y < height; i++, y += 66) {
                fill(canvas, SIDE_DP, y, width - SIDE_DP, y + 56, 18, card);
                dot(canvas, SIDE_DP + 28, y + 28, 12, soft);
                fill(canvas, SIDE_DP + 52, y + 16, SIDE_DP + 52 + (i % 2 == 0 ? 108 : 140), y + 25, 4.5f, ink);
                fill(canvas, SIDE_DP + 52, y + 33, SIDE_DP + 52 + (i % 2 == 0 ? 170 : 132), y + 40, 3.5f, soft);
            }
        }
    }

    /** Reddit's sidebar: communities, one under the other. */
    private static final class Sidebar extends DemoPage {
        private static final int[] COLORS = {0xFF46A3F0, 0xFFF08A5D, 0xFF3FB8A9, 0xFFC76BD9, 0xFFE0A43A};

        Sidebar(Context context, boolean dark) {
            super(context, dark);
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            fill(canvas, SIDE_DP, 30, SIDE_DP + 116, 41, 5.5f, ink);
            float y = 70;
            for (int i = 0; y < height; i++, y += 48) {
                dot(canvas, SIDE_DP + 14, y + 14, 14, COLORS[i % COLORS.length]);
                fill(canvas, SIDE_DP + 42, y + 9, SIDE_DP + 42 + (i % 3 == 0 ? 120 : i % 3 == 1 ? 86 : 148), y + 19, 5, soft);
            }
        }
    }
}
