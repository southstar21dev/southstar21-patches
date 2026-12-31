package app.southstar21.extension.youtubemusic.liquidglass;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;

import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.shared.bar.ExpressiveColors;
import app.southstar21.extension.shared.bar.GarageSource;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * The navigation bar's three styles for the settings menu: which one is chosen, and the looks of the two that
 * are the shared kit's. An app without a choice, a new one or one from before there was any, has Liquid Glass.
 */
public final class BarStyles {
    private BarStyles() {
    }

    /** Where the choice and the looks of those two are, apart from this app's other settings. */
    public static SharedPreferences preferences(Context context) {
        GlassGarage.init(context);
        return GlassGarage.app().settings(context.getApplicationContext());
    }

    /** {@link BarMenu#SOLID}, {@link BarMenu#GLASS} or {@link BarMenu#EXPRESSIVE}. */
    public static int style() {
        Context context = Settings.context();
        if (context != null) GlassGarage.init(context);
        return BarMenu.style();
    }

    /** The bar and the mini player follow by themselves. */
    public static void pick(int style) {
        if (style() != style) BarMenu.pick(style);
    }

    /** Whether the bar and what goes with it is Liquid Glass. */
    public static boolean glass() {
        return style() == BarMenu.GLASS;
    }

    /**
     * What the garage of the solid or the Expressive bar ({@code style}) has stored that isn't its default,
     * empty for an untouched one: one value, so a reset and its Undo cover it.
     */
    public static Map<String, Integer> look(int style) {
        GarageSource garage = garage(style);
        Map<String, Integer> defaults = garage.defaults(), changed = new HashMap<>();
        for (Map.Entry<String, Integer> e : garage.stored().entrySet()) {
            // The Custom color has none: it's no part of a look, and a reset leaves it.
            Integer standard = defaults.get(e.getKey());
            if (standard != null && !standard.equals(e.getValue())) changed.put(e.getKey(), e.getValue());
        }
        return changed;
    }

    public static void restore(int style, Map<String, Integer> changed) {
        GarageSource garage = garage(style);
        Map<String, Integer> look = new HashMap<>(garage.defaults());
        look.putAll(changed);
        garage.store(look);
    }

    private static GarageSource garage(int style) {
        style();
        return BarMenu.garage(style);
    }

    /** The name of that look, a ready-made or saved one's. */
    public static String lookName(int style) {
        return BarMenu.lookName(garage(style));
    }

    /** The three styles side by side, the glass one as this app draws it. */
    public static View choice(Activity activity, Runnable picked) {
        return BarMenu.choice(activity, GlassGarage.of(activity), picked);
    }

    /** The bar as it is, which the chosen style's garage grows out of. */
    public static View card(Activity activity, Runnable refresh) {
        View card = BarMenu.garageCard(activity, glass() ? GlassGarage.of(activity) : garage(style()), refresh);
        // It sits in the page's own card.
        card.setBackground(null);
        return card;
    }

    /** The menu's switches, sliders and accent follow the style, as the bar does. */
    public static void dressMenu(Context context) {
        Context kept = context.getApplicationContext();
        GlassGarage.init(kept);
        Fluid.setControlStyle(BarStyles::glass);
        Fluid.setMaterialControls(theme -> BarMenu.style() == BarMenu.EXPRESSIVE
                ? ExpressiveColors.controls(kept, theme, false) : null);
        Fluid.setAccentSource(() -> ExpressiveColors.menuAccent(kept, true));
        ExpressiveColors.forgetControls();
    }
}
