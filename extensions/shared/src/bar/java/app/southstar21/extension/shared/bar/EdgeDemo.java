package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** {@link BarSettings#FROSTED_EDGE} and {@link BarSettings#EDGE_ONLY}: a page that scrolls under the bar. */
@SuppressLint("ViewConstructor")
final class EdgeDemo extends OptionDemo {
    private static final long LENGTH = 3600;
    private static final int WAY_DP = 130;

    private final DemoPage page;
    private final DemoStyles styles;
    private final BarDemo bar;

    EdgeDemo(Activity activity, boolean dark, BooleanSetting setting) {
        super(activity, dark);
        Map<String, Integer> off = new HashMap<>();
        // Nothing is behind the docked bar: one that floats shows what it means.
        if (!BarSettings.floats()) off.put(BarSettings.EXPRESSIVE_BAR.key, 0);
        if (setting == BarSettings.EDGE_ONLY) off.put(BarSettings.FROSTED_EDGE.key, 1);
        off.put(setting.key, 0);
        styles = new DemoStyles(off, Collections.singletonMap(setting.key, 1));
        page = new DemoPage(activity, dark);
        bar = new BarDemo(activity, page, dark, styles);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        picture(screen);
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
        styles.isOn = on;
        page.scroll(LightweightDemo.scrolled(at, LENGTH, WAY_DP));
        bar.moved();
    }
}
