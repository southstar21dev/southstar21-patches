package app.southstar21.extension.x.navbar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.OptionDemo;

/**
 * {@link ReplyBox#SHRINKS}: an open post scrolled down and up again. The bar gets smaller either way; on, the box
 * for a reply goes with it, and off, it stays as it is.
 */
@SuppressLint("ViewConstructor")
final class ReplyDemo extends OptionDemo {
    private static final long REST = 600, SCROLL = 1300, HOLD = 1200, SHRINK = 380;
    private static final PathInterpolator DRAG = new PathInterpolator(0.4f, 0f, 0.2f, 1f), EASE = new PathInterpolator(0.25f, 0.8f, 0.3f, 1f);
    private static final int WIDTH_DP = 375, SCROLL_DP = 250, BOX_DP = 52, GAP_DP = 8;
    private static final float SCALE = 0.7f;
    private static final int ROUND_DP = 24;

    private final Screen screen;

    ReplyDemo(Activity activity, boolean dark) {
        super(activity, dark);
        screen = new Screen(activity, dark);
        picture(screen);
    }

    @Override
    protected long length() {
        return REST + SCROLL + HOLD + SCROLL + REST;
    }

    @Override
    protected long still() {
        return REST + SCROLL;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        long back = REST + SCROLL + HOLD;
        float scrolled = DRAG.getInterpolation(part(at, REST, SCROLL)) - DRAG.getInterpolation(part(at, back, SCROLL));
        // As the finger sets off.
        float shrunk = EASE.getInterpolation(part(at, REST + 220, SHRINK)) - EASE.getInterpolation(part(at, back + 220, SHRINK));
        screen.show(scrolled, shrunk, on);
    }

    /** The lower part of X's screen: the page under its header, the box and the real bar. */
    private static final class Screen extends FrameLayout {
        private final float density;
        private final FrameLayout inside;
        private final View post;
        private final View box;
        private final BarDemo bar;
        private final RectF place = new RectF();
        private float scrolled = -1f, shrunk = -1f;

        Screen(Activity activity, boolean dark) {
            super(activity);
            density = getResources().getDisplayMetrics().density;
            inside = new FrameLayout(activity);
            inside.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), ROUND_DP / SCALE * density);
                }
            });
            inside.setClipToOutline(true);
            FrameLayout page = new FrameLayout(activity);
            post = new OpenPost(activity, dark);
            page.addView(post, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(900 * density)));
            page.addView(new Header(activity, dark), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(52 * density)));
            bar = new BarDemo(activity, page, dark);
            inside.addView(bar.view(), new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            box = new Box(activity, dark);
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(BOX_DP * density), Gravity.TOP);
            lp.leftMargin = lp.rightMargin = Math.round(14 * density);
            inside.addView(box, lp);
            box.setVisibility(INVISIBLE);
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

        void show(float scrolled, float shrunk, boolean on) {
            if (this.scrolled != scrolled) {
                this.scrolled = scrolled;
                post.setTranslationY(-scrolled * SCROLL_DP * density);
                bar.moved();
            }
            if (this.shrunk != shrunk) {
                this.shrunk = shrunk;
                bar.shrink(shrunk);
            }
            bar.bar(place);
            if (place.isEmpty()) return;
            // Where the bar is folded rather than made smaller, the box is as small as a bar would be.
            float size = bar.size() < 1f ? bar.size() : 1f - 0.17f * shrunk;
            ReplyBox.Size now = ReplyBox.size(size, on ? 1f : 0f, bar.wholeHeight());
            float down = ReplyBox.lowered(now, box.getHeight());
            box.setScaleX(now.scale);
            box.setScaleY(now.scale);
            box.setTranslationY(place.top - GAP_DP * density - box.getHeight() + down);
            if (box.getVisibility() != VISIBLE) box.setVisibility(VISIBLE);
        }
    }

    /** A post with a picture, and what others said to it. */
    private static final class OpenPost extends DemoPage {
        OpenPost(Context context, boolean dark) {
            super(context, dark);
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            float y = post(canvas, 0, 52, width, 0, 150);
            for (int i = 3; y < height; i++) y = post(canvas, 0, y, width, i, i == 6 ? 110 : 0);
        }
    }

    private static final class Header extends DemoPage {
        Header(Context context, boolean dark) {
            super(context, dark);
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, 0, page);
            paint.setStrokeWidth(2.2f);
            paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
            paint.setColor(ink);
            canvas.drawLine(18, 27, 34, 27, paint);
            canvas.drawLine(18, 27, 25, 20, paint);
            canvas.drawLine(18, 27, 25, 34, paint);
            fill(canvas, 54, 22, 104, 32, 5, ink);
            fill(canvas, 0, height - 1, width, height, 0, line);
        }
    }

    /** X's box: someone's picture, a hint and the button to send it. */
    private static final class Box extends DemoPage {
        private final int ground;

        Box(Context context, boolean dark) {
            super(context, dark);
            ground = dark ? 0xFF202327 : 0xFFEFF3F4;
        }

        @Override
        void paint(Canvas canvas, float width, float height) {
            fill(canvas, 0, 0, width, height, height / 2f, line);
            fill(canvas, 1, 1, width - 1, height - 1, height / 2f - 1, ground);
            dot(canvas, height / 2f, height / 2f, 16, 0xFFF08A5D);
            fill(canvas, height + 2, height / 2f - 4, height + 108, height / 2f + 4, 4, soft);
            fill(canvas, width - 74, height / 2f - 16, width - 10, height / 2f + 16, 16, accent);
            fill(canvas, width - 58, height / 2f - 3.5f, width - 26, height / 2f + 3.5f, 3.5f, 0xFFFFFFFF);
        }
    }
}
