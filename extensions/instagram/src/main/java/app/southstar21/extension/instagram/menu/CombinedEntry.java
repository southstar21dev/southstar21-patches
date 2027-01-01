package app.southstar21.extension.instagram.menu;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import app.southstar21.extension.instagram.InstagramHooks;
import app.southstar21.extension.instagram.compat.Compatibility;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.Settings;
import app.southstar21.extension.shared.settings.BottomSheet;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;

/**
 * One way into the settings of every patch set in this Instagram, off at first. Switched on, with
 * HushGram or Piko in it too, this menu's row on Settings and activity stands for all of them,
 * names them, and asks whose settings to open. HushGram's own row there gives way to it. Piko has
 * none there, only a button on the profile, which stays.
 */
public final class CombinedEntry {
    static final String TITLE = "Combined Patch Settings";
    private static final String OURS = "southstar21 Patches";
    /** The install (its last update time) our row was last on Settings and activity in. */
    private static final String KEY_SEEN = "settings_row_seen";

    public static final BooleanSetting ONE = new BooleanSetting("combined_settings_entry",
            "One entry for all patches", "One row in Instagram's settings opens the settings of every patch set.",
            false, false)
            .help("It takes the place of HushGram's row and this menu's. Tap it and pick whose settings to open. "
                    + "Off, each has its own row again.");
    public static final BooleanSetting NO_BUTTON = new BooleanSetting("hide_profile_button",
            "Hide the profile button", "This menu then opens from Instagram's settings only.", false, false)
            .help("The button stays until this menu's row has been on Instagram's Settings and activity screen once, "
                    + "and comes back after an update until it has been there again, so there's always a way in.")
            .caution("Open Instagram's Settings and activity once to hide it.", () -> !seen());

    private static volatile long build;
    /** HushGram's settings didn't open from here this time Instagram runs: its own row stays. */
    private static boolean hushGramFailed;

    private CombinedEntry() {
    }

    /** The other patch sets in this Instagram whose settings the row opens too. Empty with the switch off. */
    static List<Compatibility.Source> others() {
        List<Compatibility.Source> found = new ArrayList<>();
        if (!ONE.get()) return found;
        for (Compatibility.Source source : Compatibility.Source.values()) if (source.installed()) found.add(source);
        return found;
    }

    /** "HushGram + Piko + southstar21 Patches". */
    static String names(List<Compatibility.Source> others) {
        StringBuilder names = new StringBuilder();
        for (Compatibility.Source source : others) names.append(source.title).append(" + ");
        // One name on one line, if the card is too narrow for all of them.
        return names.append(OURS.replace(' ', '\u00A0')).toString();
    }

    /** Whether the button on the profile is to be left out: only once the row is known to work in this install. */
    static boolean hidesProfileButton() {
        return NO_BUTTON.get() && seen();
    }

    /** The row is on Instagram's screen, so there's a way in without the profile button. */
    static void shown() {
        long now = build();
        SharedPreferences state = Settings.stateOrNull();
        if (state != null && now != 0 && state.getLong(KEY_SEEN, 0) != now) state.edit().putLong(KEY_SEEN, now).apply();
    }

    private static boolean seen() {
        long now = build();
        SharedPreferences state = Settings.stateOrNull();
        return state != null && now != 0 && state.getLong(KEY_SEEN, 0) == now;
    }

    /** When this app was last installed or updated; 0 if Android won't say. */
    private static long build() {
        Context context = Settings.applicationOrNull();
        if (build == 0 && context != null) {
            try {
                build = context.getPackageManager().getPackageInfo(context.getPackageName(), 0).lastUpdateTime;
            } catch (Throwable t) {
                Log.e(InstagramHooks.TAG, "No install time", t);
            }
        }
        return build;
    }

    /** Whether HushGram's own row on that screen makes room for this one. */
    static boolean replacesHushGramRow() {
        return !hushGramFailed && !others().isEmpty();
    }

