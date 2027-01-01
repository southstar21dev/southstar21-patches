package app.southstar21.extension.instagram.menu;

import app.southstar21.extension.instagram.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.instagram.settings.BooleanSetting;

/**
 * The menu's Performance section: switches for older phones, to turn off what costs the most
 * to draw. More will join it.
 */
public final class Performance {
    static final String TITLE = "Performance";
    /** The page headers stay still, and the live bars in them are drawn once instead of every frame. */
    public static final BooleanSetting LIGHTER_MENU = new BooleanSetting("lighter_menu",
            "Lighter settings menu", "For older phones: the page headers stay still, and the bars in them are drawn once "
            + "instead of all the time.", false, false);

    /** The glass bar without its shaders, and without the blur at the edges of the screen (see NavbarStyle). */
    public static final BooleanSetting LIGHTWEIGHT_GLASS = new BooleanSetting("liquid_glass_lightweight",
            "Lightweight glass", "The glass only blurs what's behind it, without bending it at the rim. At the edge of "
            + "the screen the page fades instead of blurring.", false, false)
            .help("The bar stays glass: what's behind it is blurred and tinted, but no longer bent at the rim, and "
                    + "the selection turns into a plain light pill while you press it. At the top and the bottom of "
                    + "the screen the page fades out instead of blurring. Reels' own strip and seek bar, sheets, "
                    + "chats and the header's round buttons keep their glass.")
            .caution("Only Liquid Glass changes with this. Your bar has another style now.", LiquidGlassNavBarPatch::solidChosen)
            .appliesWhen(() -> !LiquidGlassNavBarPatch.solidChosen());

    /** What the page is for, under its name on Home and under its title. */
    static final String LINE = "Optimization for lower-end devices if something feels laggy";

    private Performance() {
    }
}
