package app.southstar21.extension.reddit.compat;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import app.southstar21.extension.reddit.RedditHooks;
import app.southstar21.extension.shared.community.Diagnostics;

/**
 * bin0culars' settings through their own class, which knows each one's default, and which ones the patches
 * in this app have: a switch of a patch that isn't there is off. It needs nothing but the application, so it
 * can be asked at the start already. Never throws.
 */
public final class BinocularsSettings {
    private static final String SETTINGS_CLASS = "app.bin0culars.extension.reddit.settings.BinocularsMods";
    private static final String PREFERENCES = "bin0culars_mods";

    private static boolean looked;
    private static Class<?> settings;

    private BinocularsSettings() {
    }

    public static boolean installed() {
        return look() != null;
    }

    static boolean on(String key) {
        return Boolean.TRUE.equals(ask("isEnabled", key));
    }

    /** What their slider {@code key} is at, or {@code fallback} without it. */
    static int number(String key, int fallback) {
        if (!Boolean.TRUE.equals(ask("hasSetting", key))) return fallback;
        Object value = ask("getInt", key);
        return value instanceof Integer ? (Integer) value : fallback;
    }

    /** Whether something is stored under {@code key}, as for the buttons of the bar. */
    static boolean stores(Context context, String key) {
        try {
            Object value = installed() ? preferences(context).getAll().get(key) : null;
            return value != null && !value.toString().isEmpty();
        } catch (Throwable t) {
            return false;
        }
    }

    /** Turns their switch {@code key} off, as their own menu does. */
    static void turnOff(String key) {
        turn(key, false);
    }

    static void turnOn(String key) {
        turn(key, true);
    }

    private static void turn(String key, boolean on) {
        try {
            Class<?> theirs = look();
            if (theirs != null) theirs.getMethod("setEnabled", String.class, boolean.class).invoke(null, key, on);
        } catch (Throwable t) {
            Log.e(RedditHooks.TAG, "bin0culars' " + key + " couldn't be set", t);
        }
    }

    /** Their changed settings for a report, those in {@code clashing} marked and first. Null when they aren't in this app. */
    static List<String[]> changed(Context context, Collection<String> clashing) {
        if (!installed()) return null;
        try {
            return changed(preferences(context).getAll(), clashing);
        } catch (Throwable t) {
            return new ArrayList<>();
        }
    }

    /** Switches and numbers. Anything else may name a community or have been typed, so it's left out. */
    static List<String[]> changed(Map<String, ?> stored, Collection<String> clashing) {
        List<String[]> clashes = new ArrayList<>(), rest = new ArrayList<>();
        for (String key : Diagnostics.sorted(stored.keySet())) {
            Object value = stored.get(key);
            if (!(value instanceof Boolean) && !(value instanceof Integer)) continue;
            String worded = Diagnostics.word(key, value);
            if (worded == null) continue;
            boolean clash = clashing.contains(key);
            (clash ? clashes : rest).add(new String[]{Diagnostics.title(key, ""), worded, clash ? "clash" : ""});
        }
        clashes.addAll(rest);
        return clashes;
    }

    private static SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    private static Object ask(String what, String key) {
        try {
            Class<?> theirs = look();
            return theirs == null ? null : theirs.getMethod(what, String.class).invoke(null, key);
        } catch (Throwable t) {
            Log.w(RedditHooks.TAG, "bin0culars' " + key + " can't be read", t);
            return null;
        }
    }

    private static synchronized Class<?> look() {
        if (looked) return settings;
        looked = true;
        try {
            settings = Class.forName(SETTINGS_CLASS, true, BinocularsSettings.class.getClassLoader());
        } catch (Throwable t) {
            // Not in this app.
        }
        return settings;
    }
}
