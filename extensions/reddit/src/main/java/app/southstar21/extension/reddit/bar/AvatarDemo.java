package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.bar.DemoScreen;
import app.southstar21.extension.shared.bar.OptionDemo;

/** {@link Avatar#PLAIN}: the last tab with a made-up account's picture, and with Reddit's icon. */
@SuppressLint("ViewConstructor")
final class AvatarDemo extends OptionDemo {
    private static final long LENGTH = 1900;

    private final BarDemo bar;
    private final List<BarTab> plain, pictured = new ArrayList<>();
    private Boolean shown;

    AvatarDemo(Activity activity, boolean dark) {
        super(activity, dark);
        bar = new BarDemo(activity, new DemoPage(activity, dark), dark);
        plain = TabIcons.preview(activity);
        for (BarTab tab : plain) pictured.add("Profile".equals(tab.id) ? new BarTab(tab.id, tab.label, new Someone()) : tab);
        DemoScreen screen = new DemoScreen(activity, dark) {
            {
                fill(bar.view());
            }
        };
        picture(screen);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return LENGTH / 2;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        if (shown == null || shown != on) {
            shown = on;
            bar.tabs(on ? plain : pictured);
        }
        // The stage would rest before the glass has settled.
        if (at < LENGTH / 2) bar.moved();
    }

    /** Nobody's picture: a head and shoulders on a color. */
    private static final class Someone extends BarIcon {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path round = new Path();

        @Override
        public void draw(Canvas canvas, int size, int ink, boolean selected) {
            float half = size / 2f;
            canvas.save();
            round.rewind();
            round.addCircle(half, half, half, Path.Direction.CW);
            paint.setColor(0xFF46A3F0);
            canvas.drawCircle(half, half, half, paint);
            canvas.clipPath(round);
            paint.setColor(0xFFFF4500);
            canvas.drawCircle(half, size * 1.02f, size * 0.38f, paint);
            paint.setColor(0xFFFFE0C2);
            canvas.drawCircle(half, size * 0.42f, size * 0.21f, paint);
            canvas.restore();
        }
    }
}
