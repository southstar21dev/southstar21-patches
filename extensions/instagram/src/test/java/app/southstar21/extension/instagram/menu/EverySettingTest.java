package app.southstar21.extension.instagram.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.io.File;
import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import app.southstar21.extension.instagram.PatchRegistry;
import app.southstar21.extension.instagram.settings.ActionSetting;
import app.southstar21.extension.instagram.settings.PatchSettings;
import app.southstar21.extension.instagram.settings.Setting;
import app.southstar21.extension.instagram.settings.TestPreferences;

/**
 * Every setting in the code, found by reading all our classes: a new one that search doesn't find, or that
 * Reset all settings forgets, fails here until it's listed or has its reason below.
 */
public class EverySettingTest {
    /** Not found by search, by key, each with its reason. */
    private static final Map<String, String> NOT_SEARCHED = new TreeMap<>();
    /** Not put back by Reset all settings. */
    private static final Map<String, String> NOT_RESET = new TreeMap<>();

    static {
        String style = "which of the three styles is in use: search finds Style and the styles by name";
        for (String key : new String[]{"liquid_glass_solid", "expressive_bar_on", "style_header", "style_share_menu",
                "style_comments"}) NOT_SEARCHED.put(key, style);
        for (String part : new String[]{"header", "reels", "share", "comments"}) {
            for (String feel : new String[]{"frost", "milk", "rim"}) {
                NOT_SEARCHED.put("glass_look_" + part + "_" + feel, "search finds the one all parts share, with the same name");
            }
        }
        NOT_SEARCHED.put("glass_look_same", "an old switch no page shows any more");
        String owned = "no setting to change: notes that a look turned the glass on";
        NOT_SEARCHED.put("look_glass_owned", owned);
        NOT_RESET.put("look_glass_owned", owned + ". The menu forgets it itself after a reset");
    }

    @Before
    public void setUp() throws Exception {
        TestPreferences.install();
    }

    @After
    public void tearDown() throws Exception {
        TestPreferences.uninstall();
    }

    @Test
    public void searchFindsEverySetting() throws Exception {
        Set<String> found = new HashSet<>();
        for (MenuSearch.Hit hit : MenuSearch.searchIndex(patches())) found.add(hit.setting.key);
        check(found, NOT_SEARCHED);
    }

    @Test
    public void resetAllPutsEverySettingBack() throws Exception {
        Set<String> reset = new HashSet<>();
        for (PatchSettings patch : patches()) for (Setting s : patch.allSettings()) reset.add(s.key);
        for (Setting s : OwnSettings.all()) reset.add(s.key);
        check(reset, NOT_RESET);

        Performance.LIGHTER_MENU.set(true);
        Performance.LIGHTWEIGHT_GLASS.set(true);
        WhatsNew.SHOW.set(false);
        OwnSettings.resetAll(patches());
        assertFalse(Performance.LIGHTER_MENU.get());
        assertFalse(Performance.LIGHTWEIGHT_GLASS.get());
        assertTrue(WhatsNew.SHOW.get());
    }

    /** All of them, as if every one was patched in. */
    @SuppressWarnings("unchecked")
    private static List<PatchSettings> patches() throws Exception {
        Method all = PatchRegistry.class.getDeclaredMethod("all");
        all.setAccessible(true);
        return (List<PatchSettings>) all.invoke(null);
    }

    private static void check(Set<String> listed, Map<String, String> exceptions) throws Exception {
        Map<String, String> all = everySetting();
        assertTrue("found only " + all.size(), all.size() > 100);
        Map<String, String> missing = new TreeMap<>(all);
        missing.keySet().removeAll(listed);
        missing.keySet().removeAll(exceptions.keySet());
        assertEquals(new TreeMap<>(), missing);
        // A reason for something that is listed after all, or is gone, goes too.
        Set<String> needless = new TreeSet<>(exceptions.keySet());
        needless.removeIf(key -> all.containsKey(key) && !listed.contains(key));
        assertEquals(new TreeSet<>(), needless);
    }

    /** Key and place of every setting a static field of our classes holds. Buttons have nothing to put back. */
    private static Map<String, String> everySetting() throws Exception {
        Map<String, String> all = new TreeMap<>();
        for (PatchSettings patch : patches()) all.put(patch.enabled.key, patch.title);
        File root = new File(Performance.class.getProtectionDomain().getCodeSource().getLocation().toURI());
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
        if (!file.startsWith("app/southstar21/extension/instagram/") || !file.endsWith(".class")) return;
        Class<?> c;
        Field[] fields;
        try {
            c = Class.forName(file.substring(0, file.length() - 6).replace('/', '.'), false, EverySettingTest.class.getClassLoader());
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
            for (int i = 0; i < (many ? Array.getLength(value) : 1); i++) {
                Setting setting = (Setting) (many ? Array.get(value, i) : value);
                if (setting != null && !(setting instanceof ActionSetting)) {
                    all.put(setting.key, c.getSimpleName() + "." + field.getName());
                }
            }
        }
    }
}
