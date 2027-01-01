package app.southstar21.extension.shared.liquidglass;

import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.RectF;
import android.view.View;

/**
 * The bar standing at the side of a wide screen. It's
 * the same bar, turned a quarter as a whole: its glass, selection, drags and taps go on along its
 * own length, and only what depends on where up is on the screen has to know. Its first tab is at
 * the top and its bottom edge at the screen's: turned clockwise at the left edge, and the other way
 * at the right one for right to left languages.
 */
public final class SideBar {
    /** From this smallest width on Android calls a screen a tablet's. An unfolded phone's is wider too. */
    public static final int WIDE_DP = 600;

    private SideBar() {
    }

    public static float turn(boolean right) {
        return right ? -90f : 90f;
    }

    /**
     * The pivot that brings a view's point ({@code ax}, {@code ay}) to ({@code tx}, {@code ty}) with
     * the quarter turn alone, both from the view's untouched top left corner. The view's
     * translations stay free that way.
     */
    public static void pivot(float ax, float ay, float tx, float ty, boolean right, float[] out) {
        if (right) {
            float difference = tx - ay, sum = ty + ax;
            out[0] = (sum + difference) / 2f;
            out[1] = (sum - difference) / 2f;
        } else {
            float sum = tx + ay, difference = ty - ax;
            out[0] = (sum - difference) / 2f;
            out[1] = (sum + difference) / 2f;
        }
    }

    /** The pivot in the view's middle again, where it is until something sets one. */
    public static void pivotBack(View view) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
            view.resetPivot();
        } else {
            view.setPivotX(view.getWidth() / 2f);
            view.setPivotY(view.getHeight() / 2f);
        }
    }

    /** A direction on the screen as the turned bar has it. */
    public static float alongX(float x, float y, float turn) {
        return turn == 0f ? x : turn > 0f ? y : -y;
    }

    public static float alongY(float x, float y, float turn) {
        return turn == 0f ? y : turn > 0f ? -x : x;
    }

    /** Sets {@code canvas} up to draw {@code view}'s siblings with the view's point ({@code x}, {@code y}) at its origin. */
    public static void drawBeside(Canvas canvas, View view, float x, float y) {
        if (view.getRotation() == 0f) {
            canvas.translate(-(view.getLeft() + view.getTranslationX() + x), -(view.getTop() + view.getTranslationY() + y));
            return;
        }
        Matrix back = new Matrix();
        view.getMatrix().invert(back);
        canvas.translate(-x, -y);
        canvas.concat(back);
        canvas.translate(-view.getLeft(), -view.getTop());
    }

    /**
     * Clips {@code canvas} to {@code view}'s clip bounds, which only the renderer keeps to: drawn into a
     * recording a view ignores them, and the pager's next page showed in the glass beside the page.
     */
    public static void clipTo(Canvas canvas, View view) {
        android.graphics.Rect clip = view.getClipBounds();
        if (clip == null) return;
        float x = view.getLeft() + view.getTranslationX(), y = view.getTop() + view.getTranslationY();
        canvas.clipRect(x + clip.left, y + clip.top, x + clip.right, y + clip.bottom);
    }

    /** Turns {@code canvas} as {@code view} is, for what draws the view by its place alone (see Siblings). */
    public static void turnFor(Canvas canvas, View view) {
        if (view.getRotation() == 0f) return;
        canvas.translate(view.getLeft(), view.getTop());
        canvas.concat(view.getMatrix());
        canvas.translate(-view.getLeft() - view.getTranslationX(), -view.getTop() - view.getTranslationY());
    }

    /** Moves {@code rect} from {@code view}'s coordinates to its parent's. */
    public static void toParent(View view, RectF rect) {
        view.getMatrix().mapRect(rect);
        rect.offset(view.getLeft(), view.getTop());
    }

    /**
     * Gradients drawn from 0 to 1 down a shape: from {@code from} to {@code from + length} down the
     * screen, whichever way the bar is turned. Both along the bar's length while it stands.
     */
    public static void down(Matrix matrix, RectF pill, float length, float turn) {
        matrix.setScale(1f, length);
        if (turn == 0f) {
            matrix.postTranslate(0f, pill.bottom - length);
        } else if (turn > 0f) {
            matrix.postRotate(-90f);
            matrix.postTranslate(pill.right - length, 0f);
        } else {
            matrix.postRotate(90f);
            matrix.postTranslate(pill.left + length, 0f);
        }
    }
}
