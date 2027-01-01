package app.southstar21.extension.x.navbar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;

import java.util.List;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.bar.FoldDemo;

/**
 * {@link NavBar#ON_WIDE}: a phone that unfolds and folds up again. Off, X has its tabs at the side of the wide
 * screen and no bar; on, the page is as on a phone, with the bar.
 */
@SuppressLint("ViewConstructor")
final class WideDemo extends FoldDemo {
    WideDemo(Activity activity, boolean dark, List<BarTab> tabs) {
        super(activity, dark, new BarDemo(activity, new DemoPage(activity, dark), dark).view(),
                new SidePage(activity, dark, tabs), new BarDemo(activity, new DemoPage(activity, dark), dark).view());
    }

    /** The wide screen without our bar: X's tabs in a column at its side. */
    private static final class SidePage extends DemoPage {
        private static final int COLUMN_DP = 76;
        private final List<BarTab> tabs;

        SidePage(Context context, boolean dark, List<BarTab> tabs) {
            super(context, dark);
            this.tabs = tabs;
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            float x = COLUMN_DP / 2f, y = 88;
            for (int i = 0; i < tabs.size(); i++, y += 58) {
                BarTab tab = tabs.get(i);
                if (i == 0) fill(canvas, x - 25, y - 25, x + 25, y + 25, 25, line);
                if (tab.icon == null) continue;
                canvas.save();
                canvas.translate(x - 14, y - 14);
                // In px, as an icon expects it.
                canvas.scale(1 / density, 1 / density);
                tab.icon.draw(canvas, Math.round(28 * density), ink, i == 0);
                canvas.restore();
            }
            dot(canvas, x, y + 4, 24, accent);
            fill(canvas, x - 9, y + 2.7f, x + 9, y + 5.3f, 1.3f, 0xFFFFFFFF);
            fill(canvas, x - 1.3f, y - 5, x + 1.3f, y + 13, 1.3f, 0xFFFFFFFF);
            fill(canvas, COLUMN_DP, 0, COLUMN_DP + 1, height, 0, line);
            posts(canvas, COLUMN_DP + 1, header(canvas, COLUMN_DP + 1, width), width, height, 0);
        }
    }
}
