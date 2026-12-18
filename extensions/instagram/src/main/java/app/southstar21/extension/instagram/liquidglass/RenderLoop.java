package app.southstar21.extension.instagram.liquidglass;

import android.graphics.RenderNode;
import android.os.Build;
import android.util.Log;
import android.view.View;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;


/**
 * Keeps the glass from drawing itself.
 *
 * <p>A glass part records Instagram's views into a render node of its own and draws that node
 * in its view. The recording holds on to those views' render nodes, and they change with
 * Instagram's tree. If the glass's view ever ends up inside a view it recorded, or inside a view
 * another glass recorded while that glass sits inside one of ours, the nodes form a loop.
 * Android's renderer walks it until its stack runs out and Instagram closes with a SIGSEGV in
 * libhwui, with not one frame of ours in the crash.
 *
 * <p>Each part keeps a {@link Recording}: the views it recorded and the views it is drawn in.
 * Before it draws, and before every frame of a window with glass in it, the recordings are
 * checked for a loop. A part in one drops its recording ({@link RenderNode#discardDisplayList})
 * and draws its plain look until the loop is gone. All on the main thread.
 */
final class RenderLoop {
    private static final String TAG = "southstar21/RenderLoop";
    /** Every recording there is, weakly: the glass part that owns one keeps it. */
    private static final Set<Recording> ALL = Collections.newSetFromMap(new WeakHashMap<>());
    /** Recordings being made, innermost last: a view drawn into one may record another inside it. */
    private static final ArrayList<Recording> OPEN = new ArrayList<>();
    /** Windows (by their root view) that check for a loop before every frame. */
    private static final Set<View> WATCHED = Collections.newSetFromMap(new WeakHashMap<>());

    private RenderLoop() {
    }

    /** One glass part's recording of Instagram's views. */
    static final class Recording {
        /** The part's name in a crash report, a few lowercase words. */
        private String part;
        private final ArrayList<WeakReference<View>> views = new ArrayList<>();
        private final ArrayList<WeakReference<View>> hosts = new ArrayList<>();
        private RenderNode[] nodes = new RenderNode[0];
        private boolean logged;

        Recording(String part) {
            this.part = part;
            ALL.add(this);
        }

        /** Renames the part, for a glass used in more than one place. */
        Recording named(String part) {
            this.part = part;
            return this;
        }

        /** The part's own nodes that hold the recorded views: dropped when they make a loop. */
        Recording nodes(RenderNode... nodes) {
            this.nodes = nodes;
            return this;
        }

        /** A new recording starts: the views {@link #recorded} until {@link #end} are what it holds. */
        void begin() {
            views.clear();
            OPEN.add(this);
        }

        void end() {
            int at = OPEN.lastIndexOf(this);
            if (at >= 0) OPEN.remove(at);
        }

        /** Nothing recorded any more (the part dropped its recording). */
        void clear() {
            views.clear();
        }

        /** {@code host} no longer draws this recording. */
        void dropHost(View host) {
            for (int i = hosts.size() - 1; i >= 0; i--) {
                View h = hosts.get(i).get();
                if (h == null || h == host) hosts.remove(i);
            }
        }

        /**
         * Call right before {@code host} draws the recording. False when that would close a loop:
         * the recording has been dropped then, and the part draws without it this time.
         */
        boolean drawIn(View host) {
            if (host == null) return true;
            addHost(host);
            watch(host);
            if (!inLoop(this)) return true;
            cut();
            return false;
        }

        private void addHost(View host) {
            for (int i = hosts.size() - 1; i >= 0; i--) {
                View h = hosts.get(i).get();
                if (h == host) return;
                if (h == null) hosts.remove(i);
            }
            hosts.add(new WeakReference<>(host));
        }

        /** Drops what was recorded, so no node of ours holds the loop, and redraws the hosts. */
        private void cut() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                for (RenderNode n : nodes) if (n != null) n.discardDisplayList();
            }
            views.clear();
            for (int i = 0; i < hosts.size(); i++) {
                View h = hosts.get(i).get();
                if (h != null) h.invalidate();
            }
            if (!logged) {
                logged = true;
                Log.w(TAG, part + " would have drawn itself: drawn without its backdrop while that lasts");
            }
        }

        /** The host of this recording that is {@code v} or inside it, or null. */
        private View hostInside(View v) {
            for (int i = 0; i < hosts.size(); i++) {
                View h = hosts.get(i).get();
                if (h == null) continue;
                for (Object p = h; p instanceof View; p = ((View) p).getParent()) if (p == v) return h;
            }
            return null;
        }

        /** Whether a host of this recording is {@code v} or inside it. */
        private boolean drawnInside(View v) {
            return hostInside(v) != null;
        }
    }

    /** {@code v} is being drawn into the recording being made, if one is. */
    static void recorded(View v) {
        if (v == null || OPEN.isEmpty()) return;
        Recording r = OPEN.get(OPEN.size() - 1);
        for (int i = 0; i < r.views.size(); i++) if (r.views.get(i).get() == v) return;
        r.views.add(new WeakReference<>(v));
    }

    /** Checks the window {@code host} is in for loops before each of its frames, once per window. */
    private static void watch(View host) {
        if (!host.isAttachedToWindow()) return;
        View root = host.getRootView();
        if (root == null || WATCHED.contains(root)) return;
        WATCHED.add(root);
        root.getViewTreeObserver().addOnPreDrawListener(() -> {
            beforeFrame(root);
            return true;
        });
    }

    /**
     * Instagram may move a view between frames without any glass drawing again (a header moved
     * to another page, say), and a recording kept from before can close a loop then. Cut those
     * before the frame goes to the renderer.
     */
    private static void beforeFrame(View root) {
        try {
            Recording[] all = ALL.toArray(new Recording[0]);
            for (Recording r : all) {
                if (!r.views.isEmpty() && inRoot(r, root) && reaches(r, r, all, new IdentityHashMap<>())) r.cut();
            }
        } catch (Throwable t) {
            // Never more trouble than a frame drawn as it is.
        }
    }

    private static boolean inRoot(Recording r, View root) {
        for (int i = 0; i < r.hosts.size(); i++) {
            View h = r.hosts.get(i).get();
            if (h != null && h.getRootView() == root) return true;
        }
        return false;
    }

    private static boolean inLoop(Recording r) {
        try {
            if (r.views.isEmpty()) return false;
            return reaches(r, r, ALL.toArray(new Recording[0]), new IdentityHashMap<>());
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Whether drawing {@code from}'s recording draws {@code target}'s: one of the views it
     * recorded holds a host of {@code target}, or of a recording that leads there. A few
     * recordings of a few views each: walking up from the hosts costs next to nothing.
     */
    private static boolean reaches(Recording from, Recording target, Recording[] all, Map<Recording, Boolean> seen) {
        for (int i = 0; i < from.views.size(); i++) {
            View v = from.views.get(i).get();
            if (v == null || !v.isAttachedToWindow()) continue;
            for (Recording r : all) {
                if (!r.drawnInside(v)) continue;
                if (r == target) return true;
                if (seen.put(r, Boolean.TRUE) == null && reaches(r, target, all, seen)) return true;
            }
        }
        return false;
    }
}
