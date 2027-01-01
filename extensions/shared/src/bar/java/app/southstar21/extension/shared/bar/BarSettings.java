package app.southstar21.extension.shared.bar;

import app.southstar21.extension.shared.settings.SystemColors;

/**
 * The bar's settings. The app's menu shows those of {@link #behavior()} on a page of its own; the look's are
 * the garages'. Their keys are the same in every app, so shared codes mean the same everywhere.
 */
public final class BarSettings {
    private BarSettings() {
    }

    /** The floating bar, instead of the app's own. Read as the app builds its page: a change takes a restart. */
    public static final BooleanSetting ON = new BooleanSetting("bar_on",
            "Navigation bar", "A new tab bar: a solid pill, iOS 26 style Liquid Glass, or Material 3 Expressive.",
            true, true);

    public static final IntSetting BLUR_RADIUS = new IntSetting("liquid_glass_blur_radius",
            "Blur radius", "How frosted the glass is.", false,
            0, 40, "dp", () -> 4)
            .help("How much what's behind the bar is blurred. Low values leave the page readable through it; higher ones frost the glass.");
    public static final IntSetting REFRACTION = new IntSetting("liquid_glass_refraction",
            "Refraction", "How strongly the glass edge bends what's behind it.", false,
            0, 100, "%", () -> 60)
            .help("How strongly the rim of the glass bends what's behind it, like the edge of a thick lens.");
    public static final IntSetting EDGE_COLORS = new IntSetting("liquid_glass_edge_colors",
            "Edge colors", "Rainbow fringing at the edge of the selection drop, like real glass.", false,
            0, 100, "%", () -> 50)
            .help("When the selection drop is pressed, its edge splits light into rainbow fringes, strongest at the corners, like real glass. Needs Android 13 or newer.");
    public static final BooleanSetting SOUTHSTAR21_STYLE = new BooleanSetting("liquid_glass_southstar21_style",
            "southstar21 style", "Thicker glass, and a press swells the selection into a drop of glass.",
            false, true)
            .help("Changes how the bar moves and how thick its glass is. A press swells the selection into a drop of clear glass that wobbles and stretches as you drag it, and the bar shrinks back behind it, leans and glows under your finger.");
    public static final BooleanSetting GLASS_WHILE_DRAGGING = new BooleanSetting("liquid_glass_glass_while_dragging",
            "Glass while dragging", "The selection turns into clear glass while you press or drag it.", false,
            false)
            .help("On stock iOS the selected tab's grey capsule stays grey while you press and drag it along "
                    + "the bar. Turn this on and it turns into a piece of clear glass instead, with a lit rim and "
                    + "colored fringes at its edge. Applies to the iOS style; the southstar21 style always uses "
                    + "its glass drop.");
    public static final BooleanSetting GLASSY_PILL = new BooleanSetting("liquid_glass_glassy_pill",
            "3D selection pill", "The selected tab's pill gets a glass body with a highlight, rim and shadow.", false,
            false)
            .help("Gives the selected tab's resting capsule a glass body: a shadow, a highlight on top and a bright rim.");

    public static final BooleanSetting SHRINK_ON_SCROLL = new BooleanSetting("liquid_glass_shrink_on_scroll",
            "Shrink while scrolling", "Scrolling down shrinks or hides the bar, scrolling up brings it back.",
            false, true)
            .help("Scrolling down a feed shrinks the bar out of the way, or hides it (see When scrolling), "
                    + "scrolling back up brings it back. The docked Expressive bar doesn't shrink, it can only hide.")
            .preview((activity, dark) -> new ScrollDemo(activity, dark, BarSettings.SHRINK_ON_SCROLL));
    /** Stored index of {@link #SCROLL_ACTION}: shrink the bar, or slide it off. */
    public static final int SCROLL_SHRINK = 0, SCROLL_HIDE = 1;
    public static final ChoiceSetting SCROLL_ACTION = new ChoiceSetting("liquid_glass_scroll_action",
            "When scrolling", "Shrink or hide the bar while you scroll down.", false,
            new String[]{"Shrink", "Hide"}, null, SCROLL_SHRINK)
            .help("What scrolling down does while Shrink while scrolling is on. Shrink makes the bar "
                    + "smaller. Hide slides the whole bar off the bottom of the screen. Scrolling up "
                    + "or switching tab brings it back. Shrunk size only applies to Shrink. The Material 3 "
                    + "Expressive bars fold to the open tab instead of getting smaller, and the docked one stays.")
            .preview((activity, dark) -> new ScrollDemo(activity, dark, BarSettings.SCROLL_ACTION));

    /** The bar's style, picked with the two cards on its page: a solid pill, or liquid glass. */
    public static final BooleanSetting SOLID = new BooleanSetting("liquid_glass_solid",
            "Solid", "A plain floating bar: by far the lightest, recommended for older phones.", false,
            false);

