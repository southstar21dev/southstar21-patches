package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

/** {@link Performance#LIGHTER_MENU}: a page of the menu with a picture at its top that moves, then stands still. */
@SuppressLint("ViewConstructor")
final class LighterMenuDemo extends OptionDemo {
    private static final long LENGTH = 3000;
    private static final int WAY_DP = 110, PICTURE_DP = 190, SIDE_DP = 18, ROUND_DP = 26;

    private final DemoPage page;
    private final BarDemo bar;

    LighterMenuDemo(Activity activity, boolean dark) {
        super(activity, dark);
        page = new DemoPage(activity, dark);
        bar = new BarDemo(activity, page, dark);
        FrameLayout top = new FrameLayout(activity);
        top.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(ROUND_DP));
            }
        });
        top.setClipToOutline(true);
        top.addView(bar.view(), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout menu = new FrameLayout(activity);
        menu.addView(new Rows(activity, dark), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(PICTURE_DP), Gravity.TOP);
        lp.setMargins(dp(SIDE_DP), dp(SIDE_DP), dp(SIDE_DP), 0);
        menu.addView(top, lp);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(menu);
        picture(screen);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return 0;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        page.scroll(on ? 0f : LightweightDemo.scrolled(at, LENGTH, WAY_DP));
        if (!on) bar.moved();
    }

    /** The rows under the picture, each with a name, a line and a switch. */
    private static final class Rows extends View {
        private static final int ROW_DP = 58;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean dark;
        private final float density;

        Rows(Context context, boolean dark) {
            super(context);
            this.dark = dark;
            density = getResources().getDisplayMetrics().density;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(dark ? 0xFF101113 : 0xFFF2F3F5);
            float left = SIDE_DP * density, right = getWidth() - left;
            for (float y = (2 * SIDE_DP + PICTURE_DP) * density; y < getHeight(); y += (ROW_DP + 10) * density) {
                paint.setColor(dark ? 0xFF1D1F22 : 0xFFFFFFFF);
                round(canvas, left, y, right, y + ROW_DP * density, 18);
                paint.setColor(dark ? 0xFF6A6E75 : 0xFFA9AEB5);
                round(canvas, left + 18 * density, y + 16 * density, left + 140 * density, y + 26 * density, 5);
                paint.setColor(dark ? 0xFF3A3D42 : 0xFFDCDFE3);
                round(canvas, left + 18 * density, y + 34 * density, left + 200 * density, y + 42 * density, 4);
                round(canvas, right - 62 * density, y + 17 * density, right - 18 * density, y + 41 * density, 12);
            }
        }

        private void round(Canvas canvas, float l, float t, float r, float b, int roundDp) {
            canvas.drawRoundRect(l, t, r, b, roundDp * density, roundDp * density, paint);
        }
    }
}
