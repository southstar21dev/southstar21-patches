package app.southstar21.extension.x.navbar;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which of the bar's shortcuts is open. Piko can put another page (Bookmarks, Profile...) in a tab's place. X opens
 * that one over whichever tab is open and still calls that tab the selected one, so the shortcut is told by the pages
 * X has over it: the page that came with a tap on a shortcut is that shortcut's from then on.
 */
final class OpenPages {
    /** How long after a tap a page is still what it opened. */
    static final long OPENS_WITHIN_MS = 3000;

    /** What each shortcut opened, by what X knows its pages by: two of the same page are equal. */
    private final Map<Object, Object> opened = new ConcurrentHashMap<>();
    /** The pages over the open tab, the topmost last. */
    private volatile List<?> pages = Collections.emptyList();
    /** The shortcut that was tapped last, until its page is there. */
    private Object tapped;
    private long tappedAt;

    /** A tab was tapped, {@code shortcut} is what's in its place, or null for the tab itself. */
    void tapped(Object shortcut, long now) {
        tapped = shortcut;
        tappedAt = now;
    }

    /** X has these pages over its tab. Whether that's another list than before. */
    boolean now(List<?> all, long now) {
        List<?> before = pages;
        if (before.equals(all)) return false;
        // X's own list may change under us.
        pages = new ArrayList<>(all);
        Object top = pages.isEmpty() ? null : pages.get(pages.size() - 1);
        // Going back to a page that was there isn't opening one.
        if (tapped != null && top != null && (pages.size() > before.size() || !before.contains(top))) {
            if (now - tappedAt <= OPENS_WITHIN_MS) opened.put(tapped, top);
            tapped = null;
        }
        return true;
    }

    /** Which of {@code shortcuts} (null for a tab without one) is open, the topmost one of several; -1 for none. */
    int open(List<?> shortcuts) {
        List<?> now = pages;
        for (int i = now.size() - 1; i >= 0; i--) {
            for (int at = 0; at < shortcuts.size(); at++) {
                Object shortcut = shortcuts.get(at);
                if (shortcut != null && now.get(i).equals(opened.get(shortcut))) return at;
            }
        }
        return -1;
    }

    /** Whether the page of {@code shortcut} is the topmost: there's nothing to open. */
    boolean onTop(Object shortcut) {
        List<?> now = pages;
        return !now.isEmpty() && now.get(now.size() - 1).equals(opened.get(shortcut));
    }
}
