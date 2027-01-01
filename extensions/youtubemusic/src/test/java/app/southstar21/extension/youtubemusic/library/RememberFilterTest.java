package app.southstar21.extension.youtubemusic.library;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.view.View;

import org.junit.After;
import org.junit.Test;

import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.youtubemusic.settings.Settings;
import app.southstar21.extension.youtubemusic.settings.TestPreferences;

/** "Remember the filter" switched off and on. */
public class RememberFilterTest {
    @After
    public void unload() {
        TestPreferences.unload();
    }

    private static TestPreferences withAPick(boolean on) {
        Map<String, Object> stored = new HashMap<>();
        stored.put("library_remember_filter", on);
        stored.put("library_filter_chip", 320);
        stored.put("library_filter_chip_label", "Songs");
        return TestPreferences.load(stored);
    }

    /** No pick from before may come back when it's switched on again. */
    @Test
    public void offForgetsThePick() {
        withAPick(false);
        int[] layouts = {0};
        LibraryTweaksPatch.rememberFilterChanged(false, () -> layouts[0]++);
        assertEquals(-1, Settings.libraryChip());
        assertNull(Settings.libraryChipLabel());
        assertEquals(0, layouts[0]);
    }

    /** Switched off without this running (an import, an older version): the old pick is still there. */
    @Test
    public void onForgetsAPickFromBefore() {
        withAPick(true);
        LibraryTweaksPatch.rememberFilterChanged(true, () -> { });
        assertEquals(-1, Settings.libraryChip());
        assertNull(Settings.libraryChipLabel());
    }

    /** The chips of an open Library are watched before the first one is tapped: by the layout asked for. */
    @Test
    public void onAsksForOneLayout() {
        withAPick(true);
        int[] layouts = {0};
        LibraryTweaksPatch.rememberFilterChanged(true, () -> layouts[0]++);
        assertEquals(1, layouts[0]);
    }

    /** A chip watched since it was on says nothing while it's off. */
    @Test
    public void offNotesNothing() throws Exception {
        withAPick(false);
        Method clicked = LibraryTweaksPatch.class.getDeclaredMethod("onChipClicked", View.class);
        clicked.setAccessible(true);
        clicked.invoke(null, (Object) null);
        assertEquals(320, Settings.libraryChip());
    }
}
