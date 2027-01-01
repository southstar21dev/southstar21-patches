package app.southstar21.extension.shared.menu;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.Performance;
import app.southstar21.extension.shared.bar.Setting;
import app.southstar21.extension.shared.community.Community;
import app.southstar21.extension.shared.community.Reports;
import app.southstar21.extension.shared.settings.CompatModel;
import app.southstar21.extension.shared.settings.CompatPage;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Motion;
import app.southstar21.extension.shared.settings.SpringSwitch;
import app.southstar21.extension.shared.settings.SystemColors;
import app.southstar21.extension.shared.settings.Tr;

/** The menu's pages behind the first one: Navigation bar, Performance, Compatibility and About. */
@SuppressWarnings("deprecation")
final class MenuPages {
    static final String BAR = "Navigation bar", PERFORMANCE = Performance.TITLE, COMPATIBILITY = "Compatibility", ABOUT = "About";
    private static final String REPO = "https://github.com/southstar21dev/southstar21-patches";

    private final PatchesMenu menu;
    private final Activity activity;
    private final float density;

    MenuPages(PatchesMenu menu) {
        this.menu = menu;
        this.activity = menu.activity;
        this.density = menu.density;
    }

    private int dp(float value) {
        return menu.dp(value);
    }

    private Fluid.Palette pal() {
        return menu.pal();
    }

    // region Rows that follow each other

    /** A row on a page now in view, which other settings show, hide or grey out. */
    private static final class Bound {
        final Setting setting;
        final View view;
        boolean shown, applies;

        Bound(Setting setting, View view) {
            this.setting = setting;
            this.view = view;
        }
    }

    private final List<Bound> bound = new ArrayList<>();

    /** The warning under a row on the page now in view. */
    private static final class Warning {
        final Setting setting;
        final View line;
        final TextView words;
        String text;

        Warning(Setting setting, View line, TextView words) {
            this.setting = setting;
            this.line = line;
            this.words = words;
        }
    }

    private final List<Warning> warnings = new ArrayList<>();

    void bindWarning(Setting setting, View line, TextView words) {
        Warning one = new Warning(setting, line, words);
        one.text = menu.app.warning(activity, setting);
        if (one.text != null) words.setText(Tr.t(one.text));
        line.setVisibility(one.text != null ? View.VISIBLE : View.GONE);
        warnings.add(one);
    }

    /** Each page starts with rows of its own: those of the one before are gone, or built again when it's back. */
    void newPage() {
        bound.clear();
        warnings.clear();
    }

    void bind(Setting setting, View view) {
        if (setting.shownWhen == null && setting.appliesWhen == null) return;
        Bound one = new Bound(setting, view);
        one.shown = Values.shown(setting);
        one.applies = Values.applies(setting);
        view.setVisibility(one.shown ? View.VISIBLE : View.GONE);
        view.setAlpha(one.applies ? 1f : 0.4f);
        if (!one.applies) PatchesMenu.setEnabledRecursive(view, false);
        bound.add(one);
    }

    /** {@code setting} was changed on the page: its dot follows, and the rows that depend on it. */
    void changed(Setting setting) {
        menu.refreshDots(setting);
        refresh();
    }

    void refresh() {
        for (Warning one : warnings) {
            String now = menu.app.warning(activity, one.setting);
            if (java.util.Objects.equals(now, one.text)) continue;
            if (now != null) one.words.setText(Tr.t(now));
            if (one.text == null) Motion.expand(one.line);
            else if (now == null) Motion.collapse(one.line);
            one.text = now;
        }
        for (Bound one : bound) {
            boolean shown = Values.shown(one.setting), applies = Values.applies(one.setting);
            if (shown != one.shown) {
                one.shown = shown;
                if (shown) Motion.expand(one.view);
                else Motion.collapse(one.view);
            }
            if (applies != one.applies) {
                one.applies = applies;
                one.view.animate().alpha(applies ? 1f : 0.4f).setDuration(Motion.SHORT).setInterpolator(Motion.EASE).start();
                PatchesMenu.setEnabledRecursive(one.view, applies);
            }
        }
    }

    // endregion

    // region The bar

