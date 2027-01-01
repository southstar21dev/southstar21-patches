package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;

import java.util.HashMap;
import java.util.Map;

/**
 * {@link Performance#LIGHTWEIGHT_GLASS}: the real glass bar over a page that scrolls, as it is set now, with
 * the one glass and then with the other. For someone with another style it's the glass theirs would be.
 */
@SuppressLint("ViewConstructor")
final class LightweightDemo extends OptionDemo {
    private static final long LENGTH = 3600;
    /** How far the page goes and comes back, in dp. */
    private static final int WAY_DP = 130;

    private final DemoPage page;
    private final BarDemo bar;
    private boolean light;
    private BarStyle full, lightweight;
    private int version = -1;

    LightweightDemo(Activity activity, boolean dark) {
        super(activity, dark);
        page = new DemoPage(activity, dark);
        bar = new BarDemo(activity, page, dark, this::style);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        picture(screen);
    }

    private BarStyle style() {
        int now = BarStyle.get().version;
        if (full == null || version != now) {
            version = now;
            full = glass(false);
            lightweight = glass(true);
        }
        return light ? lightweight : full;
    }

    /** What is set now, as glass of the one kind or the other. */
    static BarStyle glass(boolean light) {
        Map<String, Integer> set = new HashMap<>();
        set.put(BarSettings.SOLID.key, 0);
        set.put(BarSettings.EXPRESSIVE.key, 0);
        set.put(Performance.LIGHTWEIGHT_GLASS.key, light ? 1 : 0);
        return BarStyle.withOverrides(set);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return LENGTH / 3;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        light = on;
        page.scroll(scrolled(at, LENGTH, WAY_DP));
        bar.moved();
    }

    /** There and back in {@code length} ms, softly at both ends: it can go on from the start. */
    static float scrolled(long at, long length, float way) {
        return way * (1f - (float) Math.cos(2 * Math.PI * at / length)) / 2f;
    }
}
