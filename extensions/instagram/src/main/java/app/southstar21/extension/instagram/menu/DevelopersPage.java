package app.southstar21.extension.instagram.menu;

import android.app.Activity;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import app.southstar21.extension.instagram.compat.Compatibility;
import app.southstar21.extension.shared.compat.PatchSet;
import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.settings.CompatModel;
import app.southstar21.extension.shared.settings.CompatPage;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;

/**
 * Every developer whose patches these were checked with. HushGram and Piko have Instagram's own page
 * ({@link MenuPages#buildCompatibilityPage}); the others, with nothing to pick, the one every app has.
 */
final class DevelopersPage implements CompatPage.Host {
    private static final String APP = "instagram"; // i18n: skip

    private final SettingsMenu menu;

    private DevelopersPage(SettingsMenu menu) {
        this.menu = menu;
    }

    static List<CompatModel.Partner> partners() {
        List<CompatModel.Partner> named = new ArrayList<>();
        for (Compatibility.Source source : Compatibility.Source.values()) {
            named.add(new CompatModel.Partner(source.title, 0, new ArrayList<>()).installed(source.installed()));
        }
        return CompatModel.all(APP, named);
    }

    static View build(SettingsMenu menu) {
        LinearLayout list = menu.pageList();
        list.addView(menu.bigTitle(CompatPage.DEVELOPERS, null));
        CompatPage.developers(new DevelopersPage(menu), list, partners(), one -> menu.push(() -> page(menu, one), true));
        return menu.page("Patches", CompatPage.DEVELOPERS, list, null);
    }

    /** The page of {@code one}, whichever kind it has. */
    static View page(SettingsMenu menu, CompatModel.Partner one) {
        for (Compatibility.Source source : Compatibility.Source.values()) {
            if (source.title.equals(one.name())) return menu.pageBuilders.buildCompatibilityPage(source);
        }
        LinearLayout list = menu.pageList();
        CompatPage.fill(new DevelopersPage(menu), list, one);
        return menu.page("Patches", one.name(), list, null);
    }

    /** What {@code source}'s page says about who makes it. */
    static void addAbout(SettingsMenu menu, LinearLayout list, Compatibility.Source source) {
        PatchSet set = PatchSets.of(APP, source.title);
        if (set != null) CompatPage.about(new DevelopersPage(menu), list, set);
    }

    @Override
    public Activity activity() {
        return menu.activity;
    }

    @Override
    public String app() {
        return "Instagram"; // i18n: skip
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
        return menu.sectionFooter(Tr.t(text));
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
    public void redraw() {
        menu.replaceTop();
    }

    @Override
    public void closeThen(Runnable then) {
        menu.closeThen(then);
    }

    // Nothing to pick on these pages.

    @Override
    public void restart(String key, String title, boolean needed) {
    }

    @Override
    public Set<String> kept() {
        return Collections.emptySet();
    }

    @Override
    public void store(Set<String> kept) {
    }
}