    /** Navigation bar: its own switch, the garages for how it looks, and what it does. */
    View bar() {
        newPage();
        LinearLayout list = menu.pageList();
        list.addView(menu.bigTitle(BAR, menu.app.hasOwnBar()
                ? Tr.f("A floating bar in place of the one %s has.", menu.app.name())
                : Tr.f("A floating bar at the bottom, with %s's own buttons.", menu.app.name())));

        SpringSwitch toggle = new SpringSwitch(activity, menu.dark, pal().accent);
        toggle.setChecked(BarSettings.ON.get(), false);
        toggle.setContentDescription(Tr.t(BAR));
        View[] does = new View[1];
        toggle.setListener(on -> {
            BarSettings.ON.set(on);
            menu.restart.trackChange(BarSettings.ON, !on, on);
            if (does[0] != null) fade(does[0], on);
            refresh();
        });
        LinearLayout master = Fluid.onBar(activity, pal(), toggle);
        master.setTag("setting:" + BarSettings.ON.key);
        LinearLayout.LayoutParams masterLp = PatchesMenu.matchWrap();
        masterLp.topMargin = dp(8);
        list.addView(menu.rows.withWarning(BarSettings.ON, master), masterLp);
        list.addView(menu.footnote(menu.app.hasOwnBar()
                ? Tr.f("Off, %s's own bar is back after a restart.", menu.app.name())
                : Tr.t("Off, it's gone after a restart.")));

        addGarages(list);

        List<Setting> settings = menu.home.shown(BarSettings.behavior());
        if (!settings.isEmpty()) {
            list.addView(menu.sectionHeader("What it does"));
            does[0] = menu.rows.card(settings);
            if (!BarSettings.ON.get()) {
                does[0].setAlpha(0.4f);
                PatchesMenu.setEnabledRecursive(does[0], false);
            }
            list.addView(does[0]);
            list.addView(reset(BAR, settings));
        }
        return menu.page(null, BAR, list);
    }

    /** The picked style's garage as a card with the bar on it, the other looks' as rows: shared codes say to look here. */
    private void addGarages(LinearLayout list) {
        int style = BarMenu.style();
        list.addView(menu.sectionHeader("How it looks"));
        list.addView(Garages.card(activity, style, menu.home::afterGarage));
        LinearLayout others = menu.cardView();
        for (int other : new int[]{BarMenu.GLASS, BarMenu.EXPRESSIVE}) {
            if (other == style || !BarMenu.has(other)) continue;
            if (others.getChildCount() > 0) others.addView(menu.home.divider());
            others.addView(menu.home.garageRow(other, () -> null));
        }
        if (others.getChildCount() == 0) return;
        LinearLayout.LayoutParams lp = PatchesMenu.matchWrap();
        lp.topMargin = dp(12);
        list.addView(others, lp);
    }

    private void fade(View view, boolean on) {
        view.animate().alpha(on ? 1f : 0.4f).setDuration(Motion.SHORT).setInterpolator(Motion.EASE).start();
        PatchesMenu.setEnabledRecursive(view, on);
        // Those greyed out for a reason of their own stay so.
        if (on) for (Bound one : bound) if (!one.applies) PatchesMenu.setEnabledRecursive(one.view, false);
    }

    /** Performance: switches for older phones, to turn off what costs the most to draw. */
    View performance() {
        newPage();
        LinearLayout list = menu.pageList();
        list.addView(menu.bigTitle(PERFORMANCE, Performance.LINE));
        String[] headings = {"Menu", BAR};
        List<Setting> all = Performance.settings();
        for (int i = 0; i < all.size(); i++) {
            List<Setting> one = menu.home.shown(java.util.Collections.singletonList(all.get(i)));
            if (one.isEmpty()) continue;
            list.addView(menu.sectionHeader(headings[i]));
            list.addView(menu.rows.card(one));
        }
        list.addView(reset(PERFORMANCE, menu.home.shown(all)));
        return menu.page(null, PERFORMANCE, list);
    }

