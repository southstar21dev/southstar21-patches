package app.southstar21.extension.instagram.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.Errors;

/** A page of the menu that can't be built is left out, and told of once, without what the error said. */
public class PageErrorTest {
    @After
    public void tearDown() {
        Errors.to(null);
    }

    @Test
    public void aPageThatFailsIsLeftOutAndToldOf() {
        List<String> told = new ArrayList<>();
        Errors.to((what, t) -> told.add(what + " " + t.getMessage()));
        assertNull(SettingsMenu.built(() -> {
            throw new IllegalStateException("private words");
        }));
        assertEquals(1, told.size());
        assertEquals("Settings menu: Page java.lang.IllegalStateException", told.get(0));
        assertFalse(told.get(0).contains("private"));
    }
}
