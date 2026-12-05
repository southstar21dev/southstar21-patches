package app.southstar21.extension.youtubemusic.library;

import android.app.Activity;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityEvent;

import java.lang.ref.WeakReference;

import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Library tweaks.
 * <p>
 * Search in downloads: YouTube Music can search your downloads itself (a Downloads tab in search,
 * from an index of the downloads kept on the phone), behind a server setting that's off for most
 * accounts. The patch passes that setting through here.
 * <p>
 * Remember the filter: YouTube Music keeps the Library's page while it runs, but after a restart
 * the Library opens unfiltered. The chips at its top are Litho views in a horizontal strip, so
 * this notes which one is tapped (by where it sits along the strip, the same every time for the
 * same chips) and taps it again once the Library opened from its tab has its chips. Taps are
 * noticed through each chip's accessibility delegate, which a click always reports to.
 */
@SuppressWarnings("unused")
public final class LibraryTweaksPatch {
    private static final String LIBRARY = "FEmusic_library_landing";
    private static final String LITHO_HOST = "com.facebook.litho.ComponentHost";
    /** How long after the Library opens its chips may still come. */
    private static final long WAIT_MS = 15_000;

    private static WeakReference<Activity> watched = new WeakReference<>(null);
    private static int headerId;
    /** Whether the page last opened is the Library. */
    private static volatile boolean onLibrary;
    /** When the Library was opened from its tab, until its chip is tapped again; 0 otherwise. */
    private static volatile long openedAt;
    /** Scrolls made to bring the chip in, for this opening. */
    private static int scrolls;

    private LibraryTweaksPatch() {
    }

    /** The patch makes this return true. */
    public static boolean isIncluded() {
        return false;
    }

    /**
     * Replaced by the patch: a command's browse id, or null if it isn't a browse command. The
     * other parameters are registers for the patch's code.
     */
    public static String browseId(Object command, Object unused, int unusedToo) {
        return null;
    }

    /** Called by the patch with the server's setting for searching downloads. */
    public static boolean searchDownloads(boolean original) {
        try {
            if (!isIncluded()) return original;
            return original || Settings.searchDownloads();
        } catch (Throwable t) {
            return original;
        }
    }

    /** Called by the patch as a page opens from a tab or a link. */
    public static void onNavigate(Object command) {
        try {
            if (!isIncluded() || command == null) return;
            onLibrary = LIBRARY.equals(browseId(command, null, 0));
            scrolls = 0;
            openedAt = onLibrary && Settings.rememberLibraryFilter() && Settings.libraryChip() >= 0
                    ? System.currentTimeMillis() : 0;
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Library filter", t);
        }
    }

    /** Watches the activity's layouts for the Library's chips. */
    public static void onMainActivityReady(Activity activity) {
        if (watched.get() == activity) return;
        watched = new WeakReference<>(activity);
        View decor = activity.getWindow().getDecorView();
        headerId = identifier(activity, "header_container");
        ViewTreeObserver.OnGlobalLayoutListener listener = () -> {
            try {
                if (onLibrary && headerId != 0) onLayout((ViewGroup) decor);
            } catch (Throwable t) {
                Log.e(YouTubeMusicHooks.TAG, "Library filter", t);
            }
        };
        decor.getViewTreeObserver().addOnGlobalLayoutListener(listener);
        // Chips scrolled into view come without a layout of the whole window.
        decor.getViewTreeObserver().addOnScrollChangedListener(listener::onGlobalLayout);
    }

    private static int identifier(Activity activity, String name) {
        int id = activity.getResources().getIdentifier(name, "id", "com.google.android.apps.youtube.music");
        return id != 0 ? id : activity.getResources().getIdentifier(name, "id", activity.getPackageName());
    }

    private static void onLayout(ViewGroup decor) {
        ViewGroup strip = findStrip(decor);
        if (strip == null) return;
        boolean filtered = isFiltered(strip);
        for (int i = 0; i < strip.getChildCount(); i++) {
            View chip = chipOf(strip.getChildAt(i));
            if (chip != null && !(chip.getAccessibilityDelegate() instanceof ChipWatcher)) {
                chip.setAccessibilityDelegate(new ChipWatcher(chip.getAccessibilityDelegate()));
            }
        }
        if (openedAt == 0) return;
        if (System.currentTimeMillis() - openedAt > WAIT_MS || !Settings.rememberLibraryFilter()) {
            openedAt = 0;
            return;
        }
        if (filtered) {
            openedAt = 0;
            return;
        }
        int target = Settings.libraryChip();
        if (target < 0) {
            openedAt = 0;
            return;
        }
        int offset = scrollOffset(strip);
        if (target < offset || target >= offset + strip.getWidth()) {
            // Off screen: bring it in, and look again once it has scrolled.
            if (++scrolls > 3) {
                openedAt = 0;
                return;
            }
            strip.scrollBy(target - offset - strip.getWidth() / 2, 0);
            strip.post(() -> {
                try {
                    onLayout(decor);
                } catch (Throwable t) {
                    Log.e(YouTubeMusicHooks.TAG, "Library filter", t);
                }
            });
            return;
        }
        for (int i = 0; i < strip.getChildCount(); i++) {
            View wrapper = strip.getChildAt(i);
            if (target >= wrapper.getLeft() + offset && target < wrapper.getRight() + offset) {
                View chip = chipOf(wrapper);
                if (chip == null) return;
                openedAt = 0;
                chip.post(chip::performClick);
                return;
            }
        }
    }

