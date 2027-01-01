package app.southstar21.extension.instagram.menu;

import java.util.Arrays;
import java.util.List;

import app.southstar21.extension.instagram.Crashes;
import app.southstar21.extension.instagram.settings.PatchSettings;
import app.southstar21.extension.instagram.settings.Setting;

/** The menu's own switches, which are no patch's: search finds them and Reset all settings puts them back too. */
final class OwnSettings {
    private OwnSettings() {
    }

    static List<Setting> all() {
        return Arrays.asList(Performance.LIGHTER_MENU, WhatsNew.SHOW, CombinedEntry.ONE, CombinedEntry.NO_BUTTON,
                Crashes.OFFER);
    }

    /** What Reset all settings does: {@code patches} and the menu's own go back to their defaults. */
    static void resetAll(List<PatchSettings> patches) {
        for (PatchSettings patch : patches) patch.reset();
        for (Setting setting : all()) setting.reset();
    }
}
