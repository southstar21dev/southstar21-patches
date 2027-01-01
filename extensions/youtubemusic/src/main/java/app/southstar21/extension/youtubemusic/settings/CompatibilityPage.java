package app.southstar21.extension.youtubemusic.settings;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.settings.CompatModel;
import app.southstar21.extension.shared.settings.CompatPage;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.compat.Compatibility;
import app.southstar21.extension.youtubemusic.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.youtubemusic.player.PlayerFade;

/**
 * The Compatibility page of Morphe Patches, drawn as every app's: what clashes now with a choice of
 * whose setting to keep, then every known clash, on or not.
 */
final class CompatibilityPage {
    static final String TITLE = "Compatibility";
    private static final String MORPHE = "Morphe"; // i18n: skip
    /** Which of {@link PatchSets} are for YouTube Music. */
    private static final String APP = "music"; // i18n: skip
    private static final int MORPHE_BLUE = 0xFF2F80ED;

    /** The fades before keeping Morphe's crossfade turned them off. */
    private static int fadeIn, fadeOut;

    private CompatibilityPage() {
    }

    /** Morphe Patches as they stand now. */
    static CompatModel.Partner partner() {
        List<CompatModel.Entry> entries = new ArrayList<>();
        for (Compatibility.Clash clash : Compatibility.all()) entries.add(entry(clash));
        return new CompatModel.Partner(MORPHE, MORPHE_BLUE, entries)
                .installed(Compatibility.morpheInstalled())
                .opens(Compatibility::openMorphe);
    }

    /** Morphe, then everyone else whose patches these were checked with. */
    static List<CompatModel.Partner> partners() {
        List<CompatModel.Partner> named = new ArrayList<>();
        named.add(partner());
        String redesign = "M3-Redesign"; // i18n: skip
        boolean there = PatchSets.installed(APP, redesign);
        // Off by default there, and nothing tells whether it's on: said to be in the way as long as it may be.
        named.add(new CompatModel.Partner(redesign, 0, Collections.singletonList(
                new CompatModel.Entry("m3:addon", "M3 Redesign addon", "Navigation bar", // i18n: skip
                        "Both restyle the navigation bar, the mini player and the player. Use only one of the two.")
                        .topic("Tab bar", "tabs", 0).at(redesign, null)
                        .clashing(there && LiquidGlassNavBarPatch.isIncluded()).both(Tr.t("Both stay on"))))
                .installed(there).first(false));
        return CompatModel.all(APP, named);
    }

    static Set<String> kept() {
        return Settings.storedSet(CompatModel.KEPT_KEY);
    }

    private static CompatModel.Entry entry(Compatibility.Clash clash) {
        boolean on = clash.active();
        String state;
        if (on) state = "On, clashing now";
        else if (!clash.oursInBuild()) state = Tr.f("%s isn't in this build", Tr.t(clash.ours));
        else if (!clash.theirsInBuild()) state = "Morphe Patches' patch for it isn't in this build";
        else if (clash.theirsOn()) state = "On, not clashing right now";
        else state = "Off";
        CompatModel.Entry entry = new CompatModel.Entry(key(clash), clash.setting, clash.ours, clash.problem)
                .at(clash.path(), state)
                .clashing(on)
                .settled(!on && clash.theirsOn())
                .theirs(() -> Compatibility.turnOff(clash), () -> Compatibility.turnOn(clash), clash.restart);
        switch (clash.id()) {
            case "glass_navigation_bar":
                entry.topic("Tab bar", "tabs", 0);
                break;
            case "hide_navigation_bar":
                entry.topic(null, "hide", 0);
                break;
            case "glass_miniplayer":
                // Nothing of ours to switch off: both are drawn.
                entry.topic("Glass", "frost", 0).both(Tr.t("Both stay on"));
                break;
            case "crossfade":
                // The fades don't stand down by themselves.
                entry.topic(null, "play", 0).ours(CompatibilityPage::fadesOff, CompatibilityPage::fadesBack,
                        Tr.f("Your %s turns off", Tr.path(clash.ours)));
                break;
            default:
                break;
        }
        return entry;
    }

    private static String key(Compatibility.Clash clash) {
        return "morphe:" + clash.setting;
    }

    private static void fadesOff() {
        fadeIn = Settings.fadeIn();
        fadeOut = Settings.fadeOut();
        Settings.FADE_IN.set(0);
        Settings.FADE_OUT.set(0);
        PlayerFade.refresh();
    }

    private static void fadesBack() {
        Settings.FADE_IN.set(fadeIn);
        Settings.FADE_OUT.set(fadeOut);
        PlayerFade.refresh();
    }

    static View build(SettingsMenu menu) {
        // A setting turned back on in Morphe Patches' own screen needs no restart for us any more.
        for (Compatibility.Clash clash : Compatibility.all()) {
            if (clash.theirsOn()) menu.restart.forgetRestartNeeded(key(clash));
        }
        return build(menu, MORPHE);
    }

    /** The page of {@code name}'s patches. */
    static View build(SettingsMenu menu, String name) {
        LinearLayout list = menu.pageList();
        for (CompatModel.Partner one : partners()) {
            if (one.name().equals(name)) CompatPage.fill(new Host(menu), list, one);
        }
        return menu.page("Patches", name, list);
    }

    /** Every developer whose patches these were checked with. */
    static View developers(SettingsMenu menu) {
        LinearLayout list = menu.pageList();
        list.addView(menu.bigTitle(CompatPage.DEVELOPERS, null));
        CompatPage.developers(new Host(menu), list, partners(),
                one -> menu.push(() -> one.name().equals(MORPHE) ? build(menu) : build(menu, one.name()), true));
        return menu.page("Patches", CompatPage.DEVELOPERS, list);
    }

    private static final class Host implements CompatPage.Host {
        private final SettingsMenu menu;

        Host(SettingsMenu menu) {
            this.menu = menu;
        }

        @Override
        public Activity activity() {
            return menu.activity();
        }

        @Override
        public String app() {
            return "YouTube Music"; // i18n: skip
        }

        @Override
        public Fluid.Palette pal() {
            return menu.pal();
        }

        @Override
        public boolean dark() {
            return menu.dark;
        }

        @Override
        public LinearLayout card() {
            return menu.cardView();
        }

        @Override
        public View sectionHeader(String title) {
            return menu.sectionHeader(title);
        }

        @Override
        public View footnote(String text) {
            return menu.footnote(Tr.t(text));
        }

        @Override
        public View divider(int leftDp) {
            return menu.dividerView(leftDp);
        }

        @Override
        public Drawable ripple() {
            return menu.ripple();
        }

        @Override
        public void restart(String key, String title, boolean needed) {
            if (needed) menu.restart.markRestartNeeded(key, title);
            else menu.restart.forgetRestartNeeded(key);
        }

        @Override
        public void redraw() {
            menu.replaceTop();
        }

        @Override
        public void closeThen(Runnable then) {
            menu.closeThen(then);
        }

        @Override
        public Set<String> kept() {
            return CompatibilityPage.kept();
        }

        @Override
        public void store(Set<String> kept) {
            Settings.storeSet(CompatModel.KEPT_KEY, kept);
        }
    }
}