    /**
     * Material 3 Expressive, the third style card. Kept beside {@link #SOLID}, which is on with
     * it: like the solid bar it shows nothing of what's behind it, and turning Solid off gives glass.
     */
    public static final BooleanSetting EXPRESSIVE = new BooleanSetting("expressive_bar_on",
            "Material 3 Expressive", "Bold shapes and springy motion.", false, false);
    /** Stored by index, one less than {@link BarStyle#expressive}. */
    public static final ChoiceSetting EXPRESSIVE_BAR = new ChoiceSetting("expressive_bar",
            "Bar", "Which Expressive bar.", false,
            new String[]{"Shape toolbar", "Button group", "Named tab", "Docked", "Glow"}, null, 0);
    public static final ChoiceSetting EXPRESSIVE_COLORS = new ChoiceSetting("expressive_bar_colors",
            "Colors", "Where the bar's colors come from.", false,
            ExpressiveColors.NAMES, ExpressiveColors.SWATCHES, 0, SystemColors.INDIGO)
            .help("Wallpaper uses the colors Android makes from your wallpaper, like Google's own apps. It needs "
                    + "Android 12 or newer; before that it's Material's purple. The others are fixed colors.");
    public static final BooleanSetting EXPRESSIVE_NAMES = new BooleanSetting("expressive_bar_names",
            "Tab names", "Shows each tab's name under its icon. Docked bar only.", false, true)
            .help("The docked bar shows the name of every tab under its icon. Off, it's icons only. The named "
                    + "tab bar always shows the open tab's name, and the others never show names.");

    /** Whether the bar is one of the Expressive ones. */
    public static boolean expressiveChosen() {
        return SOLID.get() && EXPRESSIVE.get() && BarKit.app().expressive();
    }

    /** False for the docked bar, which pages always end above. */
    public static boolean floats() {
        return !expressiveChosen() || EXPRESSIVE_BAR.get() + 1 != ExpressiveLayout.DOCKED;
    }

    /** Whoever had Expressive picked in an app that no longer has it gets the style everybody starts with. */
    static void dropExpressive() {
        if (EXPRESSIVE.get() && !BarKit.app().expressive()) pickStyle(false, false);
    }

    /** Picks one of the styles. */
    public static void pickStyle(boolean solid, boolean expressive) {
        if (EXPRESSIVE.get() != expressive) EXPRESSIVE.set(expressive);
        if (SOLID.get() != solid) SOLID.set(solid);
    }

    public static final BooleanSetting TILT_LIGHT = new BooleanSetting("liquid_glass_tilt_light",
            "Tilt light", "The glass catches the light as you tilt the phone.", false, false)
            .help("Like on iOS 26, a glint of light slides along the edge of the glass as you tilt the phone. It "
                    + "uses the motion sensor while the glass is on screen, which costs a little battery. Held at "
                    + "any angle, the glint slowly settles back to the top left.");

    public static final BooleanSetting SWITCH_AFTER_GLIDE = new BooleanSetting("liquid_glass_switch_after_glide",
            "Switch after the glide", "A tapped tab opens once the selection has glided to it, so the "
            + "page switch doesn't stutter the glide.", false, true)
            .help("The app pauses for a moment while it builds the page you tapped. Normally that pause "
                    + "lands right as the selection starts gliding and makes it stutter. With this on, the "
                    + "selection glides over first and the page opens as it arrives, a fraction of a second "
                    + "later. Taps on the selected tab and long presses work as before.")
            .preview(SwitchDemo::new);
    public static final BooleanSetting HAPTICS = new BooleanSetting("liquid_glass_haptics",
            "Haptics", "A tick when the selection glides over a tab.", false, true)
            .help("A light tick each time the selection glides over another tab while you drag it, and a "
                    + "firmer one as you let go. The southstar21 style ticks on every tab the selection "
                    + "glides over, also after a tap or a page swipe, and not as you let go.")
            .preview(TicksDemo::new);

    /**
     * Off, no style blurs anything along the bottom of the screen. On, all but the docked bar do, unless
     * the app itself says no there (see {@link FloatingBar#setEdgeBlur}).
     */
    public static final BooleanSetting FROSTED_EDGE = new BooleanSetting("liquid_glass_frosted_edges",
            "Frosted screen edge", "Blurs the page towards the bottom of the screen, behind the bar.", false, true)
            .help("Like the scroll edge effect on iOS 26: the page blurs and fades as it scrolls under the bar, "
                    + "down to the bottom of the screen. The docked Expressive bar has none, as pages end above it. "
                    + "The blur needs Android 12 or newer; before that the page only fades.")
            .preview((activity, dark) -> new EdgeDemo(activity, dark, BarSettings.FROSTED_EDGE));
    public static final BooleanSetting EDGE_ONLY = new BooleanSetting("glass_look_edge_only",
            "Edge only", "The blur behind the bar shrinks to a thin lip.", false, false)
            .help("The blur is only a thin lip at the very bottom of the screen, and the page stays sharp behind "
                    + "the bar.")
            .preview((activity, dark) -> new EdgeDemo(activity, dark, BarSettings.EDGE_ONLY));

