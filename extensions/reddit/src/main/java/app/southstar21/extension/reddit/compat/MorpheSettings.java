package app.southstar21.extension.reddit.compat;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

import java.lang.reflect.Method;

import app.southstar21.extension.reddit.RedditHooks;

/**
 * Morphe Patches' settings through their own objects, which keep the values in memory: for the settings
 * menu, long after their start up. What has to be known before that comes from
 * {@link app.southstar21.extension.shared.compat.MorphePreferences}. Never throws.
 */
final class MorpheSettings {
    /** Holds every Morphe Patches setting for Reddit: loading it registers them all. */
    static final String SETTINGS_CLASS = "app.morphe.extension.reddit.settings.Settings";
    private static final String SETTING_CLASS = "app.morphe.extension.shared.settings.Setting";

    private static boolean looked;
    private static Method fromPath, get, save;

    private MorpheSettings() {
    }

    /** What their setting {@code key} is at, in words, or {@code fallback} if they don't have it. */
    static String value(String key, String fallback) {
        try {
            Object setting = find(key);
            Object value = setting == null ? null : get.invoke(setting);
            return value != null ? value.toString() : fallback;
        } catch (Throwable t) {
            return fallback;
        }
    }

    static boolean on(String key) {
        return Boolean.parseBoolean(value(key, "false"));
    }

    /** Turns their switch {@code key} off, as their own menu does. */
    static void turnOff(String key) {
        set(key, false);
    }

    static void turnOn(String key) {
        set(key, true);
    }

    /** Opens their settings screen, as their own row does; false when it couldn't. */
    static boolean open(Activity activity) {
        try {
            Class<?> row = Class.forName("app.morphe.extension.reddit.settings.RedditActivityHook");
            try {
                row.getMethod("showSettingsDialog", Activity.class).invoke(null, activity);
            } catch (NoSuchMethodException older) {
                activity.startActivity((Intent) row.getMethod("initializeByIntent", Context.class).invoke(null, activity));
            }
            return true;
        } catch (Throwable t) {
            Log.w(RedditHooks.TAG, "Morphe Patches' settings couldn't be opened", t);
            return false;
        }
    }

    private static void set(String key, boolean on) {
        try {
            Object setting = find(key);
            if (setting != null) save.invoke(setting, on);
        } catch (Throwable t) {
            Log.e(RedditHooks.TAG, "Morphe Patches' " + key + " couldn't be set", t);
        }
    }

    private static Object find(String key) throws Exception {
        look();
        return fromPath == null ? null : fromPath.invoke(null, key);
    }

    private static synchronized void look() {
        if (looked) return;
        looked = true;
        try {
            ClassLoader loader = MorpheSettings.class.getClassLoader();
            Class.forName(SETTINGS_CLASS, true, loader);
            Class<?> setting = Class.forName(SETTING_CLASS, true, loader);
            get = setting.getMethod("get");
            save = setting.getMethod("save", Object.class);
            fromPath = setting.getMethod("getSettingFromPath", String.class);
        } catch (ClassNotFoundException notThere) {
            // No Morphe Patches in this app, which is fine.
        } catch (Throwable t) {
            Log.w(RedditHooks.TAG, "Morphe Patches' settings can't be read", t);
        }
    }
}
