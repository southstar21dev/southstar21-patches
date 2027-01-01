package app.southstar21.extension.instagram;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class ProfileButtonWatchTest {
    @Test
    public void searchesAfterALayoutOrAChangedChoice() {
        assertTrue(InstagramHooks.mustSearch(true, false, false));
        assertTrue("switched off in the menu", InstagramHooks.mustSearch(false, true, false));
        assertTrue("switched back on", InstagramHooks.mustSearch(false, false, true));
        assertFalse(InstagramHooks.mustSearch(false, false, false));
        assertFalse(InstagramHooks.mustSearch(false, true, true));
    }
}
