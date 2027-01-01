package app.southstar21.extension.youtube.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.BarPane;
import app.southstar21.extension.shared.bar.DemoScreen;
import app.southstar21.extension.shared.bar.OptionDemo;

/** {@link MiniplayerGlass#ON}: a feed scrolls behind the real bar and a miniplayer, which is plain and then like the bar. */
@SuppressLint("ViewConstructor")
final class MiniplayerDemo extends OptionDemo {
    private static final long LENGTH = 3600, CHANGE = 320;
    private static final int WAY_DP = 190, MARGIN_DP = 8;

    private final Screen screen;

    MiniplayerDemo(Activity activity, boolean dark) {
        super(activity, dark);
        screen = new Screen(activity, dark);
        picture(screen);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return LENGTH / 4;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        // There and back, slowest at both ends.
        float scrolled = (1f - (float) Math.cos(2 * Math.PI * at / LENGTH)) / 2f;
        float changed = first ? 1f : part(at, 0, CHANGE);
        screen.show(scrolled * WAY_DP * density, on ? changed : 1f - changed);
    }

    private static final class Screen extends DemoScreen {
        private final View feed;
        private final Mini mini;
        private final BarDemo bar;
        private final RectF place = new RectF();

        Screen(Activity activity, boolean dark) {
            super(activity, dark);
            FrameLayout page = new FrameLayout(activity);
            feed = new Feed(activity, dark);
            page.addView(feed, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.round(1100 * density)));
            mini = new Mini(activity, dark);
            LayoutParams lp = new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    Math.round(MiniplayerGlass.HEIGHT_DP * density), Gravity.TOP);
            lp.leftMargin = lp.rightMargin = Math.round(MARGIN_DP * density);
            page.addView(mini, lp);
            mini.setVisibility(INVISIBLE);
            // Behind the bar too, as in YouTube.
            bar = new BarDemo(activity, page, dark);
            fill(bar.view());
        }

        void show(float scrolled, float glass) {
            feed.setTranslationY(-scrolled);
            bar.moved();
            bar.bar(place);
            if (place.isEmpty()) return;
            mini.setTranslationY(place.top - MARGIN_DP * density - mini.getHeight());
            mini.glass(glass);
            if (mini.getVisibility() != VISIBLE) mini.setVisibility(VISIBLE);
        }
    }

    /** A made-up feed: shapes only. */
    private static final class Feed extends View {
        private static final int[][] PICTURES = {{0xFFFF9A6B, 0xFFE8548F}, {0xFF27B7A5, 0xFF2D6FD2}, {0xFFF2B84B, 0xFFEF6F53},
                {0xFF5B7CFA, 0xFFB36BE8}};
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final int page, ink, soft;

        Feed(Context context, boolean dark) {
            super(context);
            page = dark ? 0xFF0F0F0F : 0xFFFFFFFF;
            ink = dark ? 0xFFF1F1F1 : 0xFF0F0F0F;
            soft = dark ? 0xFF4A4A4A : 0xFFD0D0D0;
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            canvas.scale(density, density);
            canvas.drawColor(page);
            float width = getWidth() / density, picture = 150;
            int i = 0;
            for (float y = 0; y < getHeight() / density; y += picture + 64, i++) {
                int[] colors = PICTURES[i % PICTURES.length];
                paint.setColor(0xFFFFFFFF);
                paint.setShader(new LinearGradient(0, y, width, y + picture, colors[0], colors[1], Shader.TileMode.CLAMP));
                canvas.drawRoundRect(12, y, width - 12, y + picture, 12, 12, paint);
                paint.setShader(null);
                paint.setColor(colors[1]);
                canvas.drawCircle(30, y + picture + 28, 17, paint);
                paint.setColor(ink);
                canvas.drawRoundRect(58, y + picture + 15, width - 60, y + picture + 24, 4, 4, paint);
                paint.setColor(soft);
                canvas.drawRoundRect(58, y + picture + 32, width - 130, y + picture + 40, 4, 4, paint);
            }
        }
    }

    /** The Minimal miniplayer: the video, two lines and two buttons. */
    private static final class Mini extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path play = new Path();
        private final Rect all = new Rect();
        private final BarPane pane;
        private final boolean dark;
        private float glass = -1f;

        Mini(Context context, boolean dark) {
            super(context);
            this.dark = dark;
            pane = new BarPane(this, null);
            setBackground(pane);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeCap(Paint.Cap.ROUND);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), pane.radius());
                }
            });
            setClipToOutline(true);
        }

        /** @param glass 0 for how YouTube has it, 1 for the bar's look */
        void glass(float glass) {
            all.set(0, 0, getWidth(), getHeight());
            pane.update(all, glass, dark);
            if (this.glass == glass) return;
            this.glass = glass;
            invalidateOutline();
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float density = getResources().getDisplayMetrics().density;
            canvas.scale(density, density);
            float width = getWidth() / density, height = getHeight() / density, middle = height / 2f, video = height * 16f / 9f;
            if (glass < 1f) {
                paint.setShader(null);
                paint.setColor(dark ? 0xFF212121 : 0xFFFFFFFF);
                paint.setAlpha(Math.round(255 * (1f - Math.max(0f, glass))));
                canvas.drawRect(0, 0, width, height, paint);
            }
            paint.setColor(0xFFFFFFFF);
            paint.setShader(new LinearGradient(0, 0, video, height, 0xFF6A5BE8, 0xFF2BB3C0, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, video, height, paint);
            paint.setShader(null);
            paint.setColor(0x66FFFFFF);
            canvas.drawCircle(video * 0.62f, middle, 11, paint);
            int ink = dark ? 0xFFFFFFFF : 0xFF0F0F0F;
            paint.setColor(ink);
            canvas.drawRoundRect(video + 12, middle - 11, width - 112, middle - 3, 4, 4, paint);
            paint.setAlpha(140);
            canvas.drawRoundRect(video + 12, middle + 4, width - 150, middle + 11, 3.5f, 3.5f, paint);
            float x = width - 76;
            paint.setAlpha(255);
            play.rewind();
            play.moveTo(x - 6, middle - 8);
            play.lineTo(x + 8, middle);
            play.lineTo(x - 6, middle + 8);
            play.close();
            canvas.drawPath(play, paint);
            x = width - 30;
            line.setColor(ink);
            line.setStrokeWidth(2f);
            canvas.drawLine(x - 7, middle - 7, x + 7, middle + 7, line);
            canvas.drawLine(x - 7, middle + 7, x + 7, middle - 7, line);
        }
    }
}
