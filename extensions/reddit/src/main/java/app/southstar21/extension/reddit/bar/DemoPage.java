package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Home with made-up posts, for the moving pictures in the settings: shapes only, nobody's words. */
@SuppressLint("ViewConstructor")
class DemoPage extends View {
    static final int HEADER_DP = 56, SIDE_DP = 16;
    private static final int[][] PICTURES = {{0xFFFF8A5B, 0xFFE8548F}, {0xFF4C8DF6, 0xFF7A5CF0},
            {0xFF27B7A5, 0xFF2D6FD2}, {0xFFF2B84B, 0xFFEF6F53}};
    private static final int[] COMMUNITIES = {0xFF46A3F0, 0xFFF08A5D, 0xFF3FB8A9, 0xFFC76BD9, 0xFFE0A43A};

    final float density;
    final int page, ink, soft, line;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    /** What a bar at the side takes at the start, in dp. */
    private float beside;

    DemoPage(Context context, boolean dark) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        page = dark ? 0xFF0E1113 : 0xFFFFFFFF;
        ink = dark ? 0xFFE8ECEE : 0xFF14181A;
        soft = dark ? 0xFF3B4347 : 0xFFD5DCDF;
        line = dark ? 0xFF23292C : 0xFFE9EDEF;
    }

    void beside(int px) {
        float dp = px / density;
        if (beside == dp) return;
        beside = dp;
        invalidate();
    }

    @Override
    protected final void onDraw(Canvas canvas) {
        canvas.save();
        canvas.scale(density, density);
        float width = getWidth() / density;
        // Only shapes: turned around where the app reads from right to left.
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) canvas.scale(-1f, 1f, width / 2f, 0f);
        paint(canvas, width, getHeight() / density);
        canvas.restore();
    }

    /** Draws the page in dp. */
    void paint(Canvas canvas, float width, float height) {
        fill(canvas, 0, 0, width, height, 0, page);
        posts(canvas, beside, header(canvas, beside, width), width, height);
    }

    /** The menu button, the feed's name, search and a picture. Returns where it ends. */
    private float header(Canvas canvas, float left, float right) {
        float y = HEADER_DP / 2f;
        for (int i = -1; i <= 1; i++) fill(canvas, left + SIDE_DP, y + 6 * i - 1.1f, left + SIDE_DP + 20, y + 6 * i + 1.1f, 1.1f, ink);
        fill(canvas, left + 54, y - 7, left + 132, y + 7, 7, 0xFFFF4500);
        glass(canvas, right - searchFromEnd(), y);
        dot(canvas, right - SIDE_DP - 14, y, 14, COMMUNITIES[1]);
        return HEADER_DP;
    }

    /** How far the search icon's middle is from the header's end. */
    static float searchFromEnd() {
        return SIDE_DP + 28 + 32;
    }

    final void glass(Canvas canvas, float x, float y) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(2.2f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(ink);
        canvas.drawCircle(x - 1.5f, y - 1.5f, 7.5f, paint);
        canvas.drawLine(x + 4, y + 4, x + 9, y + 9, paint);
        paint.setStyle(Paint.Style.FILL);
    }

    private void posts(Canvas canvas, float left, float top, float right, float bottom) {
        for (int i = 0; top < bottom; i++) top = post(canvas, left, top, right, i);
    }

    private float post(Canvas canvas, float left, float top, float right, int kind) {
        float x = left + SIDE_DP, end = right - SIDE_DP, y = top + 12, room = end - x;
        dot(canvas, x + 11, y + 11, 11, COMMUNITIES[kind % COMMUNITIES.length]);
        fill(canvas, x + 30, y + 7, x + 30 + 82, y + 15, 4, soft);
        y += 32;
        fill(canvas, x, y, x + room * 0.92f, y + 10, 5, ink);
        fill(canvas, x, y + 17, x + room * (kind % 2 == 0 ? 0.55f : 0.7f), y + 27, 5, ink);
        y += 38;
        if (kind % 2 == 0) {
            picture(canvas, x, y, end, y + 132, kind / 2);
            y += 142;
        }
        fill(canvas, x, y, x + 78, y + 26, 13, line);
        fill(canvas, x + 86, y, x + 144, y + 26, 13, line);
        fill(canvas, end - 58, y, end, y + 26, 13, line);
        fill(canvas, x + 14, y + 9, x + 64, y + 17, 4, soft);
        fill(canvas, x + 100, y + 9, x + 130, y + 17, 4, soft);
        fill(canvas, end - 44, y + 9, end - 14, y + 17, 4, soft);
        y += 38;
        fill(canvas, left, y, right, y + 1, 0, line);
        return y + 1;
    }

    private void picture(Canvas canvas, float left, float top, float right, float bottom, int kind) {
        int[] colors = PICTURES[kind % PICTURES.length];
        paint.setShader(new LinearGradient(left, top, right, bottom, colors[0], colors[1], Shader.TileMode.CLAMP));
        fill(canvas, left, top, right, bottom, 16, 0xFFFFFFFF);
        paint.setShader(null);
        float size = bottom - top;
        dot(canvas, right - size * 0.42f, top + size * 0.36f, size * 0.15f, 0x73FFFFFF);
    }

    final void fill(Canvas canvas, float left, float top, float right, float bottom, float round, int color) {
        paint.setColor(color);
        rect.set(left, top, right, bottom);
        canvas.drawRoundRect(rect, round, round, paint);
    }

    final void dot(Canvas canvas, float x, float y, float radius, int color) {
        paint.setColor(color);
        canvas.drawCircle(x, y, radius, paint);
    }
}
