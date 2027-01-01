package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.animation.PathInterpolator;

import java.util.Collections;

import app.southstar21.extension.shared.settings.Tr;

/**
 * What the bar does while a page is scrolled down and up again: {@link BarSettings#SHRINK_ON_SCROLL},
 * {@link BarSettings#SCROLL_ACTION} and {@link BarStyle#SHRUNK_SIZE}.
 */
@SuppressLint("ViewConstructor")
final class ScrollDemo extends OptionDemo {
    private static final long REST = 500, SCROLL = 1100, HOLD = 1000, MOVE = 380;
    /** The bar sets off this long after the page. */
    private static final long LATER = 180;
    private static final int WAY_DP = 170;
    private static final PathInterpolator DRAG = new PathInterpolator(0.4f, 0f, 0.2f, 1f), EASE = new PathInterpolator(0.25f, 0.8f, 0.3f, 1f);

    private final Setting setting;
    private final DemoPage page;
    private final BarDemo bar;

    ScrollDemo(Activity activity, boolean dark, Setting setting) {
        super(activity, dark);
        this.setting = setting;
        page = new DemoPage(activity, dark);
        BarStyle.Source whole = BarStyle::get;
        // The Expressive bars have no shrunk size: what it means shows on the solid one.
        if (setting == BarStyle.SHRUNK_SIZE) whole = with(BarSettings.EXPRESSIVE);
        // And the docked one stays where it is: one that floats shows what it means.
        else if (setting == BarSettings.SHRINK_ON_SCROLL && !BarSettings.floats()
                && BarSettings.SCROLL_ACTION.get() == BarSettings.SCROLL_SHRINK) whole = with(BarSettings.EXPRESSIVE_BAR);
        bar = new BarDemo(activity, page, dark, whole);
        DemoScreen screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        picture(screen);
    }

    /** The bar as it is set now, but with {@code setting} at its first value. */
    private static DemoStyles with(Setting setting) {
        return new DemoStyles(Collections.emptyMap(), Collections.singletonMap(setting.key, 0));
    }

    @Override
    protected String word(boolean on) {
        if (setting == BarSettings.SCROLL_ACTION) return Tr.t(BarSettings.SCROLL_ACTION.labels[on ? BarSettings.SCROLL_HIDE : BarSettings.SCROLL_SHRINK]);
        if (setting == BarStyle.SHRUNK_SIZE) return (on ? BarStyle.SHRUNK_SIZE.get() : 100) + "%";
        return super.word(on);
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
        page.scroll(WAY_DP * (DRAG.getInterpolation(part(at, REST, SCROLL)) - DRAG.getInterpolation(part(at, back, SCROLL))));
        float amount = EASE.getInterpolation(part(at, REST + LATER, MOVE)) - EASE.getInterpolation(part(at, back + LATER, MOVE));
        boolean action = setting == BarSettings.SCROLL_ACTION;
        boolean hides = action ? on : on && setting == BarSettings.SHRINK_ON_SCROLL && BarSettings.SCROLL_ACTION.get() == BarSettings.SCROLL_HIDE;
        boolean shrinks = !hides && (on || action);
        bar.away(hides ? amount : 0f);
        bar.shrink(shrinks ? amount : 0f);
    }
}