    static {
        FROSTED_EDGE.appliesWhen(BarSettings::floats);
        EDGE_ONLY.shownWhen(FROSTED_EDGE).appliesWhen(BarSettings::floats);
    }

    /** What the bottom of the screen looks like behind the bar, in every style: part of each garage's look. */
    static java.util.List<Setting> edge() {
        return java.util.Arrays.asList(FROSTED_EDGE, EDGE_ONLY);
    }

    /** Whether the live bar is drawn Solid now: chosen, or the glass standing down (see {@link BarApp#glassYields}). */
    static boolean solidNow() {
        return SOLID.get() || BarKit.app().glassYields();
    }

    /** Whether scrolling makes the bar smaller, rather than hiding it, folding it or nothing. */
    public static boolean getsSmaller() {
        return SHRINK_ON_SCROLL.get() && SCROLL_ACTION.get() == SCROLL_SHRINK && !expressiveChosen();
    }

    /**
     * For an app whose place for the bar already stands clear of the navigation area ({@link BarApp#padsBelow}):
     * room on top of that, for a phone that reports less of an inset than its gesture line takes. None to begin
     * with, so no bar moves by itself. Not part of a look: the garages' gaps don't move such a bar.
     */
    public static final IntSetting BOTTOM_LIFT = new IntSetting("bar_bottom_lift", "Bottom gap",
            "Space under the bar.", false, 0, 40, "dp", () -> 0)
            .help("Space between the bar and the navigation buttons or the gesture handle below it, measured the "
                    + "same way for both.")
            .preview(LiftDemo::new);

    /** What the bar does, for the app's menu; how it looks is the garages'. */
    public static java.util.List<Setting> behavior() {
        java.util.List<Setting> shrinking = java.util.Arrays.asList(SHRINK_ON_SCROLL, SCROLL_ACTION.shownWhen(SHRINK_ON_SCROLL),
                BarStyle.SHRUNK_SIZE.shownWhen(SHRINK_ON_SCROLL).appliesWhen(BarSettings::getsSmaller));
        java.util.List<Setting> all = new java.util.ArrayList<>(shrinking);
        all.addAll(BarKit.app().ownShrinking());
        all.addAll(java.util.Arrays.<Setting>asList(SWITCH_AFTER_GLIDE, HAPTICS, FROSTED_EDGE, EDGE_ONLY));
        if (BarKit.app().padsBelow()) all.add(BOTTOM_LIFT);
        all.addAll(BarKit.app().ownBehavior());
        return all;
    }

    /**
     * What shows on the solid bar of the glass one's look, for a page of its own in the app's menu: the
     * Glass garage previews them on glass.
     */
    public static java.util.List<Setting> solidLook() {
        return java.util.Arrays.asList(BarStyle.TINT, BarStyle.RIM, BarStyle.SHADOW, BarStyle.HEIGHT, BarStyle.SIDE_MARGIN,
                BarStyle.BOTTOM_GAP, BarStyle.ROUNDNESS, BarStyle.TAB_INSET, BarStyle.SELECTION_SHADE,
                BarStyle.SELECTION_WIDTH, BarStyle.SELECTION_INSET, FROSTED_EDGE, EDGE_ONLY);
    }

    /** Every setting the kit has, for an app's reset and its search. */
    public static java.util.List<Setting> all() {
        // Some are in more than one garage.
        java.util.Set<Setting> all = new java.util.LinkedHashSet<>();
        all.add(ON);
        all.add(SOLID);
        all.add(EXPRESSIVE);
        all.addAll(behavior());
        all.addAll(BarStyle.lookSettings());
        all.addAll(GarageKind.expressiveSettings());
        return new java.util.ArrayList<>(all);
    }

    /** The keys of all of them, and of the colors picked with the wheel, with the type each is stored as. */
    public static java.util.Map<String, Class<?>> types() {
        java.util.Map<String, Class<?>> types = new java.util.HashMap<>();
        for (Setting setting : all()) {
            types.put(setting.key, setting instanceof BooleanSetting ? Boolean.class : Integer.class);
            if (setting instanceof ChoiceSetting && ((ChoiceSetting) setting).colors != null) {
                types.put(((ChoiceSetting) setting).customKey(), Integer.class);
            }
        }
        return types;
    }
}
