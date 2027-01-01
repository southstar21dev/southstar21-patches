package app.southstar21.extension.youtube.compat;

import android.app.Activity;
import android.content.Context;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.compat.MorphePreferences;
import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.menu.Overlap;

/** Where Morphe Patches do something to the navigation bar too, and who gives way. */
public final class Compatibility {
    /** Which of {@link PatchSets} are for YouTube. */
    public static final String APP = "youtube";

    private static final String PAGE = "Morphe > App > Navigation > Navigation bar > ";
    private static final String GLASS_BAR = "morphe_navigation_bar_glass";
    private static final String STYLE = "morphe_navigation_bar_style";
    /** With this style their glass bar doesn't show, on or not. */
    private static final String OPAQUE = "OPAQUE";
    /** How their glass looks, from 2.9 on. Off turns every glass place off, whatever its own switch says. */
    private static final String GLASS_STYLE = "morphe_glass_style", NO_GLASS = "OFF"; // i18n: skip
    private static final String MINIPLAYER = "morphe_miniplayer_type", MINIMAL = "MINIMAL_BAR"; // i18n: skip
    private static final String HIDE_BAR = "morphe_hide_navigation_bar";
    private static final String KEEP_BAR = "morphe_disable_auto_hide_navigation_bar";
    /**
     * Their other glass bar, a switch under a main one. Their settings screen lists only the page both are
     * on, so that's what tells whether the patch is in this app.
     */
    private static final String LIQUID_GLASS = "morphe_liquid_glass";
    private static final String LIQUID_GLASS_BAR = "morphe_liquid_glass_navigation_bar";
    private static final String LIQUID_GLASS_PAGE = "morphe_liquid_glass_settings";

    private static final MorphePreferences STORED = new MorphePreferences(MorpheSettings.SETTINGS_CLASS);

    private Compatibility() {
    }

    // region From what's stored

    /** Whether Morphe Patches' own bar shows, or none at all: ours stays out of its way then. */
    public static boolean barYields(Context context) {
        return glassBarShows(context)
                || STORED.on(context, HIDE_BAR, false)
                || STORED.on(context, LIQUID_GLASS_PAGE, LIQUID_GLASS, false)
                && STORED.on(context, LIQUID_GLASS_PAGE, LIQUID_GLASS_BAR, true);
    }

    private static boolean glassBarShows(Context context) {
        return STORED.on(context, GLASS_BAR, false) && !OPAQUE.equals(STORED.choice(context, STYLE, ""))
                && !NO_GLASS.equals(STORED.choice(context, GLASS_STYLE, ""));
    }

    /** Whether Morphe Patches slide the bar away while a list scrolls, which they do unless told not to. */
    public static boolean slidesWhileScrolling(Context context) {
        // Only with their patch for the bar in this app. A switch nobody ever stored tells: it is at
        // its default if their settings list the one for this, and off if they don't.
        return STORED.on(context, KEEP_BAR, "southstar21_never_stored", true) && !STORED.on(context, KEEP_BAR, false);
    }

    /** Morphe Patches' changed settings, for a report. Null when they aren't in this app. */
    public static List<String[]> changed(Context context) {
        List<String> clashing = new ArrayList<>();
        if (glassBarShows(context)) clashing.add(GLASS_BAR);
        if (STORED.on(context, HIDE_BAR, false)) clashing.add(HIDE_BAR);
        if (STORED.on(context, LIQUID_GLASS_PAGE, LIQUID_GLASS, false)
                && STORED.on(context, LIQUID_GLASS_PAGE, LIQUID_GLASS_BAR, true)) {
            clashing.add(LIQUID_GLASS);
        }
        return STORED.changed(context, clashing);
    }

    // endregion

    // region The page

    public static boolean morpheInstalled() {
        return STORED.installed();
    }

    /** Opens Morphe Patches' settings; false when it couldn't. */
    public static boolean openMorphe(Activity activity) {
        return MorpheSettings.open(activity);
    }

