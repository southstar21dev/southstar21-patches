package app.southstar21.extension.shared.menu;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.widget.LinearLayout;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.settings.CompatModel;
import app.southstar21.extension.shared.settings.CompatPage;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;

/** An app's overlaps as the Compatibility pages have them, and this menu as the place they're drawn in. */
final class MenuCompat implements CompatPage.Host {
    private final PatchesMenu menu;

    MenuCompat(PatchesMenu menu) {
        this.menu = menu;
    }

    /**
     * The partners the app names, in its order, then any other an overlap belongs to. None when the app has
     * no Compatibility pages.
     */
    static List<CompatModel.Partner> partners(String app, List<Partner> named, List<Overlap> overlaps) {
        List<CompatModel.Partner> out = new ArrayList<>();
        if (overlaps == null) return out;
        Map<String, Partner> all = new LinkedHashMap<>();
        Map<String, List<CompatModel.Entry>> entries = new LinkedHashMap<>();
        for (Partner one : named) {
            all.put(one.name, one);
            entries.put(one.name, new ArrayList<>());
        }
        for (Overlap one : overlaps) {
            String name = partnerOf(one);
            if (!all.containsKey(name)) {
                all.put(name, Partner.of(name));
                entries.put(name, new ArrayList<>());
            }
            entries.get(name).add(entry(name, one));
        }
        for (Partner one : all.values()) {
            List<CompatModel.Entry> own = entries.get(one.name);
            out.add(new CompatModel.Partner(one.name, one.color, own)
                    .installed(one.installed != null ? one.installed.getAsBoolean()
                            : PatchSets.of(app, one.name) == null || PatchSets.installed(app, one.name))
                    .first(named.contains(one) || PatchSets.of(app, one.name) == null)
                    .opens(one.opens));
        }
        return out;
    }

    static String partnerOf(Overlap one) {
        if (one.from != null) return one.from;
        String where = one.where == null ? "" : one.where;
        for (String name : new String[]{Partner.MORPHE, Partner.PIKO, Partner.BINOCULARS, Partner.WAGG}) {
            if (where.startsWith(name)) return name;
        }
        return Partner.OTHER;
    }

    private static CompatModel.Entry entry(String partner, Overlap one) {
        return new CompatModel.Entry("overlap:" + partner + ":" + one.name, one.name, one.ours, one.what)
                .topic(one.topic, one.icon, one.color)
                .at(one.where, one.stateLine)
                .clashing(one.clashing())
                .settled(one.state == Overlap.State.SETTLED)
                .theirs(one.action, one.undo, one.restarts);
    }

    /** The app's partners as they stand now. */
    static List<CompatModel.Partner> now(PatchesMenu menu) {
        List<Overlap> overlaps = menu.app.overlaps(menu.activity);
        return overlaps == null ? new ArrayList<>() : CompatModel.all(menu.app.patchSets(), partners(menu.app.patchSets(), menu.app.partners(), overlaps));
    }

    @Override
    public Activity activity() {
        return menu.activity;
    }

    @Override
    public String app() {
        return menu.app.name();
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

    private SharedPreferences preferences() {
        return menu.app.state(menu.activity);
    }

    @Override
    public Set<String> kept() {
        return new HashSet<>(preferences().getStringSet(CompatModel.KEPT_KEY, new HashSet<>()));
    }

    @Override
    public void store(Set<String> kept) {
        preferences().edit().putStringSet(CompatModel.KEPT_KEY, new HashSet<>(kept)).apply();
    }
}