    /** The Library's chip strip: under the header shown, a row of views each with a Litho chip. */
    private static ViewGroup findStrip(ViewGroup root) {
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (!(child instanceof ViewGroup) || child.getVisibility() != View.VISIBLE) continue;
            if (child.getId() == headerId) {
                if (!child.isShown()) continue;
                ViewGroup strip = stripIn((ViewGroup) child);
                if (strip != null) return strip;
                continue;
            }
            ViewGroup found = findStrip((ViewGroup) child);
            if (found != null) return found;
        }
        return null;
    }

    private static ViewGroup stripIn(ViewGroup group) {
        int chips = 0;
        for (int i = 0; i < group.getChildCount(); i++) if (chipOf(group.getChildAt(i)) != null) chips++;
        if (chips >= 2) return group;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child instanceof ViewGroup) {
                ViewGroup strip = stripIn((ViewGroup) child);
                if (strip != null) return strip;
            }
        }
        return null;
    }

    /** A chip's clickable Litho host, right under its own view in the strip. */
    private static View chipOf(View wrapper) {
        if (!(wrapper instanceof ViewGroup) || ((ViewGroup) wrapper).getChildCount() != 1) return null;
        View host = ((ViewGroup) wrapper).getChildAt(0);
        return host.isClickable() && LITHO_HOST.equals(host.getClass().getName()) ? host : null;
    }

    /** With a filter on, the strip starts with the clear button: a square chip. */
    private static boolean isFiltered(ViewGroup strip) {
        if (strip.getChildCount() == 0) return false;
        View first = chipOf(strip.getChildAt(0));
        if (first == null || first.getHeight() == 0) return false;
        return Math.abs(first.getWidth() - first.getHeight()) < first.getHeight() / 4;
    }

    private static int scrollOffset(ViewGroup strip) {
        try {
            return (Integer) strip.getClass().getMethod("computeHorizontalScrollOffset").invoke(strip);
        } catch (Throwable t) {
            return strip.getScrollX();
        }
    }

    /** Notes the chip tapped: one from the unfiltered row, or the clear button. */
    private static void onChipClicked(View chip) {
        if (!(chip.getParent() instanceof View) || !(((View) chip.getParent()).getParent() instanceof ViewGroup)) return;
        View wrapper = (View) chip.getParent();
        ViewGroup strip = (ViewGroup) wrapper.getParent();
        if (isFiltered(strip)) {
            // The clear button: the Library opens on everything again.
            if (strip.getChildAt(0) == wrapper) Settings.setLibraryChip(-1);
            return;
        }
        Settings.setLibraryChip(scrollOffset(strip) + (wrapper.getLeft() + wrapper.getRight()) / 2);
    }

    /** Passes everything to the chip's own delegate (or the default) and notes its clicks. */
    private static final class ChipWatcher extends View.AccessibilityDelegate {
        private final View.AccessibilityDelegate original;

        ChipWatcher(View.AccessibilityDelegate original) {
            this.original = original;
        }

        @Override
        public void sendAccessibilityEvent(View host, int eventType) {
            if (eventType == AccessibilityEvent.TYPE_VIEW_CLICKED) {
                try {
                    if (onLibrary) onChipClicked(host);
                } catch (Throwable t) {
                    Log.e(YouTubeMusicHooks.TAG, "Library filter", t);
                }
            }
            if (original != null) original.sendAccessibilityEvent(host, eventType);
            else super.sendAccessibilityEvent(host, eventType);
        }

        @Override
        public boolean performAccessibilityAction(View host, int action, android.os.Bundle args) {
            return original != null ? original.performAccessibilityAction(host, action, args)
                    : super.performAccessibilityAction(host, action, args);
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
            if (original != null) original.onInitializeAccessibilityNodeInfo(host, info);
            else super.onInitializeAccessibilityNodeInfo(host, info);
        }

        @Override
        public void onInitializeAccessibilityEvent(View host, AccessibilityEvent event) {
            if (original != null) original.onInitializeAccessibilityEvent(host, event);
            else super.onInitializeAccessibilityEvent(host, event);
        }

        @Override
        public void onPopulateAccessibilityEvent(View host, AccessibilityEvent event) {
            if (original != null) original.onPopulateAccessibilityEvent(host, event);
            else super.onPopulateAccessibilityEvent(host, event);
        }

        @Override
        public boolean dispatchPopulateAccessibilityEvent(View host, AccessibilityEvent event) {
            return original != null ? original.dispatchPopulateAccessibilityEvent(host, event)
                    : super.dispatchPopulateAccessibilityEvent(host, event);
        }

        @Override
        public void sendAccessibilityEventUnchecked(View host, AccessibilityEvent event) {
            if (original != null) original.sendAccessibilityEventUnchecked(host, event);
            else super.sendAccessibilityEventUnchecked(host, event);
        }

        @Override
        public boolean onRequestSendAccessibilityEvent(ViewGroup host, View child, AccessibilityEvent event) {
            return original != null ? original.onRequestSendAccessibilityEvent(host, child, event)
                    : super.onRequestSendAccessibilityEvent(host, child, event);
        }

        @Override
        public android.view.accessibility.AccessibilityNodeProvider getAccessibilityNodeProvider(View host) {
            return original != null ? original.getAccessibilityNodeProvider(host)
                    : super.getAccessibilityNodeProvider(host);
        }
    }
}
