package app.southstar21.extension.reddit.compat;

import android.app.Activity;
import android.content.Context;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import app.southstar21.extension.shared.compat.MorphePreferences;
import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.menu.Overlap;

/** Where Morphe Patches and bin0culars' do something to the navigation bar too, and who gives way. */
public final class Compatibility {
    /** Which of {@link PatchSets} are for Reddit. */
    public static final String APP = "reddit";

    private static final String PAGE = "Morphe > Navigation";
    private static final String GLASS_BAR = "morphe_glass_navigation_bar";
    private static final String SEE_THROUGH_STATUS_BAR = "morphe_see_through_status_bar";

    private static final String BINOCULARS_PAGE = "bin0culars mods > Navigation bar";
    private static final String BINOCULARS_BAR = "glass_navigation";
    private static final String BINOCULARS_STATUS_BAR = "see_through_status_bar";

    private static final MorphePreferences STORED = new MorphePreferences(MorpheSettings.SETTINGS_CLASS);

    private Compatibility() {
    }

    /** At the start, from what's stored: whether other patches' own bar shows. Ours stays out of its way then. */
    public static boolean barYields(Context context) {
        return STORED.on(context, GLASS_BAR, false) || BinocularsSettings.on(BINOCULARS_BAR);
    }

    /** The same for their own way to let Home scroll under the status bar. */
    public static boolean topYields(Context context) {
        return STORED.on(context, SEE_THROUGH_STATUS_BAR, false) || BinocularsSettings.on(BINOCULARS_STATUS_BAR);
    }

    /** Morphe Patches' changed settings, for a report. Null when they aren't in this app. */
    public static List<String[]> morpheChanged(Context context) {
        return STORED.changed(context, STORED.on(context, GLASS_BAR, false) ? Collections.singleton(GLASS_BAR) : Collections.emptySet());
    }

    /** The same of bin0culars'. */
    public static List<String[]> binocularsChanged(Context context) {
        return BinocularsSettings.changed(context,
                BinocularsSettings.on(BINOCULARS_BAR) ? Collections.singleton(BINOCULARS_BAR) : Collections.emptySet());
    }

    public static boolean morpheInstalled() {
        return STORED.installed();
    }

    public static boolean binocularsInstalled() {
        return BinocularsSettings.installed();
    }

    /** Opens Morphe Patches' settings; false when it couldn't. */
    public static boolean openMorphe(Activity activity) {
        return MorpheSettings.open(activity);
    }

    public static List<Overlap> overlaps(Context context) {
        // Listed with or without the two in the app: all read as off then.
        List<Overlap> all = new ArrayList<>();
        addMorphe(all);
        addBinoculars(context, all);
        String followed = "This bar shows the same buttons in the same order, shortcuts included. It needs two to six: with "
                + "fewer or more, Reddit's own bar shows.";
        String tweakbox = "Tweakbox Patches", tweakboxBar = "Customize navigation bar"; // i18n: skip
        String redditpatch = "redditpatch", redditpatchBar = "Hide navigation clutter"; // i18n: skip
        all.add(there(tweakbox, tweakboxBar, followed, "Followed"));
        all.add(there(redditpatch, redditpatchBar, followed, "Followed"));
        all.add(there("Adobo", "Disable bottom navigation bar auto-hide", // i18n: skip
                "This bar goes by its own Shrink while scrolling setting.", "Without effect on this bar"));
        return all;
    }

    /** A patch whose setting isn't read here: only that its set is in this app can be told. */
    private static Overlap there(String set, String name, String what, String now) {
        boolean there = PatchSets.installed(APP, set);
        return new Overlap(name, what).from(set)
                .state(there ? Overlap.State.SETTLED : Overlap.State.CLEAR, there ? now : "Not in this build");
    }

