package app.southstar21.extension.shared.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.List;

public class MenuSearchTest {
    private static MenuSearch.Hit hit(String title, String summary, String where) {
        return new MenuSearch.Hit(title, "info", title, summary, where, () -> {
        });
    }

    private final MenuSearch.Hit language = hit("Language", "The language of this menu.", "Menu");
    private final MenuSearch.Hit about = hit("About", "Versions, source code", "Menu");
    private final MenuSearch.Hit shrink = hit("Shrink on scroll", null, "Navigation bar");
    private final List<MenuSearch.Hit> all = Arrays.asList(about, shrink, language);

    @Test
    public void namesComeBeforeWhatTheyDo() {
        MenuSearch.Hit code = hit("Codes", null, "Menu");
        assertEquals(Arrays.asList(code, about), MenuSearch.find(Arrays.asList(about, code), "code"));
    }

    @Test
    public void whereItIsFindsItToo() {
        assertEquals(Arrays.asList(shrink), MenuSearch.find(all, "navigation"));
    }

    @Test
    public void eachIsFoundOnce() {
        assertEquals(Arrays.asList(language), MenuSearch.find(all, "language"));
    }

    @Test
    public void theSnippetKeepsTheMatchInSightWithoutSpaces() {
        // Chinese: one long run without a space, the match far down it.
        String help = new String(new char[100]).replace('\0', '\u73bb') + "\u5bfc\u822a\u680f";
        String shown = MenuSearch.snippet(help, "\u5bfc\u822a");
        assertEquals("\u2026" + help.substring(100 - 24), shown);
        // Words with spaces still start at a word.
        assertEquals("\u2026bravo charlie delta echo foxtrot",
                MenuSearch.snippet("alpha alpha bravo charlie delta echo foxtrot", "foxtrot"));
    }

    @Test
    public void nothingMatchesNothing() {
        assertTrue(MenuSearch.find(all, "zzz").isEmpty());
    }
}
