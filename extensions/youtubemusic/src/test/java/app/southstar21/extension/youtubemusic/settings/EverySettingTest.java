package app.southstar21.extension.youtubemusic.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Every setting in the code, found by reading all our classes: a new one that search doesn't find, that Reset
 * all settings forgets or that the settings export leaves out fails here until it's listed with its reason.
 */
public class EverySettingTest {
    /** Not found by search, by key. */
    private static final Map<String, String> NOT_SEARCHED = new TreeMap<>();
    /** Not put back by Reset all settings. */
    private static final Map<String, String> NOT_RESET = new TreeMap<>();
    /** Settings with no stored value of their own in the export. */
    private static final Map<String, String> NOT_EXPORTED = new TreeMap<>();
    /** Kept in the preferences, but no setting: no row, no reset, no export. */
    private static final Map<String, String> NOT_A_SETTING = new TreeMap<>();

    static {
        String style = "only on the page while its style is chosen: search finds Style";
        NOT_SEARCHED.put("solid_look", style);
        NOT_SEARCHED.put("expressive_look", style);
        NOT_SEARCHED.put("library_remember_filter", "Android 10 and up only, and the test runs as Android 0");
        NOT_EXPORTED.put("bar_style", "exported by the bar's kit (BarSettings.types)");
        NOT_EXPORTED.put("solid_look", "exported by the bar's kit");
        NOT_EXPORTED.put("expressive_look", "exported by the bar's kit");
        NOT_EXPORTED.put("glass_look", "exported value by value (GlassLook.keys)");
        NOT_EXPORTED.put("notification_lock_wallpaper_preview", "a picture, nothing stored");
        NOT_EXPORTED.put("notification_lock_wallpaper", "the system knows whether it's set");
        NOT_EXPORTED.put("notification_lock_wallpaper_picture", "a file");

        NOT_A_SETTING.put("home_hidden_shelves", "a switch per shelf, made as shelves are seen; Reset shows them all");
        NOT_A_SETTING.put("menu_language", "the menu's language stays through a reset");
        NOT_A_SETTING.put("player_hide_cover", "the old single switch, read as both new ones' default");
        NOT_A_SETTING.put("player_speed", "last used");
        NOT_A_SETTING.put("welcome_shown", "seen");
        NOT_A_SETTING.put("home_seen_shelves", "seen");
        NOT_A_SETTING.put("library_filter_chip", "last used");
        NOT_A_SETTING.put("library_filter_chip_label", "last used");
        NOT_A_SETTING.put("player_song_speeds", "last used");
    }

    @Before
    public void setUp() {
        TestPreferences.load(new HashMap<>());
    }

    @After
    public void tearDown() {
        TestPreferences.unload();
    }

    @Test
    public void searchFindsEverySetting() throws Exception {
        Set<String> found = new HashSet<>();
        for (MenuSearch.Hit hit : MenuSearch.searchIndex(Patches.all())) {
            if (hit.setting != null) found.add(hit.setting.key);
        }
        check(found, NOT_SEARCHED);
    }

    @Test
    public void resetAllPutsEverySettingBack() throws Exception {
        Set<String> reset = new HashSet<>();
        for (Setting s : MenuHome.resetByAll(Patches.all())) reset.add(s.key);
        check(reset, NOT_RESET);
    }

    @Test
    public void theExportCarriesEverySetting() throws Exception {
        check(Settings.types().keySet(), NOT_EXPORTED);
    }

    /** A value Settings keeps, under a KEY_ constant or a switch or number of its own, with no row anywhere. */
    @Test
    public void everyStoredValueIsASettingOrNamed() throws Exception {
        Set<String> kept = new TreeSet<>();
        for (Field field : Settings.class.getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            if (field.getType() == String.class && field.getName().startsWith("KEY_")) {
                kept.add((String) field.get(null));
            } else if (Settings.Stored.class.isAssignableFrom(field.getType())) {
                kept.add(((Settings.Stored) field.get(null)).key);
            }
        }
        assertTrue("found only " + kept.size(), kept.size() > 70);
        Set<String> settings = new HashSet<>(everySetting().keySet());
        kept.removeAll(settings);
        kept.removeAll(NOT_A_SETTING.keySet());
        assertEquals(new TreeSet<>(), kept);
    }

    private static void check(Set<String> listed, Map<String, String> exceptions) throws Exception {
        Map<String, String> all = everySetting();
        assertTrue("found only " + all.size(), all.size() > 80);
        Map<String, String> missing = new TreeMap<>(all);
        missing.keySet().removeAll(listed);
        missing.keySet().removeAll(exceptions.keySet());
        assertEquals(new TreeMap<>(), missing);
        // A reason for something that is listed after all, or is gone, goes too.
        Set<String> needless = new TreeSet<>(exceptions.keySet());
        needless.removeIf(key -> all.containsKey(key) && !listed.contains(key));
        assertEquals(new TreeSet<>(), needless);
    }

    /** Key and place of every setting a static field of our classes holds. */
    private static Map<String, String> everySetting() throws Exception {
        Map<String, String> all = new TreeMap<>();
        File root = new File(Patches.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (root.isDirectory()) {
            scan(root, root, all);
        } else {
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(root)) {
                java.util.Enumeration<? extends java.util.zip.ZipEntry> e = zip.entries();
                while (e.hasMoreElements()) read(e.nextElement().getName(), all);
            }
        }
        return all;
    }

    private static void scan(File root, File dir, Map<String, String> all) throws Exception {
        for (File f : dir.listFiles()) {
            if (f.isDirectory()) scan(root, f, all);
            else read(f.getPath().substring(root.getPath().length() + 1).replace(File.separatorChar, '/'), all);
        }
    }

    private static void read(String file, Map<String, String> all) throws Exception {
        if (!file.startsWith("app/southstar21/extension/youtubemusic/") || !file.endsWith(".class")) return;
        Class<?> c;
        Field[] fields;
        try {
            c = Class.forName(file.substring(0, file.length() - 6).replace('/', '.'), false,
                    EverySettingTest.class.getClassLoader());
            fields = c.getDeclaredFields();
        } catch (LinkageError e) {
            return;
        }
        for (Field field : fields) {
            Class<?> type = field.getType();
            boolean one = Setting.class.isAssignableFrom(type);
            boolean many = type.isArray() && Setting.class.isAssignableFrom(type.getComponentType());
            if (!Modifier.isStatic(field.getModifiers()) || !one && !many) continue;
            field.setAccessible(true);
            Object value = field.get(null);
            for (int i = 0; value != null && i < (many ? Array.getLength(value) : 1); i++) {
                Setting setting = (Setting) (many ? Array.get(value, i) : value);
                if (setting != null) all.put(setting.key, c.getSimpleName() + "." + field.getName());
            }
        }
    }
}
