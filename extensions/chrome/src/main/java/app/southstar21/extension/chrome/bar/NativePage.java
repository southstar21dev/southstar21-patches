package app.southstar21.extension.chrome.bar;

import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewGroup;

/**
 * One of Chrome's own pages (the New tab page), which are views. It runs on behind the bar like a web page, and
 * its list gets the bar's height as padding, so that its end comes out above the bar.
 */
final class NativePage {
    /** How many views deep a page may keep its background, and its list. */
    private static final int COLOR_DEPTH = 3, LIST_DEPTH = 10;

    private ViewGroup list;
    /** The padding the list has without ours, and with it. */
    private int own, padded = -1;
    private int color;

    /**
     * @param pages what holds the page now, or null while a web page is open
     * @param room  the bar's height, or 0 while the page ends above it or there is none
     */
    void follow(ViewGroup pages, int room) {
        View page = pages == null ? null : shownIn(pages);
        color = page == null ? 0 : colorOf(page, COLOR_DEPTH);
        if (list != null && (page == null || !list.isAttachedToWindow() || !isIn(list, page))) letGo();
        if (page == null) return;
        if (list == null) list = listIn(page, page.getWidth(), LIST_DEPTH);
        if (list != null) pad(room);
    }

    /** The page's own color, or 0 for a web page. */
    int color() {
        return color;
    }

    void letGo() {
        if (list != null) pad(0);
        list = null;
        padded = -1;
    }

    private void pad(int room) {
        int now = list.getPaddingBottom();
        // Chrome sets it as well, for the gesture handle: ours comes on top of that.
        if (now != padded) own = now;
        padded = own + room;
        if (now == padded) return;
        if (room > 0) list.setClipToPadding(false);
        list.setPadding(list.getPaddingLeft(), list.getPaddingTop(), list.getPaddingRight(), padded);
    }

    private static boolean isIn(View view, View page) {
        for (Object at = view; at instanceof View; at = ((View) at).getParent()) if (at == page) return true;
        return false;
    }

    /** The view of the open page: over the surface web pages are drawn into, as wide as that. */
    private static View shownIn(ViewGroup pages) {
        for (int i = pages.getChildCount() - 1; i > 0; i--) {
            View child = pages.getChildAt(i);
            if (child.getVisibility() == View.VISIBLE && child.getHeight() > 0 && child.getWidth() == pages.getWidth()) return child;
        }
        return null;
    }

    /** What scrolls up and down in the page, as wide as it is. */
    private static ViewGroup listIn(View view, int width, int depth) {
        if (!(view instanceof ViewGroup) || view.getVisibility() != View.VISIBLE || view.getWidth() < width * 0.9f) return null;
        ViewGroup group = (ViewGroup) view;
        if (scrolls(group.getClass())) return group;
        for (int i = 0; depth > 0 && i < group.getChildCount(); i++) {
            ViewGroup found = listIn(group.getChildAt(i), width, depth - 1);
            if (found != null) return found;
        }
        return null;
    }

    private static boolean scrolls(Class<?> type) {
        for (; type != null; type = type.getSuperclass()) {
            String name = type.getName();
            if (name.equals("android.widget.ScrollView") || name.equals("androidx.recyclerview.widget.RecyclerView")
                    || name.equals("androidx.core.widget.NestedScrollView")) {
                return true;
            }
        }
        return false;
    }

    /** The plain color a view has behind everything else, or 0. */
    private static int colorOf(View view, int depth) {
        Drawable back = view.getBackground();
        if (back instanceof ColorDrawable && Color.alpha(((ColorDrawable) back).getColor()) == 255) {
            return ((ColorDrawable) back).getColor();
        }
        if (depth == 0 || !(view instanceof ViewGroup)) return 0;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || child.getWidth() != view.getWidth()) continue;
            int color = colorOf(child, depth - 1);
            if (color != 0) return color;
        }
        return 0;
    }
}
