package app.southstar21.extension.shared.compat;

import android.content.SharedPreferences;
import android.util.Log;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Puts this menu's settings in Morphe Patches' settings export, so their export, import and auto-export
 * carry both. Morphe exports every setting object that exists: this makes one more, a text holding ours
 * (see {@link SettingsText}), and keeps it in step. Never throws; without Morphe Patches it does nothing.
 */
public final class MorpheExport {
    private static final String TAG = "southstar21";
    /** The key in their export of this menu's settings. */
    public static final String SETTINGS = "southstar21_patches";
    /** The key of the bar's, where they're in a file of their own. */
    public static final String BAR = "southstar21_patches_bar";
    private static final String SHARED = "app.morphe.extension.shared.settings.";

    /** Held here, because SharedPreferences only holds listeners weakly. */
    private static final Map<String, SharedPreferences.OnSharedPreferenceChangeListener> LISTENERS = new HashMap<>();
    private static final Set<String> STARTED = new HashSet<>();

    private MorpheExport() {
    }

    /**
     * Call once Morphe Patches' own classes are ready, so not before the main screen is there. Once for each
     * file with settings; again for the same {@code key} does nothing.
     *
     * @param settingsClass their settings for this app, which registers every one of them
     * @param key           {@link #SETTINGS} or {@link #BAR}
     * @param ours          the preferences this menu's settings are in
     * @param known         the settings in them by key, with the type each is stored as. Whatever else is
     *                      kept there stays out both ways, like Community's sign-in and the agreement
     */
    public static synchronized void start(String settingsClass, String key, SharedPreferences ours,
            Map<String, Class<?>> known) {
        if (ours == null || !STARTED.add(key)) return;
        try {
            ClassLoader loader = MorpheExport.class.getClassLoader();
            Class.forName(settingsClass, true, loader);
            Class<?> setting = Class.forName(SHARED + "Setting", true, loader);
            Class<?> callback = Class.forName(SHARED + "Setting$ImportExportCallback", true, loader);
            Method get = setting.getMethod("get");
            Method save = setting.getMethod("save", Object.class);
            // Needs a restart: the settings are read into memory as the app starts.
            Object text = Class.forName(SHARED + "StringSetting", true, loader)
                    .getConstructor(String.class, String.class, boolean.class).newInstance(key, "", true);

            setting.getMethod("addImportExportCallback", callback).invoke(null,
                    Proxy.newProxyInstance(loader, new Class<?>[]{callback}, (proxy, method, args) -> {
                        if (method.getName().equals("settingsImported")) {
                            imported((String) get.invoke(text), ours, known);
                            save(save, text, ours, known);
                        }
                        return null;
                    }));

            // Emptied first, so that Morphe sees a change: an auto-export may have run before this.
            setting.getMethod("resetToDefault").invoke(text);
            save(save, text, ours, known);
            SharedPreferences.OnSharedPreferenceChangeListener listener = (prefs, changed) -> save(save, text, ours, known);
            LISTENERS.put(key, listener);
            ours.registerOnSharedPreferenceChangeListener(listener);
        } catch (ClassNotFoundException e) {
            // No Morphe Patches in this app.
        } catch (Throwable t) {
            Log.w(TAG, "The settings can't be added to Morphe Patches' export", t);
        }
    }

    private static void save(Method save, Object text, SharedPreferences ours, Map<String, Class<?>> known) {
        try {
            save.invoke(text, SettingsText.write(ours.getAll(), known));
        } catch (Throwable t) {
            Log.w(TAG, "Morphe Patches' export couldn't be updated", t);
        }
    }

    /** Puts the imported settings in place of ours. An export from before this has none: ours stay. */
    static void imported(String text, SharedPreferences ours, Map<String, Class<?>> known) {
        Map<String, Object> values = SettingsText.read(text, known);
        if (values == null) return;
        SharedPreferences.Editor editor = ours.edit();
        for (String key : SettingsText.settings(ours.getAll(), known).keySet()) {
            if (!values.containsKey(key)) editor.remove(key);
        }
        for (Map.Entry<String, Object> entry : values.entrySet()) {
            Object value = entry.getValue();
            if (value instanceof Boolean) editor.putBoolean(entry.getKey(), (Boolean) value);
            else if (value instanceof Integer) editor.putInt(entry.getKey(), (Integer) value);
            else editor.putString(entry.getKey(), (String) value);
        }
        // Written now: the app may be restarted right after an import.
        editor.commit();
    }
}
