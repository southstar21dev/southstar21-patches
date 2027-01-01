package app.southstar21.extension.reddit.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class BarLogicTest {
    private static Tabs.Tab tab(String label, String kind, boolean selected, boolean badged) {
        return new Tabs.Tab(label, kind, selected, null, null, null, null, badged);
    }

    private static Tabs filled() {
        Tabs tabs = new Tabs();
        tabs.order(Arrays.asList("Home", "Create", "You"));
        // Compose may build them in any order.
        tabs.add(tab("You", "Profile", false, false));
        tabs.add(tab("Home", "Home", true, false));
        tabs.add(tab("Create", "Post", false, false));
        return tabs;
    }

    private static List<String> ids(Tabs tabs) {
        List<String> ids = new ArrayList<>();
        for (Tabs.Tab one : tabs.all()) ids.add(one.id());
        return ids;
    }

    @Test
    public void tabsKeepTheListsOrder() {
        assertEquals(Arrays.asList("Home", "Post", "Profile"), ids(filled()));
        assertTrue(filled().complete());
    }

    @Test
    public void aNewListDropsWhatIsGoneAndWaitsForWhatIsNew() {
        Tabs tabs = filled();
        tabs.order(Arrays.asList("Home", "Popular", "You"));
        assertFalse(tabs.complete());
        assertEquals(Arrays.asList("Home", "Profile"), ids(tabs));
        tabs.add(tab("Popular", null, false, false));
        assertTrue(tabs.complete());
        assertEquals(Arrays.asList("Home", "shortcut:Popular", "Profile"), ids(tabs));
    }

    @Test
    public void composingTheSameAgainChangesNothing() {
        Tabs tabs = filled();
        assertTrue(tabs.takeChanged());
        assertFalse(tabs.takeChanged());
        tabs.add(tab("Home", "Home", true, false));
        assertFalse(tabs.takeChanged());
        tabs.add(tab("Home", "Home", false, false));
        assertTrue(tabs.takeChanged());
    }

    @Test
    public void onlyTwoToSixDifferentNamesFit() {
        Tabs tabs = new Tabs();
        assertFalse(tabs.fit());
        tabs.order(Arrays.asList("a"));
        assertFalse(tabs.fit());
        tabs.order(Arrays.asList("a", "b"));
        assertTrue(tabs.fit());
        tabs.order(Arrays.asList("a", "b", "c", "d", "e", "f", "g"));
        assertFalse(tabs.fit());
        tabs.order(Arrays.asList("a", "b", "b"));
        assertFalse(tabs.fit());
    }

    @Test
    public void searchOpensByWayOfHomeUntilHomeWasThere() {
        Tabs tabs = new Tabs();
        assertFalse(tabs.canSearch());
        tabs.add(tab("Inbox", "UnifiedInbox", true, false));
        assertFalse(tabs.canSearch());
        tabs.add(tab("Home", "Home", false, false));
        assertTrue(tabs.canSearch());
        // A link opens a second activity: its bar knows nothing of the first one's Home.
        Tabs second = new Tabs(tabs);
        assertFalse(second.canSearch());
        second.search = () -> null;
        assertTrue(second.canSearch());
    }

    @Test
    public void badgesShowOnlyWhereRedditDrawsOne() {
        Tabs tabs = filled();
        tabs.badge("UnifiedInbox", 3);
        assertEquals(3, tabs.badgeOf(tab("Inbox", "UnifiedInbox", false, true)));
        assertEquals(0, tabs.badgeOf(tab("Inbox", "UnifiedInbox", false, false)));
        assertEquals(-1, tabs.badgeOf(tab("Chat", "Chat", false, true)));
    }

    @Test
    public void oneCrashSkipsOneStartAndASecondStaysOff() {
        StartRule first = StartRule.after(0, true);
        assertFalse(first.allowed);
        assertFalse(first.staysOff());
        StartRule next = StartRule.after(first.crashes, false);
        assertTrue(next.allowed);
        StartRule again = StartRule.after(next.crashes, true);
        assertFalse(again.allowed);
        assertTrue(again.staysOff());
        assertFalse(StartRule.after(again.crashes, false).allowed);
        assertTrue(StartRule.after(0, false).allowed);
    }

    @Test
    public void aListBehindTheBarKeepsItsRoom() {
        assertEquals("down to the screen's bottom", 64f + 24f, PageEnd.room(24f, 64f, 24f), 0f);
        assertEquals("down to Android's navigation bar", 64f, PageEnd.room(0f, 64f, 24f), 0f);
        assertEquals("above the bar", 0f, PageEnd.room(-64f, 64f, 24f), 0f);
        assertEquals("half way behind it", 32f, PageEnd.room(-32f, 64f, 24f), 0f);
        assertEquals("below the screen, as long as the header is there", 64f + 24f, PageEnd.room(300f, 64f, 24f), 0f);
        assertEquals("Reddit's own bar is back", 24f, PageEnd.room(24f, 0f, 24f), 0f);
    }

    @Test
    public void onlyKnownPagesGoOnBehindTheBar() {
        String inbox = "com.reddit.unifiedinbox.impl.home.UnifiedInboxScreen";
        assertTrue(PageEnd.goesOn(inbox, true));
        assertFalse("its buttons to sign in would be under the bar", PageEnd.goesOn(inbox, false));
        assertTrue(PageEnd.goesOn("com.reddit.profile.ui.screens.detail.ProfileDetailsScreen", false));
        assertFalse(PageEnd.goesOn("com.reddit.answers.screens.home.AnswersHomeScreen", true));
    }

    @Test
    public void whatBinocularsAddAreShortcuts() {
        assertEquals(null, Tabs.kind("MyCommunities", true));
        assertEquals("MyCommunities", Tabs.kind("MyCommunities", false));
        assertEquals("Home", Tabs.kind("Home", true));
        Tabs tabs = new Tabs();
        tabs.order(Arrays.asList("Home", "Search", "Settings"));
        tabs.add(tab("Home", Tabs.kind("Home", true), true, false));
        tabs.add(tab("Search", Tabs.kind("MyCommunities", true), false, false));
        tabs.add(tab("Settings", Tabs.kind("MyCommunities", true), false, false));
        assertEquals(Arrays.asList("Home", "shortcut:Search", "shortcut:Settings"), ids(tabs));
        assertEquals("Settings", tabs.find("shortcut:Settings").label);
    }

    private static long offset(float y) {
        return Float.floatToRawIntBits(y) & 0xFFFFFFFFL;
    }

    @Test
    public void redditsBarIsMeasuredWhereItWouldBe() {
        long size = (1080L << 32) | 150;
        assertEquals(2250f, StockBar.bottom(offset(2100f), size), 0.01f);
        assertEquals(2250f, StockBar.bottom(offset(2100f + StockBar.BELOW), size), 0.01f);
    }

    @Test
    public void awayGoesFromRestToOutOfTheScreen() {
        // With and without the room for the system's bar in it.
        assertEquals(0f, RedditPage.away(2400, 200, 2400), 0f);
        assertEquals(0f, RedditPage.away(2300, 100, 2400), 0f);
        assertEquals(0.5f, RedditPage.away(2500, 200, 2400), 0.001f);
        assertEquals(1f, RedditPage.away(2700, 200, 2400), 0f);
        assertEquals(0f, RedditPage.away(0, 0, 0), 0f);
    }

    @Test
    public void colorsAreDarkOrLight() {
        assertTrue(BarHooks.isDark(0xFF0E1113));
        assertFalse(BarHooks.isDark(0xFFFFFFFF));
    }
}
