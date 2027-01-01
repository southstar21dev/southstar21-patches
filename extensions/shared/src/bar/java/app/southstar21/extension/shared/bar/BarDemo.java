package app.southstar21.extension.shared.bar;

import android.app.Activity;
import android.graphics.RectF;
import android.view.View;

import java.util.List;

/**
 * The real bar as it is set now, at the bottom of a page the app draws, for a moving picture of something it
 * does ({@link OptionDemo}). Whoever moves the page or the bar says so each time.
 */
public final class BarDemo {
    private final BarPreview preview;

    /** @param page what is behind the bar, as large as {@link #view} */
    public BarDemo(Activity activity, View page, boolean dark) {
        this(activity, page, dark, BarStyle::get);
    }

    /** The bar as {@code source} has it. */
    BarDemo(Activity activity, View page, boolean dark, BarStyle.Source source) {
        preview = BarPreview.over(activity, page, source);
        preview.setDark(dark);
    }

    public View view() {
        return preview;
    }

    /** Something behind the bar moved. */
    public void moved() {
        preview.changed();
    }

    /** Other tabs than the app's own. */
    public void tabs(List<BarTab> tabs) {
        preview.bar.setTabs(tabs);
        moved();
    }

    /** The bar {@code px} higher than its gap has it, or lower with less than 0. */
    public void lift(int px) {
        android.widget.FrameLayout.LayoutParams lp = (android.widget.FrameLayout.LayoutParams) preview.bar.getLayoutParams();
        if (lp.bottomMargin == px) return;
        lp.bottomMargin = px;
        preview.bar.setLayoutParams(lp);
        moved();
    }

    /** See {@link FloatingBar#setShrink}. */
    public void shrink(float amount) {
        preview.controller.lens().setShrink(amount);
        moved();
    }

    /** See {@link FloatingBar#setAway}. */
    public void away(float amount) {
        preview.controller.lens().setAway(amount);
        moved();
    }

    /** Opens a tab: 0 to 4 along the bar, whatever number of them it has. Buttons are passed over. */
    void select(int tab) {
        preview.selectDemo(tab);
    }

    /** Where the middle of that tab is in {@link #view}, or NaN before the bar is there. */
    public float tabX(int tab) {
        return preview.demoTabX(tab);
    }

    /** A finger on the bar {@code x} px along {@link #view}, or moving there, or lifted. */
    void press(float x) {
        preview.controller.lens().beginPress(preview.toLens(x));
    }

    void drag(float x) {
        preview.controller.lens().dragTo(preview.toLens(x));
    }

    void letGo(float x) {
        preview.controller.lens().endDrag(preview.toLens(x));
    }

    /** See {@link FloatingBar#setRoom}. */
    public void room(int px) {
        preview.controller.setRoom(px);
        moved();
    }

    /** See {@link FloatingBar#setFit}: 0 for a bar from side to side, 1 for one as wide as its tabs need. */
    public void fit(float amount) {
        preview.controller.setFit(amount > 0f);
        preview.controller.fitBy(amount);
        moved();
    }

    /** See {@link FloatingBar#setAtSide}: whatever the width of this picture is. */
    public void atSide(boolean on) {
        preview.controller.setAtSide(on);
        moved();
    }

    /** See {@link FloatingBar#beside}. */
    public int beside() {
        return preview.controller.beside();
    }

    /** See {@link FloatingBar#setSide}, in place of the app's {@link BarApp#previewSide}. {@code still} without its way there. */
    public void side(BarSide button, boolean still) {
        preview.controller.setSide(button, still);
        moved();
    }

    /** See {@link FloatingBar#side(RectF)}. */
    public boolean side(RectF into) {
        return preview.controller.side(into);
    }

    /** See {@link FloatingBar#size}. */
    public float size() {
        return preview.controller.size();
    }

    /** See {@link FloatingBar#wholeHeight}. */
    public float wholeHeight() {
        return preview.controller.wholeHeight();
    }

    /** Where the bar is in {@link #view} while it's whole; empty before it is laid out. */
    public void bar(RectF into) {
        preview.bar(into);
    }
}
