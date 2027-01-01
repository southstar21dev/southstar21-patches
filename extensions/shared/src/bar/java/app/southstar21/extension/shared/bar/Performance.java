package app.southstar21.extension.shared.bar;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The menu's Performance page: switches for older phones, to turn off what costs the most to draw. All off
 * to begin with, and none of them part of a look: themes and codes leave them alone.
 */
public final class Performance {
    public static final String TITLE = "Performance";
    /** What the page is for, under its name on the first page and under its title. */
    public static final String LINE = "Optimization for lower-end devices if something feels laggy";

    /** Community's header and the {@link OptionDemo}s stand still: drawn once instead of moving. */
    public static final BooleanSetting LIGHTER_MENU = new BooleanSetting("lighter_menu", "Lighter settings menu",
            "For older phones: the picture on the Community page and the previews behind the question marks stay "
                    + "still instead of moving.", false, false)
            .preview(LighterMenuDemo::new);

    /** The glass bar without its shaders, and without the blur at the edges of the screen (see {@link BarStyle#lightweight}). */
    public static final BooleanSetting LIGHTWEIGHT_GLASS = new BooleanSetting("liquid_glass_lightweight",
            "Lightweight glass", "The glass only blurs what's behind it, without bending it at the rim. At the edge of "
                    + "the screen the page fades instead of blurring.", false, false)
            .preview(LightweightDemo::new)
            .caution("Only Liquid Glass changes with this. Your bar has another style now.", BarSettings::solidNow);

    private Performance() {
    }

    /** Both, in their order on the page. */
    public static List<Setting> settings() {
        return Arrays.asList(LIGHTER_MENU, LIGHTWEIGHT_GLASS);
    }

    /** {@link BarSettings#types()} with these too, for an export of everything in the menu. */
    public static Map<String, Class<?>> types() {
        Map<String, Class<?>> types = new HashMap<>(BarSettings.types());
        for (Setting setting : settings()) types.put(setting.key, Boolean.class);
        return types;
    }
}
