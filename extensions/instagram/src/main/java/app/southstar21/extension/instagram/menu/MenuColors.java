package app.southstar21.extension.instagram.menu;

import android.content.Context;

import java.util.function.BooleanSupplier;

import app.southstar21.extension.instagram.liquidglass.ExpressiveColors;
import app.southstar21.extension.instagram.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.instagram.look.LookPatch;
import app.southstar21.extension.instagram.look.LookSettings;
import app.southstar21.extension.shared.settings.Fluid;

/** The color and the kind of controls the menu has, for everything drawn like it: also a sheet over the feed. */
public final class MenuColors {
    private MenuColors() {
    }

    /** Read again each time something opens, since the bar and Look can have changed. */
    public static void apply(Context context, boolean night) {
        // The menu's switches and sliders follow the bar: glass with the Liquid Glass bar, Material
        // with an Expressive one, solid with the solid one (or without the bar's patch).
        Fluid.setControlStyle(() -> LiquidGlassNavBarPatch.isIncluded() && !LiquidGlassNavBarPatch.solidChosen());
        // And their color is the user's: Look's accent while Look is on, else an Expressive bar's,
        // else the menu's blue.
        Context app = context.getApplicationContext();
        BooleanSupplier look = () -> LookPatch.isIncluded() && LookPatch.SETTINGS.enabled.get();
        Fluid.setAccentSource(() -> look.getAsBoolean() ? LookSettings.read(app).accent : ExpressiveColors.menuAccent(app, night));
        ExpressiveColors.forgetControls();
        Fluid.setMaterialControls(theme -> ExpressiveColors.controls(app, theme, look.getAsBoolean()));
    }
}