    public static List<Overlap> overlaps(Context context) {
        // Listed with or without Morphe Patches in the app: all read as off then.
        List<Overlap> all = new ArrayList<>();

        String style = MorpheSettings.value(STYLE, "DEFAULT");
        boolean glass = on(GLASS_BAR) && !style.equals(OPAQUE) && !MorpheSettings.value(GLASS_STYLE, "").equals(NO_GLASS);
        all.add(barClash("Enable glass navigation bar", "Glass", glass,
                "Morphe's own glass bar. With it on, theirs shows and this one stays away.",
                () -> MorpheSettings.set(GLASS_BAR, false))
                .topic("Tab bar", "tabs", 0).undo(() -> MorpheSettings.set(GLASS_BAR, true)));
        all.add(barClash("Liquid glass, for the navigation bar", "Glass > Liquid glass",
                on(LIQUID_GLASS) && on(LIQUID_GLASS_BAR),
                "Morphe's other glass bar. With it on, theirs shows and this one stays away. Turning it off "
                        + "leaves the rest of their liquid glass on.",
                () -> MorpheSettings.set(LIQUID_GLASS_BAR, false))
                .topic("Glass", "frost", 0).undo(() -> MorpheSettings.set(LIQUID_GLASS_BAR, true)));
        all.add(barClash("Hide navigation bar", "Appearance", on(HIDE_BAR),
                "Takes the bar away, this one too.",
                () -> MorpheSettings.set(HIDE_BAR, false))
                .topic(null, "hide", 0).undo(() -> MorpheSettings.set(HIDE_BAR, true)));

        boolean ours = BarSettings.SHRINK_ON_SCROLL.get();
        all.add(settled("Disable auto-hiding navigation bar", "Appearance", slidesWhileScrolling(context),
                "While it's off, Morphe slides the bar away as you scroll down. Shrink while scrolling goes first: "
                        + "with it on, this bar shrinks or hides as you picked, whatever this is set to. With it off, "
                        + "Morphe's setting counts. Changing Morphe's takes a restart.",
                ours ? "Off, without effect" : "Off, so Morphe hides the bar", ours ? "On, without effect" : "On, the bar stays"));
        all.add(settled("Navigation bar style", "Appearance", !style.equals("DEFAULT"),
                "How see-through YouTube's bar is. This one takes its place, so it changes nothing.",
                "Set, without effect", "Default"));
        all.add(settled("Enable narrow navigation buttons", "Appearance", on("morphe_narrow_navigation_buttons"),
                "This bar spaces its tabs itself, so it changes nothing.", "On, without effect", "Off"));
        all.add(settled("Hide navigation button labels", "Appearance", on("morphe_hide_navigation_button_labels"),
                "Only the Expressive bars show names. They have a switch of their own in their garage.",
                "On, without effect", "Off"));
        all.add(settled("Hidden, added and reordered buttons", "Buttons", changedButtons(),
                "This bar shows the same buttons in the same order. It needs two to six: with fewer or more, "
                        + "YouTube's own bar shows.",
                "Changed, and followed", "As YouTube has them"));
        all.add(settled("Hide new content dot", "Appearance", on("morphe_hide_navigation_new_content_dot"),
                "The dots go from this bar too.", "On, and followed", "Off"));
        all.add(settled("Enable navigation bar animations", "Appearance", on("morphe_navigation_bar_animations"),
                "This bar shows YouTube's own icons, whatever they do.", "On, and followed", "Off"));
        all.add(new Overlap("Theme colors", "They color the pages behind the bar. The bar keeps the colors set in its garage.")
                .where("Morphe > App > Appearance").state(Overlap.State.SETTLED, "Works together"));
        all.add(new Overlap("Miniplayer type", "The mini player stands above this bar, whatever its height.")
                .where("Morphe > Playback > Player > Miniplayer").state(Overlap.State.SETTLED, "Works together"));

        all.add(new Overlap("Glass miniplayer", "Morphe's own needs Morphe's glass bar, so with this bar it changes nothing. "
                + "This bar has a Glass miniplayer of its own, under Navigation bar.")
                .where("Morphe > Playback > Player > Miniplayer").state(Overlap.State.SETTLED, "Works together"));

        String redesign = "M3-Redesign"; // i18n: skip
        boolean there = PatchSets.installed(APP, redesign);
        for (String name : new String[]{"Glass navigation bar blur", "Glass navigation bar spacing & margins"}) { // i18n: skip
            all.add(new Overlap(name, "Changes Morphe's glass bar. While this bar shows, that one doesn't.").from(redesign)
                    .state(there ? Overlap.State.SETTLED : Overlap.State.CLEAR,
                            there ? "Without effect on this bar" : "Not in this build"));
        }
        return all;
    }

    private static Overlap barClash(String name, String where, boolean on, String what, Runnable turnOff) {
        Overlap one = new Overlap(name, what).where(PAGE + where);
        if (!on) return one.state(Overlap.State.CLEAR, "Off");
        return one.state(Overlap.State.CLASHING, "On, so this bar stays away").action("Turn off", true, turnOff);
    }

    private static Overlap settled(String name, String where, boolean active, String what, String now, String otherwise) {
        return new Overlap(name, what).where(PAGE + where)
                .state(active ? Overlap.State.SETTLED : Overlap.State.CLEAR, active ? now : otherwise);
    }

    private static boolean changedButtons() {
        for (String button : new String[]{"hide_home", "hide_shorts", "hide_create", "hide_subscriptions",
                "hide_notifications", "hide_you", "show_search", "show_watch_later", "show_downloads", "show_history",
                "show_settings"}) {
            if (on("morphe_" + button + "_button")) return true;
        }
        return on("morphe_swap_create_with_notifications_button")
                || !MorpheSettings.value("morphe_navigation_buttons_order", "").isEmpty();
    }

    /** Whether the miniplayer is the one that looks like a bar. */
    public static boolean minimalMiniplayer() {
        return MorpheSettings.value(MINIPLAYER, "").equals(MINIMAL);
    }

    private static boolean on(String key) {
        return Boolean.parseBoolean(MorpheSettings.value(key, "false"));
    }

    // endregion
}
