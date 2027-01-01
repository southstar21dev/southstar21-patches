package app.southstar21.extension.x.navbar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** A page of made-up posts in X's look, for the moving pictures in the settings: shapes only, nobody's words. */
@SuppressLint("ViewConstructor")
class DemoPage extends View {
    static final int AVATAR_DP = 38, SIDE_DP = 14;
    private static final int[][] PICTURES = {{0xFF5B7CFA, 0xFFB36BE8}, {0xFFFF9A6B, 0xFFE8548F},
            {0xFF27B7A5, 0xFF2D6FD2}, {0xFFF2B84B, 0xFFEF6F53}};
    private static final int[] PEOPLE = {0xFF7C8CF8, 0xFFF08A5D, 0xFF3FB8A9, 0xFFC76BD9, 0xFFE0A43A, 0xFF5AA2E8};

    final float density;
    final int page, ink, soft, line, accent;
    final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    DemoPage(Context context, boolean dark) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        page = dark ? 0xFF000000 : 0xFFFFFFFF;
        ink = dark ? 0xFFE7E9EA : 0xFF0F1419;
        soft = dark ? 0xFF3E4144 : 0xFFCFD9DE;
        line = dark ? 0xFF2F3336 : 0xFFE6ECF0;
        accent = XApp.INSTANCE.badgeColor(dark);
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
        posts(canvas, 0, header(canvas, 0, width), width, height, 0);
    }

    /** What's over the posts: someone's picture and two tabs, the first one open. Returns where it ends. */
    final float header(Canvas canvas, float left, float right) {
        float middle = (left + right) / 2f;
        dot(canvas, left + SIDE_DP + 13, 30, 13, PEOPLE[1]);
        fill(canvas, middle - 66, 26, middle - 18, 34, 4, ink);
        fill(canvas, middle + 22, 26, middle + 66, 34, 4, soft);
        fill(canvas, middle - 66, 49, middle - 18, 52, 1.5f, accent);
        fill(canvas, left, 52, right, 53, 0, line);
        return 53;
    }

    /** Posts from {@code top} down to {@code bottom}, every other one with a picture. */
    final void posts(Canvas canvas, float left, float top, float right, float bottom, int first) {
        for (int i = first; top < bottom; i++) top = post(canvas, left, top, right, i, i % 2 == 0 ? 118 : 0);
    }

    final float post(Canvas canvas, float left, float top, float right, int kind, float picture) {
        float x = left + SIDE_DP + AVATAR_DP + 10, end = right - SIDE_DP, y = top + 14, room = end - x;
        dot(canvas, left + SIDE_DP + AVATAR_DP / 2f, y + AVATAR_DP / 2f, AVATAR_DP / 2f, PEOPLE[kind % PEOPLE.length]);
        fill(canvas, x, y + 2, x + 74, y + 11, 4.5f, ink);
        fill(canvas, x + 82, y + 3, x + 128, y + 10, 3.5f, soft);
        y += 20;
        fill(canvas, x, y, x + room * 0.94f, y + 8, 4, mix(ink));
        fill(canvas, x, y + 14, x + room * (kind % 3 == 0 ? 0.62f : 0.78f), y + 22, 4, mix(ink));
        y += 32;
        if (picture > 0) {
            picture(canvas, x, y, end, y + picture, kind);
            y += picture + 10;
        }
        for (int i = 0; i < 4; i++) fill(canvas, x + i * room * 0.29f, y, x + i * room * 0.29f + 22, y + 8, 4, soft);
        y += 20;
        fill(canvas, left, y, right, y + 1, 0, line);
        return y + 1;
    }

    final void picture(Canvas canvas, float left, float top, float right, float bottom, int kind) {
        int[] colors = PICTURES[kind / 2 % PICTURES.length];
        paint.setShader(new LinearGradient(left, top, right, bottom, colors[0], colors[1], Shader.TileMode.CLAMP));
        fill(canvas, left, top, right, bottom, 14, 0xFFFFFFFF);
        paint.setShader(null);
        float size = bottom - top;
        dot(canvas, right - size * 0.42f, top + size * 0.36f, size * 0.15f, 0x73FFFFFF);
    }

    /** The words of a post, a little less strong than its name. */
    static int mix(int ink) {
        return ink & 0x00FFFFFF | 0xB8000000;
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
