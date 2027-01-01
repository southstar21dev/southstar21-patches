package app.southstar21.extension.shared.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import app.morphe.extension.shared.settings.Setting;
import app.southstar21.extension.shared.bar.TestPreferences;

/** Our settings in Morphe Patches' export and back, against stand-ins for their classes. */
public class MorpheExportTest {
    private static final Map<String, Class<?>> KNOWN = new HashMap<>();

    static {
        KNOWN.put("glass", Boolean.class);
        KNOWN.put("size", Integer.class);
        KNOWN.put("name", String.class);
    }

    @After
    public void uninstall() {
        TestPreferences.uninstall();
    }

    /** One test: each file starts once per app. */
    @Test
    public void followsChangesAndImports() {
        TestPreferences ours = TestPreferences.install();
        ours.putRaw("glass", false);
        ours.putRaw("welcome_shown", true);
        ours.putRaw("community_token", "mine");

        MorpheExport.start(Setting.class.getName(), MorpheExport.SETTINGS, ours, KNOWN);
        MorpheExport.start(Setting.class.getName(), MorpheExport.SETTINGS, ours, KNOWN);
        assertEquals(1, Setting.ALL.size());
        Setting theirs = Setting.ALL.get(0);
        assertEquals("southstar21_patches", theirs.key);
        assertEquals("v1&glass=false", theirs.get());

        ours.edit().putInt("size", 3).apply();
        assertEquals("v1&glass=false&size=3", theirs.get());

        theirs.save("v1&community_token='other&glass=true&name='Mine");
        Setting.CALLBACKS.get(0).settingsImported(null);
        assertTrue(ours.getBoolean("glass", false));
        assertEquals("Mine", ours.getString("name", ""));
        assertFalse(ours.contains("size"));
        assertTrue(ours.contains("welcome_shown"));
        // Neither signed out nor signed in as someone else.
        assertEquals("mine", ours.getString("community_token", ""));

        // An export from before this has no such key, which resets it: ours stay, and go in again.
        theirs.resetToDefault();
        Setting.CALLBACKS.get(0).settingsImported(null);
        assertTrue(ours.getBoolean("glass", false));
        assertEquals("v1&glass=true&name='Mine", theirs.get());

        // YouTube Music's bar has a file of its own, with a key the other one has too, as another type.
        TestPreferences bar = TestPreferences.install();
        bar.putRaw("size", true);
        MorpheExport.start(Setting.class.getName(), MorpheExport.BAR, bar, Collections.singletonMap("size", Boolean.class));
        assertEquals(2, Setting.ALL.size());
        Setting theirBar = Setting.ALL.get(1);
        assertEquals("southstar21_patches_bar", theirBar.key);
        assertEquals("v1&size=true", theirBar.get());

        theirs.save("v1&size=5");
        theirBar.save("v1&size=false");
        for (Setting.ImportExportCallback callback : Setting.CALLBACKS) callback.settingsImported(null);
        assertEquals(5, ours.getInt("size", 0));
        assertFalse(bar.getBoolean("size", true));
        assertEquals("v1&size=5", theirs.get());
        assertEquals("v1&size=false", theirBar.get());
    }

    /** The Performance page's switches go along, and what isn't a switch's value is left out. */
    @Test
    public void theSwitchesForOlderPhonesAreImported() {
        TestPreferences ours = TestPreferences.install();
        Map<String, Class<?>> known = app.southstar21.extension.shared.bar.Performance.types();
        MorpheExport.imported("v1&lighter_menu=true&liquid_glass_lightweight=true", ours, known);
        assertTrue(ours.getBoolean("lighter_menu", false));
        assertTrue(ours.getBoolean("liquid_glass_lightweight", false));
        MorpheExport.imported("v1&lighter_menu=true&liquid_glass_lightweight=7", ours, known);
        assertTrue(ours.getBoolean("lighter_menu", false));
        assertFalse(ours.getBoolean("liquid_glass_lightweight", false));
    }
}
