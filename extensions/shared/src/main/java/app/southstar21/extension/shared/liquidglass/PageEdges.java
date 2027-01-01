package app.southstar21.extension.shared.liquidglass;

import android.graphics.Matrix;
import android.graphics.RectF;
import android.graphics.RecordingCanvas;
import android.graphics.RenderNode;
import android.view.View;
import android.view.ViewGroup;

/**
 * Past the edge of the page there's nothing to record, and glass that bends in or blurs what's there, with
 * the bar right at the screen's edge, had black ends, or white ones in light mode. The page goes on mirrored instead.
 */
public final class PageEdges {
    private final RenderNode around;

    public PageEdges(String name) {
        around = new RenderNode(name);
    }

    /** The node {@link #around} may give out, for who keeps track of its own. */
    public RenderNode node() {
        return around;
    }

    /** Sets {@code out} to {@code view}'s parent, as seen from the view's point ({@code x}, {@code y}) (see {@link SideBar#drawBeside}). */
    public static void page(View view, float x, float y, RectF out) {
        ViewGroup parent = (ViewGroup) view.getParent();
        out.set(0, 0, parent.getWidth(), parent.getHeight());
        if (view.getRotation() == 0f) {
            out.offset(-(view.getLeft() + view.getTranslationX() + x), -(view.getTop() + view.getTranslationY() + y));
            return;
        }
        Matrix back = new Matrix();
        view.getMatrix().invert(back);
        out.offset(-view.getLeft(), -view.getTop());
        back.mapRect(out);
        out.offset(-x, -y);
    }

    /**
     * Whether a recording of {@code w} x {@code h} px shows something from past {@code page}'s edges.
     *
     * @param spare how much of it at each side never shows
     */
    static boolean past(RectF page, int w, int h, float spare) {
        // Less than a pixel is rounding.
        return page.left > spare + 1f || page.top > spare + 1f || page.right < w - spare - 1f || page.bottom < h - spare - 1f;
    }

    /**
     * {@code recorded} as it is while all it shows is on the page, which costs nothing, or else a node with the
     * page mirrored at its edges. An effect belongs on the node this gives back, and not on {@code recorded}.
     *
     * @param page the page's edges in the recording
     */
    public RenderNode around(RenderNode recorded, int w, int h, RectF page, float spare) {
        if (!past(page, w, h, spare)) return recorded;
        // On whole pixels inside the page: half a pixel of what's past it would show as a line.
        int left = (int) Math.ceil(Math.max(0f, page.left)), top = (int) Math.ceil(Math.max(0f, page.top));
        int right = (int) Math.floor(Math.min(w, page.right)), bottom = (int) Math.floor(Math.min(h, page.bottom));
        if (right <= left || bottom <= top) return recorded;
        around.setPosition(0, 0, w, h);
        RecordingCanvas canvas = around.beginRecording(w, h);
        try {
            for (int column = -1; column <= 1; column++) {
                int x0 = column < 0 ? 0 : column == 0 ? left : right, x1 = column < 0 ? left : column == 0 ? right : w;
                if (x1 <= x0) continue;
                for (int row = -1; row <= 1; row++) {
                    int y0 = row < 0 ? 0 : row == 0 ? top : bottom, y1 = row < 0 ? top : row == 0 ? bottom : h;
                    if (y1 <= y0) continue;
                    int save = canvas.save();
                    canvas.clipRect(x0, y0, x1, y1);
                    canvas.scale(column == 0 ? 1f : -1f, row == 0 ? 1f : -1f, column < 0 ? left : right, row < 0 ? top : bottom);
                    canvas.drawRenderNode(recorded);
                    canvas.restoreToCount(save);
                }
            }
        } finally {
            around.endRecording();
        }
        return around;
    }
}
