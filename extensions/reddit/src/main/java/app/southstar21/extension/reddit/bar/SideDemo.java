package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.app.Activity;

import app.southstar21.extension.shared.bar.BarDemo;
import app.southstar21.extension.shared.bar.FoldDemo;

/** {@link PageSide#ON}: on the unfolded phone the bar lies across the page's bottom, or stands beside it. */
@SuppressLint("ViewConstructor")
final class SideDemo extends FoldDemo {
    private final BarDemo standing;
    private final DemoPage page;

    SideDemo(Activity activity, boolean dark) {
        this(activity, dark, new DemoPage(activity, dark));
    }

    private SideDemo(Activity activity, boolean dark, DemoPage page) {
        this(activity, dark, page, new BarDemo(activity, page, dark));
    }

    private SideDemo(Activity activity, boolean dark, DemoPage page, BarDemo standing) {
        super(activity, dark, new BarDemo(activity, new DemoPage(activity, dark), dark).view(),
                new BarDemo(activity, new DemoPage(activity, dark), dark).view(), standing.view());
        this.page = page;
        this.standing = standing;
        standing.atSide(true);
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        page.beside(standing.beside());
        super.show(at, on, first);
    }
}
