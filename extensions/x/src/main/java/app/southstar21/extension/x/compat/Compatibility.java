package app.southstar21.extension.x.compat;

import android.app.Activity;
import android.content.Intent;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.community.Diagnostics;
import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.menu.Overlap;
import app.southstar21.extension.shared.menu.Partner;

/** Where other patches do something to the navigation bar too, and what comes of it. */
public final class Compatibility {
    /** Which of {@link PatchSets} are for X. */
    public static final String APP = "x";
    private static final int FEWEST_TABS = 2;

    private static final String BLUR = "newx.appearance.disable_blur", THEME = "newx.theme.dark_style",
            FONT = "newx.content.custom_font.enabled";

    private Compatibility() {
    }

    /** The name of Piko's own row in X's sidebar, or null while it has none there. */
    public static String pikoSidebarTitle() {
        return PikoSettings.drawerTitle();
    }

    public static boolean pikoInstalled() {
        return PikoSettings.installed();
    }

    /** Opens Piko's settings; false when it couldn't. */
    public static boolean openPiko(Activity activity) {
        try {
            activity.startActivity(new Intent().setClassName(activity,
                    "app.morphe.extension.newx.settings.NewXSettingsActivity"));
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** @param tabs how many tabs X's bar has now, below 0 when that isn't known */
    public static List<Overlap> overlaps(int tabs) {
        // Listed with or without Piko in the app: all read as not in this build then.
        List<Overlap> all = new ArrayList<>();
        addPiko(all, tabs);
        addSwipe(all);
        String glass = "Changes the look of X's own glass bar. This bar shows in its place and has its own look, set in the Glass garage.";
        String handy = "Piko NewX Handy", handyBar = "Enable Liquid Glass navigation bar"; // i18n: skip
        String rlx = "RLX Patches", rlxBar = "NewX: Glass navigation bar"; // i18n: skip
        all.add(there(handy, handyBar, glass, "Without effect on this bar"));
        all.add(there(rlx, rlxBar, glass, "Without effect on this bar"));
        return all;
    }

    private static void addSwipe(List<Overlap> all) {
        all.add(there(Partner.X_SWIPE, "Floating frosted glass navigation bar", // i18n: skip
                "Turns on X's own glass bar, which this bar takes the place of. X's header and the small Spaces bar keep "
                        + "their glass.", "Without effect on this bar"));
        all.add(there(Partner.X_SWIPE, "Modern side menu", // i18n: skip
                "X's page slides aside for its side menu, and this bar slides along with it.", "Works together"));
    }

    /** A patch without a setting: which of a set's patches were picked can't be told, only that the set is there. */
    private static Overlap there(String set, String name, String what, String now) {
        boolean there = PatchSets.installed(APP, set);
        return new Overlap(name, what).from(set)
                .state(there ? Overlap.State.SETTLED : Overlap.State.CLEAR, there ? now : "Not in this build");
    }

    private static void addPiko(List<Overlap> all, int tabs) {
        boolean edited = PikoSettings.has("newx.navigation.editor");
        boolean few = edited && tabs >= 0 && tabs < FEWEST_TABS;
        all.add(new Overlap("Navigation bar",
                "This bar shows the same tabs in the same order, with Piko's shortcuts and hidden badges. It needs two "
                        + "tabs or more: with fewer, X's own bar shows.")
                .where("Piko Settings > Navigation")
                .state(edited ? Overlap.State.SETTLED : Overlap.State.CLEAR,
                        !edited ? "Not in this build" : few ? "Fewer than two tabs, so X's own bar shows" : "Followed"));

        all.add(new Overlap("Disable Compose blur",
                "Takes the blur off X's own bars. This bar's glass has a blur of its own, set in the Glass garage.")
                .where("Piko Settings > Appearance").state(state(PikoSettings.on(BLUR)),
                        PikoSettings.on(BLUR) ? "On, without effect on this bar" : off(BLUR)));

        all.add(new Overlap("Theme", "This bar takes its colors from X's page, whichever theme that is in.")
                .where("Piko Settings > Appearance")
                .state(state(PikoSettings.has(THEME)), PikoSettings.has(THEME) ? "Followed" : "Not in this build"));

        all.add(new Overlap("Custom font", "The names in the Expressive bars stay in the phone's own font.")
                .where("Piko Settings > Appearance > Font style").state(state(PikoSettings.on(FONT)),
                        PikoSettings.on(FONT) ? "On, without effect on this bar" : off(FONT)));

        String switches = "newx.advanced.feature_switches.manage";
        all.add(new Overlap("Manage feature switches",
                "This bar needs X's glass layout, so that switch counts as on while this bar shows, whatever it is set to there.")
                .where("Piko Settings > Advanced > Feature switches").state(state(PikoSettings.has(switches)),
                        PikoSettings.has(switches) ? "This bar's switch is kept on" : "Not in this build"));
    }

    /** Piko's changed settings that this one knows, for a report. Null when Piko isn't in this app. */
    public static List<String[]> changed() {
        if (!PikoSettings.installed()) return null;
        List<String[]> rows = new ArrayList<>();
        if (PikoSettings.on(BLUR)) rows.add(new String[]{"Disable Compose blur", "On", ""}); // i18n: skip
        String theme = Diagnostics.word("theme", PikoSettings.text(THEME, "")); // i18n: skip
        if (theme != null) rows.add(new String[]{"Theme", theme, ""}); // i18n: skip
        if (PikoSettings.on(FONT)) rows.add(new String[]{"Custom font", "On", ""}); // i18n: skip
        return rows;
    }

    private static Overlap.State state(boolean there) {
        return there ? Overlap.State.SETTLED : Overlap.State.CLEAR;
    }

    private static String off(String id) {
        return PikoSettings.has(id) ? "Off" : "Not in this build";
    }
}