    private static void addMorphe(List<Overlap> all) {
        Overlap glass = new Overlap("Custom bar style",
                "Morphe's own floating bar. With it on, theirs shows and this one stays away.").where("Morphe > Navigation > Bar style");
        all.add(MorpheSettings.on(GLASS_BAR)
                ? glass.state(Overlap.State.CLASHING, "On, so this bar stays away")
                .topic("Tab bar", "tabs", 0).action("Turn off", true, () -> MorpheSettings.turnOff(GLASS_BAR))
                .undo(() -> MorpheSettings.turnOn(GLASS_BAR))
                : glass.topic("Tab bar", "tabs", 0).state(Overlap.State.CLEAR, "Off"));

        all.add(settled(PAGE, "Edit navigation bar", !MorpheSettings.value("morphe_navigation_bar_tabs", "").isEmpty(),
                "This bar shows the same buttons in the same order, shortcuts included. It needs two to six: with "
                        + "fewer or more, Reddit's own bar shows.", "Changed, and followed", "As Reddit has it"));
        all.add(settled(PAGE, "Swipe bar to change visibility", MorpheSettings.on("morphe_swipe_bottom_bar"),
                "A swipe up or down on the bar still tells Morphe to keep Reddit's bar visible or not, and it says so. This "
                        + "bar goes by its own Shrink while scrolling setting.", "On, without effect", "Off"));
        all.add(settled(PAGE, "Keep bar visible while scrolling", MorpheSettings.on("morphe_disable_bottom_bar_auto_hide"),
                "This bar goes by its own Shrink while scrolling setting.", "On, without effect", "Off"));
        all.add(settled(PAGE, "High-contrast buttons", MorpheSettings.on("morphe_high_contrast_navigation_buttons"),
                "The colors of this bar are set in its garage. Morphe's still count for the tabs at the top.",
                "On, without effect here", "Off"));
        all.add(settled(PAGE, "Icon size and label size", !"100".equals(MorpheSettings.value("morphe_navigation_icon_size", "100"))
                        || !"100".equals(MorpheSettings.value("morphe_navigation_label_size", "100")),
                "The sizes in this bar are set in its garage.", "Changed, without effect", "Default"));
    }

    private static void addBinoculars(Context context, List<Overlap> all) {
        Overlap glass = new Overlap("Custom bar style",
                "The floating bar of bin0culars. With it on, theirs shows and this one stays away.").where(BINOCULARS_PAGE);
        all.add(BinocularsSettings.on(BINOCULARS_BAR)
                ? glass.state(Overlap.State.CLASHING, "On, so this bar stays away")
                .topic("Tab bar", "tabs", 0).action("Turn off", true, () -> BinocularsSettings.turnOff(BINOCULARS_BAR))
                .undo(() -> BinocularsSettings.turnOn(BINOCULARS_BAR))
                : glass.topic("Tab bar", "tabs", 0).state(Overlap.State.CLEAR, "Off"));

        all.add(settled(BINOCULARS_PAGE, "Edit navigation bar", BinocularsSettings.stores(context, "nav_bar_tabs"),
                "This bar shows the same buttons in the same order, shortcuts included. It needs two to six: with "
                        + "fewer or more, Reddit's own bar shows.", "Changed, and followed", "As Reddit has it"));
        all.add(settled(BINOCULARS_PAGE, "Swipe on bar to hide or pin it", BinocularsSettings.on("swipe_bottom_bar"),
                "A swipe up or down on the bar still tells bin0culars to keep Reddit's bar visible or not, and it says so. "
                        + "This bar goes by its own Shrink while scrolling setting.", "On, without effect", "Off"));
        all.add(settled(BINOCULARS_PAGE, "Keep bar visible while scrolling", BinocularsSettings.on("disable_bottom_bar_auto_hide"),
                "This bar goes by its own Shrink while scrolling setting.", "On, without effect", "Off"));
        all.add(settled(BINOCULARS_PAGE, "High-contrast buttons", BinocularsSettings.on("high_contrast_navigation_buttons"),
                "The colors of this bar are set in its garage. Those of bin0culars still count for the tabs at the top.",
                "On, without effect here", "Off"));
        all.add(settled(BINOCULARS_PAGE, "Icon size and label size", BinocularsSettings.number("navigation_icon_size", 100) != 100
                        || BinocularsSettings.number("navigation_label_size", 100) != 100,
                "The sizes in this bar are set in its garage.", "Changed, without effect", "Default"));
    }

    private static Overlap settled(String page, String name, boolean active, String what, String now, String otherwise) {
        return new Overlap(name, what).where(page)
                .state(active ? Overlap.State.SETTLED : Overlap.State.CLEAR, active ? now : otherwise);
    }
}
