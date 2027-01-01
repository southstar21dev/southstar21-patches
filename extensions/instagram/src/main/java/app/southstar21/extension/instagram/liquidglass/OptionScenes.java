package app.southstar21.extension.instagram.liquidglass;

import android.app.Activity;
import android.view.View;

import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.Setting;

/** The options with a drawn scene of their own behind their "?", in place of the bar's stage. */
final class OptionScenes {
    private OptionScenes() {
    }

    /** The scene for {@code setting}, or null if it has none. */
    static View of(Activity activity, Setting setting) {
        if (setting == LiquidGlassNavBarPatch.REELS_SEEK_THICK) return new SeekThickScene(activity);
        if (setting == LiquidGlassNavBarPatch.REELS_SEEK_FLOATING) return new SeekFloatingScene(activity);
        if (setting == LiquidGlassNavBarPatch.HIDE_STATUS_BAR) return new StatusBarStage(activity);
        if (setting == LiquidGlassNavBarPatch.REELS_WHOLE_VIDEO) return new WholeVideoScene(activity);
        if (setting == LiquidGlassNavBarPatch.GLASS_MENUS) return new GlassMenuScene(activity);
        if (setting == LiquidGlassNavBarPatch.HELD_MESSAGE) return new HeldMessageScene(activity);
        if (setting == LiquidGlassNavBarPatch.ON_WIDE || setting == LiquidGlassNavBarPatch.AT_SIDE) {
            return new WideStage(activity, (BooleanSetting) setting);
        }
        return null;
    }
}
