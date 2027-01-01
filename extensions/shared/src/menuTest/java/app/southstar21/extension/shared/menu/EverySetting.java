package app.southstar21.extension.shared.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.util.DisplayMetrics;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.MenuPreferences;
import app.southstar21.extension.shared.bar.Performance;
import app.southstar21.extension.shared.bar.Setting;

/**
 * Every setting in an app's code, found by reading all its classes: a new one that search doesn't find, or
 * that Reset all settings forgets, fails until it's listed or has its reason.
 */
public final class EverySetting {
    private EverySetting() {
    }

    /** @param own the settings of {@code app} its menu leaves out in a test, by key, each with its reason */
    public static void check(MenuApp app, Map<String, String> own) throws Exception {
        Map<String, String> left = new TreeMap<>(own);
        boolean pads = app.bar.padsBelow();
        if (!pads) left.put(BarSettings.BOTTOM_LIFT.key, "only for an app that keeps its own room under the bar");
        MenuPreferences.install(app.bar);
        try {
            PatchesMenu menu = new PatchesMenu(new Screen(), app);
            Map<String, String> all = read();
            assertTrue("found only " + all.size(), all.size() > 50);

            Set<String> reset = new TreeSet<>();
            for (Setting s : menu.home.settings()) reset.add(s.key);
            same(all, reset, left);

            // An option of the bar shows what it does before anybody turns it on.
            Set<String> withoutPicture = new TreeSet<>();
            for (Setting s : BarSettings.behavior()) if (s.preview == null) withoutPicture.add(s.key);
            assertEquals(new TreeSet<>(), withoutPicture);

            Set<String> found = new TreeSet<>();
            for (MenuSearch.Hit hit : menu.search.index()) if (hit.setting != null) found.add(hit.setting.key);
            Map<String, String> notSearched = new TreeMap<>(left);
            for (Setting s : new Setting[]{BarSettings.SOLID, BarSettings.EXPRESSIVE}) {
                notSearched.put(s.key, "which style is in use: search finds Style instead");
            }
            if (pads) {
                for (String gap : new String[]{"liquid_glass_bottom_gap", "expressive_gap"}) {
                    notSearched.put(gap, "the garages don't have it in an app that keeps its own room under the bar");
                }
            }
            same(all, found, notSearched);
        } finally {
            MenuPreferences.uninstall();
        }
    }

    private static void same(Map<String, String> all, Set<String> listed, Map<String, String> left) {
        Map<String, String> missing = new TreeMap<>(all);
        missing.keySet().removeAll(listed);
        missing.keySet().removeAll(left.keySet());
        assertEquals(new TreeMap<>(), missing);
        // A reason for something that is listed after all, or is gone, goes too.
        Set<String> needless = new TreeSet<>(left.keySet());
        needless.removeIf(key -> all.containsKey(key) && !listed.contains(key));
        assertEquals(new TreeSet<>(), needless);
    }

    /** Key and place of every setting a static field of our classes holds. */
    private static Map<String, String> read() throws Exception {
        Map<String, String> all = new TreeMap<>();
        File root = new File(Performance.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        if (root.isDirectory()) {
            scan(root, root, all);
        } else {
            try (java.util.zip.ZipFile zip = new java.util.zip.ZipFile(root)) {
                for (java.util.zip.ZipEntry e : java.util.Collections.list(zip.entries())) read(e.getName(), all);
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
        if (!file.startsWith("app/southstar21/extension/") || !file.endsWith(".class")) return;
        Class<?> c;
        Field[] fields;
        try {
            c = Class.forName(file.substring(0, file.length() - 6).replace('/', '.'), false, EverySetting.class.getClassLoader());
            fields = c.getDeclaredFields();
        } catch (LinkageError e) {
            // It needs something only the app has.
            return;
        }
        for (Field field : fields) {
            Class<?> type = field.getType();
            boolean one = Setting.class.isAssignableFrom(type);
            boolean many = type.isArray() && Setting.class.isAssignableFrom(type.getComponentType());
            boolean list = List.class.isAssignableFrom(type);
            if (!Modifier.isStatic(field.getModifiers()) || !one && !many && !list) continue;
            field.setAccessible(true);
            Object value = field.get(null);
            if (value == null) continue;
            Object[] values = list ? ((List<?>) value).toArray() : many ? (Object[]) value : new Object[]{value};
            for (Object s : values) {
                if (s instanceof Setting) all.put(((Setting) s).key, c.getSimpleName() + "." + field.getName());
            }
        }
    }

    /** Just enough of a screen for the menu to say what's in it. */
    private static final class Screen extends Activity {
        private final Resources resources = new Resources(null, null, null) {
            @Override
            public DisplayMetrics getDisplayMetrics() {
                DisplayMetrics metrics = new DisplayMetrics();
                metrics.density = 1;
                return metrics;
            }

            @Override
            public Configuration getConfiguration() {
                return new Configuration();
            }
        };

        @Override
        public Resources getResources() {
            return resources;
        }

        @Override
        public Context getApplicationContext() {
            return this;
        }

        @Override
        public SharedPreferences getSharedPreferences(String name, int mode) {
            return MenuPreferences.empty();
        }
    }
}
