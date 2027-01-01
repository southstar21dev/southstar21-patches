package app.southstar21.extension.pinterest.bar;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.FrameLayout;

import app.southstar21.extension.pinterest.Res;

/**
 * Sits between the main activity's layout and its coordinator layout, with the pages and Pinterest's own
 * bar in it, so the floating bar has them under it and Pinterest's sheets, menus and alerts still over it.
 */
@SuppressLint("ViewConstructor")
public final class PageHost extends FrameLayout {
    /** The floating bar in this window, or null while there's none. */
    PinterestNavBar bar;
    /** A finger is on the page. */
    boolean touched;

    private PageHost(Activity activity) {
        super(activity);
    }

    /** Puts one around the pages. Right after the layout is set, before anything in it is in use; null if there are none. */
    static PageHost wrap(Activity activity) {
        int id = Res.id(activity, "coordinator", "id");
        View pages = id == 0 ? null : activity.findViewById(id);
        if (pages == null || !(pages.getParent() instanceof ViewGroup) || pages.getParent() instanceof PageHost) return null;
        ViewGroup parent = (ViewGroup) pages.getParent();
        ViewGroup.LayoutParams place = pages.getLayoutParams();
        int at = parent.indexOfChild(pages);
        PageHost host = new PageHost(activity);
        parent.removeViewAt(at);
        try {
            host.addView(pages, new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            parent.addView(host, at, place);
            return host;
        } catch (Throwable t) {
            // The pages come first: back where they were, and Pinterest keeps its own bar.
            host.removeAllViews();
            parent.removeView(host);
            parent.addView(pages, at, place);
            throw t;
        }
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) touched = true;
        else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            touched = false;
            // What waited for the finger to go is done with the next frame.
            invalidate();
        }
        return super.dispatchTouchEvent(event);
    }

    /** Only the pages again, whatever a bar that failed on its way up left over them. */
    void clear() {
        for (int i = getChildCount() - 1; i > 0; i--) removeViewAt(i);
    }

    /** The one {@code view} is in, or null. */
    static PageHost of(View view) {
        for (ViewParent p = view.getParent(); p != null; p = p.getParent()) if (p instanceof PageHost) return (PageHost) p;
        return null;
    }
}
