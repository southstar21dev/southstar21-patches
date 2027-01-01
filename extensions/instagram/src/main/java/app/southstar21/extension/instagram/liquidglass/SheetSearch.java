package app.southstar21.extension.instagram.liquidglass;

import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;

import app.southstar21.extension.instagram.IgIds;

/**
 * Finds a view of Instagram's bottom sheets, asked for on every frame. Instagram adds the container
 * they're all in when the first one opens, so until then the whole window was searched each time for
 * something that isn't there. The container's parent is there from the start: a glance at its few
 * children finds the container on the very frame it's added.
 */
class SheetSearch {
    /** How often the whole window is searched all the same, should Instagram put its sheets elsewhere. */
    private static final long WHOLE_MS = 500;

    private final View root;
    private final int containerId, parentId;
    private WeakReference<View> parent, elsewhere;
    private long searchedAt;

    SheetSearch(View root) {
        this(root, id(root, "bottom_sheet_container"), id(root, "activity_and_camera_shared_views_main_container"));
    }

    SheetSearch(View root, int containerId, int parentId) {
        this.root = root;
        this.containerId = containerId;
        this.parentId = parentId;
    }

    private static int id(View root, String name) {
        return root.getResources().getIdentifier(name, "id", IgIds.packageOf(root.getResources()));
    }

    /** The view with {@code id} in the window's sheets, or null. */
    View find(int id) {
        if (id == 0) return null;
        // Found by the whole search, wherever it is: the same one while it's still in the window.
        View kept = elsewhere != null ? elsewhere.get() : null;
        if (kept != null && kept.getId() == id && kept.isAttachedToWindow() && kept.getRootView() == root) return kept;
        elsewhere = null;
        View in = parent != null ? parent.get() : null;
        long now = SystemClock.uptimeMillis();
        if (in == null || !in.isAttachedToWindow() || now - searchedAt > WHOLE_MS) {
            searchedAt = now;
            in = parentId != 0 && containerId != 0 ? in(root, parentId) : null;
            parent = in instanceof ViewGroup ? new WeakReference<>(in) : null;
            View found = in(root, id);
            if (found != null && found != inContainers(id)) elsewhere = new WeakReference<>(found);
            return found;
        }
        return inContainers(id);
    }

    /** Android's search, for a test to put its own in place. */
    View in(View view, int id) {
        return view.findViewById(id);
    }

    /** In the order the whole search goes: the first container that has it. */
    private View inContainers(int id) {
        View in = parent != null ? parent.get() : null;
        if (in == null) return null;
        ViewGroup group = (ViewGroup) in;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            View found = child.getId() == containerId ? in(child, id) : null;
            if (found != null) return found;
        }
        return null;
    }
}
