package app.southstar21.extension.chrome.bar;

import android.app.Activity;

import app.southstar21.extension.chrome.BuildConfig;
import app.southstar21.extension.shared.bar.BarApp;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.menu.MenuApp;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Chrome, as the bar kit and the settings menu know it. */
public final class ChromeApp extends BarApp {
    public static final ChromeApp INSTANCE = new ChromeApp();
    public static final MenuApp MENU = new MenuApp(INSTANCE, BuildConfig.PATCHES_VERSION) {
        @Override
        public boolean hasOwnBar() {
            return false;
        }
    };

    private ChromeApp() {
    }

    /** About the open tab, the drop on it or the way to it. A bar of buttons has none of them. */
    private static final Set<String> ABOUT_TABS = new HashSet<>(Arrays.asList(
            BarSettings.SWITCH_AFTER_GLIDE.key, BarSettings.HAPTICS.key, BarSettings.GLASS_WHILE_DRAGGING.key,
            BarSettings.GLASSY_PILL.key, BarSettings.EDGE_COLORS.key, BarSettings.SOUTHSTAR21_STYLE.key,
            "liquid_glass_selection_shade", "liquid_glass_selection_width", "liquid_glass_selection_inset",
            "liquid_glass_drop_size"));

    /** No open tab, so none of the bars that are made around one. */
    @Override
    public boolean expressive() {
        return false;
    }

    @Override
    public boolean offers(String settingKey) {
        return !settingKey.startsWith("expressive_") && !ABOUT_TABS.contains(settingKey);
    }

    @Override
    public String name() {
        return "Chrome";
    }

    @Override
    public char codeLetter() {
        return 'C';
    }

    @Override
    public List<BarTab> previewTabs(Activity activity) {
        return Buttons.preview();
    }

    /** Google's blue. */
    @Override
    public int badgeColor(boolean dark) {
        return dark ? 0xFF8AB4F8 : 0xFF1A73E8;
    }

    /** Web pages are light in the dark theme too, most of them. */
    @Override
    public int page(boolean dark) {
        return ChromeBar.pageColor();
    }
}