    /** The way back to the defaults, under a page's settings. */
    private View reset(String title, List<Setting> settings) {
        TextView button = menu.pillButton("Reset to defaults", false,
                () -> menu.undo.resetWithUndo(Tr.t(title), settings));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(52));
        lp.topMargin = dp(20);
        button.setLayoutParams(lp);
        return button;
    }

    // endregion

    // region Compatibility

    static int tone(boolean clear, boolean dark) {
        return clear ? dark ? SystemColors.GREEN : SystemColors.GREEN_LIGHT
                : dark ? SystemColors.ORANGE : SystemColors.ORANGE_LIGHT;
    }

    /** The Compatibility page of the partner {@code name}. */
    View compatibility(String name) {
        newPage();
        LinearLayout list = menu.pageList();
        for (CompatModel.Partner partner : MenuCompat.now(menu)) {
            if (partner.name().equals(name)) CompatPage.fill(new MenuCompat(menu), list, partner);
        }
        return menu.page("Patches", name, list);
    }

    /** Every developer whose patches these were checked with, in this app or not. */
    View developers() {
        newPage();
        LinearLayout list = menu.pageList();
        list.addView(menu.bigTitle(CompatPage.DEVELOPERS, null));
        CompatPage.developers(new MenuCompat(menu), list, MenuCompat.now(menu),
                one -> menu.push(() -> compatibility(one.name()), true));
        return menu.page("Patches", CompatPage.DEVELOPERS, list);
    }

    // endregion

    // region About

    /** About: which patches in which app, and where they come from. */
    View about() {
        newPage();
        Fluid.Palette p = pal();
        LinearLayout list = menu.pageList();
        Drawable icon = menu.app.icon(activity);
        if (icon != null) {
            ImageView picture = new ImageView(activity);
            picture.setImageDrawable(icon);
            picture.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(72), dp(72));
            lp.gravity = Gravity.CENTER_HORIZONTAL;
            lp.topMargin = dp(16);
            list.addView(picture, lp);
        }
        TextView name = Fluid.text(activity, Tr.f("southstar21 Patches for %s", menu.app.name()), 22, p.text, Fluid.BOLD);
        name.setTag("bar_anchor");
        name.setGravity(Gravity.CENTER);
        name.setPadding(dp(12), dp(14), dp(12), 0);
        list.addView(name, PatchesMenu.matchWrap());
        TextView version = Fluid.text(activity, versions(), 14, p.sub, Typeface.DEFAULT);
        version.setGravity(Gravity.CENTER);
        version.setLineSpacing(0, 1.2f);
        version.setPadding(dp(12), dp(6), dp(12), 0);
        list.addView(version, PatchesMenu.matchWrap());

        list.addView(menu.sectionHeader(null));
        LinearLayout card = menu.cardView();
        card.addView(menu.home.row("code", "Source code", "On GitHub, free and open source", null, p.text, () -> browse(REPO)));
        card.addView(menu.home.divider());
        Reports reports = menu.reports();
        card.addView(menu.home.row("send", MenuHome.BUG,
                reports != null ? "No account needed. You can follow it here once it's on GitHub." : "Opens a form on GitHub",
                null, p.text, reports != null ? reports::open : () -> Community.openNewIssue(activity)));
        if (reports == null) {
            card.addView(menu.home.divider());
            card.addView(menu.home.row("light", MenuHome.SUGGEST, "Opens a form on GitHub", null, p.text,
                    () -> Community.openNewSuggestion(activity)));
        }
        card.addView(menu.home.divider());
        card.addView(menu.home.row("copy", "Copy the versions", "To paste in a bug report", null, p.text, this::copyVersions));
        card.addView(menu.home.divider());
        card.addView(menu.home.row("cup", "Support the patches", "Free for everyone. Say thanks with a coffee on Ko-fi.",
                null, p.text, () -> browse(Community.KOFI)));
        list.addView(card);

        list.addView(menu.footnote(Tr.f(reports != null
                ? "Not made by %1$s, nor connected to it. Your settings stay on this phone, except what you share in "
                + "Community or send in a bug report."
                : "Not made by %1$s, nor connected to it. Your settings stay on this phone.", menu.app.name())));
        return menu.page(null, ABOUT, list);
    }

    /** The patches', the app's and Android's versions, a line each. */
    private String versions() {
        String app = "";
        try {
            PackageInfo info = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            app = info.versionName;
        } catch (Exception ignored) {
            // Without it.
        }
        return Tr.f("Patches %s", menu.app.version) + "\n" + menu.app.name() + " " + app + "\nAndroid " + Build.VERSION.RELEASE;
    }

    private void copyVersions() {
        ClipboardManager clipboard = (ClipboardManager) activity.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("southstar21 Patches", versions() + "\n" + Build.MANUFACTURER + " " + Build.MODEL)); // i18n: skip
        // Android 13 and newer say so themselves.
        if (Build.VERSION.SDK_INT < 33) Toast.makeText(activity, Tr.t("Copied"), Toast.LENGTH_SHORT).show();
    }

    private void browse(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (RuntimeException e) {
            Toast.makeText(activity, Tr.t("There's no browser to open it in."), Toast.LENGTH_SHORT).show();
        }
    }

    // endregion
}
