package app.southstar21.extension.chrome.bar;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.settings.Tr;

/** What the bar holds: buttons, since Chrome has no tabs of its own to switch between down here. */
final class Buttons {
    static final String BACK = "back", FORWARD = "forward", NEW = "new", TABS = "tabs", MENU = "menu";

    private static final int DIM = 0x55;
    private static final BarIcon NEW_ICON = new Drawn(NEW, false), MENU_ICON = new Drawn(MENU, false),
            BACK_ICON = new Drawn(BACK, false), BACK_DIM = new Drawn(BACK, true),
            FORWARD_ICON = new Drawn(FORWARD, false), FORWARD_DIM = new Drawn(FORWARD, true),
            ONE_TAB = new Drawn(TABS, false);

    private Buttons() {
    }

    /** @param tabs Chrome's own icon with the number of tabs, or null while it has none */
    static List<BarTab> of(boolean back, boolean forward, BarIcon tabs) {
        List<BarTab> out = new ArrayList<>();
        out.add(button(BACK, "Back", back ? BACK_ICON : BACK_DIM));
        out.add(button(FORWARD, "Forward", forward ? FORWARD_ICON : FORWARD_DIM));
        out.add(button(NEW, "New tab", NEW_ICON));
        out.add(button(TABS, "Tabs", tabs != null ? tabs : ONE_TAB));
        out.add(button(MENU, "Menu", MENU_ICON));
        return out;
    }

    /** As they look on a page one can go back and forward from. Nothing of the user's. */
    static List<BarTab> preview() {
        return of(true, true, null);
    }

    private static BarTab button(String id, String label, BarIcon icon) {
        return new BarTab(id, Tr.t(label), icon).button();
    }

    /** Drawn in a square of 24, with the round strokes Chrome's own icons have. */
    private static final class Drawn extends BarIcon {
        private final String what;
        private final boolean dim;
        private final Path path = new Path();
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), fill = new Paint(Paint.ANTI_ALIAS_FLAG);

        Drawn(String what, boolean dim) {
            this.what = what;
            this.dim = dim;
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(2f);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            fill.setTextAlign(Paint.Align.CENTER);
            fill.setTypeface(Typeface.DEFAULT_BOLD);
            fill.setTextSize(9.5f);
            switch (what) {
                case BACK:
                    path.moveTo(20, 12);
                    path.lineTo(5, 12);
                    path.moveTo(11.5f, 5.5f);
                    path.lineTo(5, 12);
                    path.lineTo(11.5f, 18.5f);
                    break;
                case FORWARD:
                    path.moveTo(4, 12);
                    path.lineTo(19, 12);
                    path.moveTo(12.5f, 5.5f);
                    path.lineTo(19, 12);
                    path.lineTo(12.5f, 18.5f);
                    break;
                case NEW:
                    path.moveTo(12, 5);
                    path.lineTo(12, 19);
                    path.moveTo(5, 12);
                    path.lineTo(19, 12);
                    break;
                case TABS:
                    path.addRoundRect(new RectF(4, 4, 20, 20), 4, 4, Path.Direction.CW);
                    break;
                default:
                    break;
            }
        }

        @Override
        public void draw(Canvas canvas, int size, int ink, boolean selected) {
            line.setColor(ink);
            fill.setColor(ink);
            int save = canvas.save();
            canvas.scale(size / 24f, size / 24f);
            // One layer: where the strokes cross they would show twice.
            if (dim) canvas.saveLayerAlpha(0, 0, 24, 24, DIM);
            if (what.equals(MENU)) {
                for (int y = 5; y <= 19; y += 7) canvas.drawCircle(12, y, 2, fill);
            } else {
                canvas.drawPath(path, line);
            }
            if (what.equals(TABS)) canvas.drawText("1", 12, 15.4f, fill);
            canvas.restoreToCount(save);
        }
    }
}
