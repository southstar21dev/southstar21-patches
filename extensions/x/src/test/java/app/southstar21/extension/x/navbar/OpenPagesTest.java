package app.southstar21.extension.x.navbar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class OpenPagesTest {
    /** What Piko can put in a tab's place. */
    private static final List<String> SHORTCUTS = Arrays.asList(
            "BOOKMARKS", "PROFILE", "LISTS", "COMMUNITIES", "HISTORY", "SPACES", "CREATOR_STUDIO");
    /** Home, search and chat stay X's own. */
    private static final List<String> BAR = Arrays.asList(null, null, "BOOKMARKS", null, "PROFILE");
    private static final List<Object> NONE = Collections.emptyList();

    private final OpenPages pages = new OpenPages();

    private void tap(String shortcut, Object... then) {
        pages.tapped(shortcut, 1000);
        pages.now(Arrays.asList(then), 1050);
    }

    @Test
    public void everyShortcutIsOpenWithItsPage() {
        for (String shortcut : SHORTCUTS) {
            List<String> bar = Arrays.asList(null, shortcut, null);
            pages.now(NONE, 0);
            assertEquals(-1, pages.open(bar));
            tap(shortcut, shortcut + " page");
            assertEquals(shortcut, 1, pages.open(bar));
            assertTrue(pages.onTop(shortcut));
        }
    }

    @Test
    public void backAtTheTabNoShortcutIsOpen() {
        tap("BOOKMARKS", "bookmarks");
        assertEquals(2, pages.open(BAR));
        assertTrue(pages.now(NONE, 2000));
        assertEquals(-1, pages.open(BAR));
    }

    @Test
    public void aPostOpenedFromItKeepsTheShortcutOpen() {
        tap("BOOKMARKS", "bookmarks");
        pages.tapped(null, 5000);
        pages.now(Arrays.asList("bookmarks", "a post"), 5050);
        assertEquals(2, pages.open(BAR));
        assertFalse(pages.onTop("BOOKMARKS"));
    }

    @Test
    public void theTopmostOfTwoIsTheOpenOne() {
        tap("BOOKMARKS", "bookmarks");
        tap("PROFILE", "bookmarks", "me");
        assertEquals(4, pages.open(BAR));
        // Back.
        pages.now(Collections.singletonList("bookmarks"), 9000);
        assertEquals(2, pages.open(BAR));
    }

    @Test
    public void onePageInPlaceOfAnotherIsLearnedToo() {
        tap("BOOKMARKS", "bookmarks");
        tap("PROFILE", "me");
        assertEquals(4, pages.open(BAR));
    }

    @Test
    public void openedAnotherWayItCountsOnceItIsKnown() {
        pages.now(Collections.singletonList("me"), 0);
        assertEquals(-1, pages.open(BAR));
        pages.now(NONE, 100);
        tap("PROFILE", "me");
        pages.now(NONE, 2000);
        pages.now(Collections.singletonList("me"), 60000);
        assertEquals(4, pages.open(BAR));
    }

    @Test
    public void someoneElsesPageIsNotTheShortcuts() {
        tap("PROFILE", "me");
        pages.now(NONE, 2000);
        pages.now(Collections.singletonList("someone"), 60000);
        assertEquals(-1, pages.open(BAR));
    }

    @Test
    public void aPageLongAfterTheTapIsNotWhatItOpened() {
        pages.tapped("BOOKMARKS", 0);
        pages.now(Collections.singletonList("a post"), OpenPages.OPENS_WITHIN_MS + 1);
        assertEquals(-1, pages.open(BAR));
    }

    @Test
    public void goingBackIsNotOpening() {
        pages.now(Arrays.asList("a post", "someone"), 0);
        pages.tapped("BOOKMARKS", 1000);
        pages.now(Collections.singletonList("a post"), 1010);
        pages.now(Arrays.asList("a post", "bookmarks"), 1050);
        assertEquals(2, pages.open(BAR));
        pages.now(Collections.singletonList("a post"), 9000);
        assertEquals(-1, pages.open(BAR));
    }

    @Test
    public void theSameListIsNoNews() {
        assertFalse(pages.now(NONE, 0));
        assertTrue(pages.now(Collections.singletonList("a post"), 0));
        assertFalse(pages.now(Collections.singletonList("a post"), 0));
    }
}
