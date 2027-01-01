package app.southstar21.extension.instagram;

import android.content.Context;
import android.content.res.Resources;

import java.util.concurrent.ConcurrentHashMap;

import app.southstar21.extension.instagram.settings.Settings;

/** Looks up Instagram's view ids by name. */
public final class IgIds {
    /** Instagram's own package. */
    private static final String PACKAGE = "com.instagram.android";

    private static volatile String resources;

    private IgIds() {
    }

    /**
     * Ids found, by name. Android compares the name with every one Instagram has each time it's asked, which
     * takes a millisecond or more, and an id never changes while the app runs.
     */
    private static final ConcurrentHashMap<String, Integer> FOUND = new ConcurrentHashMap<>();

    /**
     * The package Instagram's resources are under: its own, or, in one another patch has made an app of its own
     * (HushGram's "Install next to Instagram", Piko's "Clone"), that app's.
     */
    public static String packageOf(Resources res) {
        String known = resources;
        if (known != null) return known;
        if (res.getIdentifier("tab_bar", "id", PACKAGE) != 0) return resources = PACKAGE;
        Context app = Settings.applicationOrNull();
        if (app != null && res.getIdentifier("tab_bar", "id", app.getPackageName()) != 0) return resources = app.getPackageName();
        // Found under neither: asked again the next time, not kept.
        return PACKAGE;
    }

    /** The id named {@code name}, or 0. Falls back to the app's own package for a cloned or renamed app. */
    public static int find(Context context, String name) {
        Integer known = FOUND.get(name);
        if (known != null) return known;
        Resources res = context.getResources();
        int id = res.getIdentifier(name, "id", PACKAGE);
        if (id == 0) id = res.getIdentifier(name, "id", context.getPackageName());
        // One not found is asked for again: it may be in a part of the app that isn't loaded yet.
        if (id != 0) FOUND.put(name, id);
        return id;
    }
}
