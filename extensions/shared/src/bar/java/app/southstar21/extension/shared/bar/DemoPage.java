package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

/** A few lines of a page, for the glass in an {@link OptionDemo} to show. */
@SuppressLint("ViewConstructor")
final class DemoPage extends View {
    private static final int LINE_DP = 22;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int back, ink;
    private final float density;
    private float scrolled;

    DemoPage(Context context, boolean dark) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        back = dark ? 0xFF000000 : 0xFFFFFFFF;
        ink = dark ? 0xFF4A4D52 : 0xFFC3C7CC;
    }

    /** How far it is scrolled, in dp. */
    void scroll(float dp) {
        if (scrolled == dp) return;
        scrolled = dp;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        canvas.drawColor(back);
        // The first line that isn't above the page altogether.
        int row = Math.max(0, (int) ((scrolled - 20) / LINE_DP));
        for (float y = (20 + row * LINE_DP - scrolled) * density; y < getHeight(); y += LINE_DP * density, row++) {
            paint.setColor(row % 5 == 2 ? 0xFF1D9BF0 : ink);
            float end = getWidth() - (24 + 40 * (row % 3)) * density;
            canvas.drawRoundRect(24 * density, y, end, y + 10 * density, 5 * density, 5 * density, paint);
        }
    }
}
