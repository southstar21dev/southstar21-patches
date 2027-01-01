package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Outline;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

/** The lower part of a phone's screen for an {@link OptionDemo}: as wide as a phone, drawn smaller, with a rim. */
@SuppressLint("ViewConstructor")
public class DemoScreen extends FrameLayout {
    private static final int WIDTH_DP = 375, ROUND_DP = 24;
    private static final float SCALE = 0.7f;

    protected final float density;
    /** What is on the screen goes in here. */
    protected final FrameLayout inside;

    public DemoScreen(Context context, boolean dark) {
        super(context);
        density = getResources().getDisplayMetrics().density;
        inside = new FrameLayout(context);
        inside.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), ROUND_DP / SCALE * density);
            }
        });
        inside.setClipToOutline(true);
        GradientDrawable rim = new GradientDrawable();
        rim.setCornerRadius(ROUND_DP / SCALE * density);
        rim.setStroke(Math.round(1.4f * density), dark ? 0xFF33363B : 0xFFD9DEE3);
        inside.setForeground(rim);
        inside.setPivotX(0f);
        inside.setPivotY(0f);
        inside.setScaleX(SCALE);
        inside.setScaleY(SCALE);
        addView(inside);
    }

    /** Over what's there, as large as the screen. */
    protected final void fill(View view) {
        inside.addView(view, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(width, height);
        inside.measure(MeasureSpec.makeMeasureSpec(Math.min(Math.round(WIDTH_DP * density), (int) (width / SCALE)), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((int) (height / SCALE), MeasureSpec.EXACTLY));
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int x = Math.round((right - left - inside.getMeasuredWidth() * SCALE) / 2f);
        inside.layout(x, 0, x + inside.getMeasuredWidth(), inside.getMeasuredHeight());
    }
}
