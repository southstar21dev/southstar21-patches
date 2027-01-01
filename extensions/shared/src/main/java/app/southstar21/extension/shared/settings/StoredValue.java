package app.southstar21.extension.shared.settings;

import android.content.SharedPreferences;

/**
 * Reads a stored setting. One kept as another type, from a build that stored it differently, counts as not
 * stored: {@link SharedPreferences} throws for it, and that would take whatever reads it down with it.
 */
public final class StoredValue {
    private StoredValue() {
    }

    public static int number(SharedPreferences prefs, String key, int fallback) {
        try {
            return prefs.getInt(key, fallback);
        } catch (ClassCastException e) {
            return fallback;
        }
    }

    public static boolean on(SharedPreferences prefs, String key, boolean fallback) {
        try {
            return prefs.getBoolean(key, fallback);
        } catch (ClassCastException e) {
            return fallback;
        }
    }

    public static String text(SharedPreferences prefs, String key, String fallback) {
        try {
            return prefs.getString(key, fallback);
        } catch (ClassCastException e) {
            return fallback;
        }
    }
}