    /**
     * Shows or hides the row tagged {@code tag}, and the line under it, in the columns around {@code row}.
     * Whichever hook ran first, that row is a direct child of one of them.
     */
    static void showOther(View row, String tag, boolean show) {
        int visibility = show ? View.VISIBLE : View.GONE;
        for (ViewParent up = row.getParent(); up instanceof ViewGroup; up = up.getParent()) {
            ViewGroup column = (ViewGroup) up;
            for (int i = 0; i < column.getChildCount(); i++) {
                if (!tag.equals(column.getChildAt(i).getTag())) continue;
                column.getChildAt(i).setVisibility(visibility);
                View line = column.getChildAt(i + 1);
                // Its divider: a bare view one pixel high.
                if (line != null && line.getClass() == View.class) line.setVisibility(visibility);
                return;
            }
        }
    }

    /**
     * Asks whose settings to open.
     *
     * @param openOurs opens this menu
     * @param refresh  runs when HushGram's settings didn't open, and its own row is to come back
     */
    static void choose(Activity activity, boolean dark, List<Compatibility.Source> others, Runnable openOurs, Runnable refresh) {
        Runnable[] close = new Runnable[1], picked = new Runnable[1];
        LinearLayout sheet = sheet(activity, new Fluid.Palette(dark), others, source -> {
            picked[0] = source == null ? openOurs : () -> {
                if (Compatibility.openSettings(source, activity)) return;
                if (source == Compatibility.Source.HUSHGRAM) hushGramFailed = true;
                refresh.run();
                Toast.makeText(activity, Tr.t(source.settingsHint), Toast.LENGTH_LONG).show();
            };
            close[0].run();
        });
        close[0] = BottomSheet.present(activity, sheet, dark ? 0.45f : 0.3f, dark, false, () -> {
            if (picked[0] != null) picked[0].run();
        });
    }

    /** The sheet that asks: a row for each patch set, this one last. {@code pick} gets the one tapped, null for this one. */
    static LinearLayout sheet(Context context, Fluid.Palette p, List<Compatibility.Source> others,
                              Consumer<Compatibility.Source> pick) {
        LinearLayout sheet = BottomSheet.card(context, p);
        sheet.addView(BottomSheet.title(context, p, Tr.t(TITLE)));
        sheet.addView(BottomSheet.note(context, p, Tr.t("Whose settings do you want to open?")));

        LinearLayout card = new Fluid.RowCard(context, Fluid.dp(context, 4), Fluid.dp(context, 4));
        card.setBackground(Fluid.card(context, p, Fluid.CARD_RADIUS));
        for (Compatibility.Source source : others) {
            Drawable tile = CompatTiles.letter(source.title.substring(0, 1), CompatTiles.colorOf(source.title));
            card.addView(row(context, p, tile, source.title, source.paused() ? Tr.t("Paused") : null, () -> pick.accept(source)));
        }
        card.addView(row(context, p, CompatTiles.mark(), OURS, null, () -> pick.accept(null)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Fluid.dp(context, 16), Fluid.dp(context, 18), Fluid.dp(context, 16), 0);
        sheet.addView(card, lp);
        return sheet;
    }

    private static View row(Context context, Fluid.Palette p, Drawable tile, String title, String sub, Runnable onClick) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Fluid.dp(context, 62));
        row.setPaddingRelative(Fluid.dp(context, 16), Fluid.dp(context, 10), Fluid.dp(context, 20), Fluid.dp(context, 10));
        ImageView icon = new ImageView(context);
        icon.setImageDrawable(tile);
        row.addView(icon, new LinearLayout.LayoutParams(Fluid.dp(context, 34), Fluid.dp(context, 34)));
        LinearLayout words = new LinearLayout(context);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Fluid.text(context, title, 17, p.text, Fluid.REGULAR));
        if (sub != null) {
            TextView line = Fluid.text(context, sub, 14, p.sub, Typeface.DEFAULT);
            line.setPadding(0, Fluid.dp(context, 3), 0, 0);
            words.addView(line);
        }
        LinearLayout.LayoutParams wide = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wide.setMarginStart(Fluid.dp(context, 14));
        row.addView(words, wide);
        row.setBackground(Fluid.pressWash(context, p, false));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
            }
        });
        row.setOnClickListener(v -> onClick.run());
        return row;
    }
}
