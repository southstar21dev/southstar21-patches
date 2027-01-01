package app.southstar21.extension.shared.settings;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import app.southstar21.extension.shared.compat.PatchSet;

/**
 * One patch set's Compatibility page, laid out as Instagram's: a header linking its tile to ours, the
 * overlaps with a choice of whose setting to keep, every known conflict, and its settings. Every app
 * whose menu isn't Instagram's draws it from here, so they stay alike.
 */
public final class CompatPage {
    /** The page of all developers, and its row. */
    public static final String DEVELOPERS = "All patch developers";

    /** What the page needs from the menu it is in. */
    public interface Host {
        Activity activity();

        /** The app these patches are in, by name. */
        String app();

        Fluid.Palette pal();

        boolean dark();

        LinearLayout card();

        View sectionHeader(String title);

        View footnote(String text);

        View divider(int leftDp);

        /** A row's pressed highlight. */
        Drawable ripple();

        /** A change to another set's setting waits for a restart, or with {@code needed} off, was taken back. */
        void restart(String key, String title, boolean needed);

        /** Builds the page on top again. */
        void redraw();

        void closeThen(Runnable then);

        /** The picks to keep theirs, as stored. A copy: change it, then {@link #store}. */
        Set<String> kept();

        void store(Set<String> kept);
    }

    private static final int GREEN = SystemColors.GREEN, ORANGE = SystemColors.ORANGE;

    private final Host host;
    private final Activity activity;
    private final float density;
    private final CompatModel.Partner partner;
    private final Fluid.Palette p;

    private CompatPage(Host host, CompatModel.Partner partner) {
        this.host = host;
        this.activity = host.activity();
        this.density = activity.getResources().getDisplayMetrics().density;
        this.partner = partner;
        this.p = host.pal();
    }

    private int dp(float value) {
        return Math.round(value * density);
    }

    /** The partner's row on the first page: its letter tile, faded while it isn't in the app. */
    public static Drawable tile(CompatModel.Partner partner) {
        Drawable tile = CompatTiles.letter(partner.name.substring(0, 1), partner.color);
        if (!partner.installed) tile.setAlpha(115);
        return tile;
    }

    /** Adds the page for {@code partner} to {@code list}. */
    public static void fill(Host host, LinearLayout list, CompatModel.Partner partner) {
        new CompatPage(host, partner).fill(list);
    }

    private void fill(LinearLayout list) {
        String name = partner.name;
        boolean installed = partner.installed;
        List<CompatModel.Entry> overlaps = CompatModel.overlaps(partner);

        // The header: their tile linked to ours, over a soft light of both colors.
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(0, dp(12), 0, dp(10));
        header.setBackground(CompatTiles.glow(partner.color, p.accent, host.dark()));
        header.setClipChildren(false);
        header.setClipToPadding(false);
        LinearLayout pair = new LinearLayout(activity);
        pair.setGravity(Gravity.CENTER);
        pair.setClipChildren(false);
        ImageView theirs = new ImageView(activity);
        theirs.setImageDrawable(CompatTiles.letter(name.substring(0, 1), partner.color));
        pair.addView(theirs, new LinearLayout.LayoutParams(dp(68), dp(68)));
        ImageView link = new ImageView(activity);
        link.setImageDrawable(CompatTiles.glyph("link", p.sub, density, 14, 2.4f));
        link.setScaleType(ImageView.ScaleType.CENTER);
        GradientDrawable linkBg = new GradientDrawable();
        linkBg.setShape(GradientDrawable.OVAL);
        linkBg.setColor(p.card);
        linkBg.setStroke(dp(2), p.bg);
        link.setBackground(linkBg);
        link.setElevation(dp(8));
        LinearLayout.LayoutParams linkLp = new LinearLayout.LayoutParams(dp(30), dp(30));
        linkLp.setMarginStart(-dp(8));
        linkLp.setMarginEnd(-dp(8));
        pair.addView(link, linkLp);
        ImageView ours = new ImageView(activity);
        ours.setImageDrawable(CompatTiles.mark());
        pair.addView(ours, new LinearLayout.LayoutParams(dp(68), dp(68)));
        pair.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        header.addView(pair);
        TextView title = Fluid.text(activity, name, 28, p.text, Fluid.SEMIBOLD);
        title.setLetterSpacing(-0.02f);
        title.setTag("bar_anchor");
        title.setGravity(Gravity.CENTER);
        title.setPadding(0, dp(16), 0, 0);
        header.addView(title);
        TextView status = Fluid.text(activity, "", 12, p.text, Fluid.BOLD);
        status.setPadding(dp(9), dp(4), dp(9), dp(4));
        LinearLayout.LayoutParams statusLp = wrap();
        statusLp.topMargin = dp(10);
        header.addView(status, statusLp);
        Runnable updateStatus = () -> {
            CompatModel.Status now = CompatModel.status(partner, host.kept());
            int color = now.tone == CompatModel.Tone.FINE ? GREEN
                    : now.tone == CompatModel.Tone.WAITING ? ORANGE : p.sub;
            status.setText(now.words);
            status.setTextColor(host.dark() ? lighten(color) : darken(color));
            status.setBackground(Fluid.pill((color & 0x00FFFFFF) | (host.dark() ? 0x33000000 : 0x1F000000)));
        };
        updateStatus.run();
        list.addView(header);

        if (!overlaps.isEmpty()) {
            list.addView(host.sectionHeader("Overlaps"));
            LinearLayout card = host.card();
            for (int i = 0; i < overlaps.size(); i++) {
                if (i > 0) card.addView(host.divider(20));
                card.addView(overlapRow(overlaps.get(i), updateStatus));
            }
            card.addView(host.divider(20));
            TextView all = Fluid.text(activity, "Keep southstar21 for all", 16, p.accentInk, Fluid.BOLD);
            all.setGravity(Gravity.CENTER);
            all.setMinHeight(dp(54));
            all.setBackground(host.ripple());
            all.setOnClickListener(v -> keepAll(overlaps));
            card.addView(all, matchWrap());
            list.addView(card);
            list.addView(host.footnote("Nothing changes until you pick."));
        } else if (partner.set != null && partner.set.apart == null && partner.entries.isEmpty()) {
            list.addView(host.sectionHeader(null));
            LinearLayout card = host.card();
            // Only patched with both: the row says no more than that.
            card.addView(partner.set.used
                    ? fineRow("Works together", Tr.t("Both patch together without a problem, with every patch of theirs on."))
                    : fineRow("Patches together", Tr.t("Nothing more fails with both than with theirs alone.")));
            list.addView(card);
        } else if (installed) {
            list.addView(host.sectionHeader(null));
            LinearLayout card = host.card();
            card.addView(nothingRow());
            list.addView(card);
        }

        // Always listed, installed or not: what to expect before combining the two.
        if (!partner.entries.isEmpty()) known(list);
        if (partner.set != null) about(host, list, partner.set);

        if (installed && partner.open != null) {
            list.addView(host.sectionHeader(null));
            TextView open = Fluid.text(activity, Tr.f("Open %s settings", name), 17, p.text, Fluid.REGULAR);
            open.setGravity(Gravity.CENTER);
            open.setMinHeight(dp(54));
            open.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null,
                    CompatTiles.glyph("external", p.sub, density, 16, 2.2f), null);
            open.setCompoundDrawablePadding(dp(8));
            open.setPadding(dp(20), 0, dp(20), 0);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(p.card);
            shape.setCornerRadius(dp(27));
            shape.setStroke(Math.max(1, dp(1)), p.rim);
            open.setBackground(shape);
            Fluid.press(open, 0.97f, 0.97f);
            open.setOnClickListener(v -> host.closeThen(() -> {
                if (!partner.open.test(activity)) {
                    Toast.makeText(activity, Tr.f("Its settings open from %s's own settings.", name), Toast.LENGTH_LONG).show();
                }
            }));
            LinearLayout.LayoutParams openLp = wrap();
            openLp.gravity = Gravity.CENTER_HORIZONTAL;
            list.addView(open, openLp);
        }
    }

    private static LinearLayout.LayoutParams wrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }

    private static int lighten(int color) {
        return Color.rgb(Color.red(color) + (255 - Color.red(color)) * 35 / 100,
                Color.green(color) + (255 - Color.green(color)) * 35 / 100,
                Color.blue(color) + (255 - Color.blue(color)) * 35 / 100);
    }

    private static int darken(int color) {
        return Color.rgb(Color.red(color) * 70 / 100, Color.green(color) * 70 / 100, Color.blue(color) * 70 / 100);
    }

    private void keepAll(List<CompatModel.Entry> overlaps) {
        Set<String> kept = host.kept();
        List<String> skipped = new ArrayList<>();
        for (CompatModel.Entry entry : overlaps) {
            if (!pick(entry, CompatModel.Side.OURS, kept).done) skipped.add(entry.theirs);
        }
        if (!skipped.isEmpty()) {
            // Their side of these can't be switched from here: say which, and where to look.
            Toast.makeText(activity, Tr.f(skipped.size() == 1
                    ? "%s stays: it can't be turned off from here. Tap southstar21 on its row to see how."
                    : "%s stay: it can't be turned off from here. Tap southstar21 on its row to see how.",
                    Tr.list(skipped)), Toast.LENGTH_LONG).show();
        }
        host.redraw();
    }

    private CompatModel.Result pick(CompatModel.Entry entry, CompatModel.Side side, Set<String> kept) {
        CompatModel.Result result = CompatModel.keep(partner, entry, side, kept);
        if (!result.done) return result;
        host.store(kept);
        if (result.restartNeeded) host.restart(entry.key, entry.theirs, true);
        if (result.restartDropped) host.restart(entry.key, entry.theirs, false);
        return result;
    }

    /**
     * An overlap that's on: its tile and topic, a line saying what the pick does, and a switch
     * between theirs and ours with nothing picked until it's tapped.
     */
    private View overlapRow(CompatModel.Entry entry, Runnable onPicked) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(16), dp(14), dp(16), dp(14));
        row.setTag("setting:" + entry.key);

        LinearLayout top = new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView tile = new ImageView(activity);
        tile.setImageDrawable(CompatTiles.topic(entry.icon, entry.color, density));
        top.addView(tile, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(entry.topic.equals(entry.theirs) ? theirs(entry) : Fluid.text(activity, entry.topic, 17, p.text, Fluid.REGULAR));
        TextView line = Fluid.text(activity, "", 14, p.sub, Typeface.DEFAULT);
        line.setPadding(0, dp(3), 0, 0);
        words.addView(line);
        LinearLayout.LayoutParams wordsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wordsLp.setMarginStart(dp(12));
        top.addView(words, wordsLp);
        row.addView(top);

        CompatModel.Side side = CompatModel.side(partner, entry, host.kept());
        Fluid.Segmented keep = new Fluid.Segmented(activity, p, new String[]{partner.name, "southstar21"},
                side == CompatModel.Side.THEIRS ? 0 : side == CompatModel.Side.OURS ? 1 : -1, 42, 14);
        keep.accent();
        keep.setContentDescription(Tr.f("Keep %1$s's %2$s or your %3$s", partner.name, entry.theirs, Tr.path(entry.ours)));
        Runnable describe = () -> {
            CompatModel.Side now = CompatModel.side(partner, entry, host.kept());
            line.setTextColor(now == CompatModel.Side.NONE ? p.sub : p.accentInk);
            if (now == CompatModel.Side.OURS) {
                line.setText(Tr.f("%1$s's %2$s turns off", partner.name, entry.theirs));
            } else if (now == CompatModel.Side.THEIRS) {
                line.setText(entry.keepTheirs != null ? entry.keepTheirs : Tr.f("Your %s pauses", Tr.path(entry.ours)));
            } else {
                line.setText(Tr.f("%1$s and %2$s", entry.theirs, Tr.path(entry.ours)));
            }
        };
        describe.run();
        keep.setListener(index -> {
            Set<String> kept = host.kept();
            CompatModel.Side before = CompatModel.side(partner, entry, kept);
            CompatModel.Side picked = index == 0 ? CompatModel.Side.THEIRS : CompatModel.Side.OURS;
            if (!pick(entry, picked, kept).done) {
                String how = picked == CompatModel.Side.OURS ? "Turn it off in %s." : "Turn it on again in %s.";
                Toast.makeText(activity, Tr.f(how, entry.where != null ? entry.where : partner.name),
                        Toast.LENGTH_LONG).show();
                keep.setChosen(before == CompatModel.Side.THEIRS ? 0 : before == CompatModel.Side.OURS ? 1 : -1, false);
                return;
            }
            describe.run();
            onPicked.run();
        });
        LinearLayout.LayoutParams keepLp = matchWrap();
        keepLp.topMargin = dp(12);
        row.addView(keep, keepLp);
        return row;
    }

    /** A check, "Nothing overlaps" and a line about it, with nothing to tap. */
    private View nothingRow() {
        // With something of theirs in play below, only that none of it is in the way.
        boolean inPlay = false;
        for (CompatModel.Entry entry : partner.entries) inPlay |= entry.settled;
        return fineRow("Nothing overlaps", inPlay ? Tr.t("None of the below is in the way.")
                : Tr.f("None of your %s settings change what yours do.", partner.name));
    }

    private View fineRow(String title, String text) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(62));
        row.setPaddingRelative(dp(16), dp(10), dp(20), dp(10));
        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(CompatTiles.topic("check", GREEN, density));
        row.addView(icon, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(Fluid.text(activity, title, 17, p.text, Fluid.REGULAR));
        TextView line = Fluid.text(activity, text, 14, p.sub, Typeface.DEFAULT);
        line.setPadding(0, dp(3), 0, 0);
        words.addView(line);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(12));
        row.addView(words, lp);
        return row;
    }

    private void known(LinearLayout list) {
        List<View> rows = new ArrayList<>();
        for (CompatModel.Entry entry : partner.entries) rows.add(knownRow(entry));
        folding(list, "Known conflicts", rows);
        list.addView(host.footnote(Tr.t("Tap one to see what happens with both on.")));
    }

    /** A card of {@code rows} under a heading with how many there are: five, and the rest behind a tap. */
    private void folding(LinearLayout list, String title, List<View> rows) {
        LinearLayout heading = new LinearLayout(activity);
        heading.setGravity(Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(16), dp(22), dp(16), dp(10));
        heading.addView(Fluid.text(activity, title, 14, p.sub, Fluid.MEDIUM));
        TextView count = Fluid.text(activity, String.valueOf(rows.size()), 12, p.sub, Fluid.BOLD);
        count.setPadding(dp(7), dp(3), dp(7), dp(3));
        count.setBackground(Fluid.pill(p.idle));
        LinearLayout.LayoutParams countLp = wrap();
        countLp.setMarginStart(dp(8));
        heading.addView(count, countLp);
        list.addView(heading);
        LinearLayout card = host.card();
        card.setPadding(dp(8), dp(6), dp(8), dp(6));
        int shown = 5;
        List<View> more = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            View row = rows.get(i);
            if (i >= shown) {
                row.setVisibility(View.GONE);
                more.add(row);
            }
            card.addView(row);
        }
        if (!more.isEmpty()) {
            LinearLayout toggle = new LinearLayout(activity);
            toggle.setGravity(Gravity.CENTER);
            toggle.setMinimumHeight(dp(48));
            TextView words = Fluid.text(activity, Tr.f("Show %s more", more.size()), 15, p.accentInk, Fluid.BOLD);
            toggle.addView(words);
            ImageView arrow = new ImageView(activity);
            arrow.setImageDrawable(CompatTiles.glyph("chev", p.accentInk, density, 13, 2.8f));
            arrow.setRotation(down(1));
            LinearLayout.LayoutParams arrowLp = new LinearLayout.LayoutParams(dp(13), dp(13));
            arrowLp.setMarginStart(dp(6));
            toggle.addView(arrow, arrowLp);
            toggle.setBackground(host.ripple());
            toggle.setOnClickListener(v -> {
                boolean open = !Boolean.TRUE.equals(toggle.getTag());
                toggle.setTag(open);
                for (View row : more) {
                    if (open) Motion.expand(row);
                    else Motion.collapse(row, 1f);
                }
                words.setText(open ? Tr.t("Show fewer") : Tr.f("Show %s more", more.size()));
                arrow.animate().rotation(down(open ? -1 : 1)).setDuration(Motion.SLOW).setInterpolator(Motion.EASE).start();
            });
            card.addView(toggle, matchWrap());
        }
        list.addView(card);
    }

    /** What a developer's patches are for this app, where they come from and with which versions they were checked. */
    public static void about(Host host, LinearLayout list, PatchSet set) {
        new CompatPage(host, new CompatModel.Partner(set.name, set.color, new ArrayList<>())).about(list, set);
    }

    private void about(LinearLayout list, PatchSet set) {
        if (set.patches.length > 0) {
            List<View> rows = new ArrayList<>();
            for (String patch : set.patches) {
                // Their names, never translated.
                TextView name = Fluid.text(activity, "", 16, p.text, Fluid.REGULAR);
                name.setText(patch);
                name.setPadding(dp(8), dp(9), dp(8), dp(9));
                rows.add(name);
            }
            folding(list, Tr.f("Patches for %s", host.app()), rows);
        }
        list.addView(host.sectionHeader("About"));
        LinearLayout card = host.card();
        String page = "github.com/" + set.repo; // i18n: skip
        LinearLayout developer = factRow(set.developer, page);
        ImageView out = new ImageView(activity);
        out.setImageDrawable(CompatTiles.glyph("external", p.sub, density, 16, 2.2f));
        developer.addView(out, new LinearLayout.LayoutParams(dp(16), dp(16)));
        developer.setBackground(host.ripple());
        developer.setOnClickListener(v -> open("https://" + page));
        card.addView(developer);
        if (set.patches.length == 0) {
            card.addView(host.divider(20));
            card.addView(factRow(Tr.f("Patches for %s", host.app()), String.valueOf(set.count)));
        }
        if (set.versions != null) {
            card.addView(host.divider(20));
            card.addView(factRow(Tr.t("Checked with"), set.versions));
        }
        list.addView(card);
        List<String> notes = new ArrayList<>();
        if (set.builtOn != null) notes.add(Tr.f("Built on %s, so what its page says counts here too.", set.builtOn));
        if (set.apart != null) {
            notes.add(Tr.f("No %1$s version works with all of both yet: theirs are made for %1$s %2$s.", host.app(), set.apart));
        } else {
            if (set.madeFor != null) notes.add(Tr.f("Both go together on %1$s %2$s. Theirs fail on other versions.", host.app(), set.madeFor));
            if (!set.used) notes.add(Tr.t("Checked by patching with both. Not used side by side yet."));
        }
        if (!notes.isEmpty()) list.addView(host.footnote(String.join(" ", notes)));
    }

    /** Two lines, both as they are: names and versions, or words already in the menu's language. */
    private LinearLayout factRow(String title, String line) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(62));
        row.setPaddingRelative(dp(20), dp(10), dp(20), dp(10));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView top = Fluid.text(activity, "", 17, p.text, Fluid.REGULAR);
        top.setText(title);
        words.addView(top);
        TextView under = Fluid.text(activity, "", 14, p.sub, Typeface.DEFAULT);
        under.setText(line);
        under.setPadding(0, dp(3), 0, 0);
        words.addView(under);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginEnd(dp(12));
        row.addView(words, lp);
        return row;
    }

    private void open(String url) {
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Throwable t) {
            Toast.makeText(activity, url, Toast.LENGTH_LONG).show();
        }
    }

    /** Everyone whose patches these were checked with, in this app or not, each opening its page. */
    public static void developers(Host host, LinearLayout list, List<CompatModel.Partner> partners,
                                  Consumer<CompatModel.Partner> opens) {
        LinearLayout card = host.card();
        for (CompatModel.Partner partner : partners) {
            if (partner.set == null) continue;
            if (card.getChildCount() > 0) card.addView(host.divider(62));
            card.addView(new CompatPage(host, partner).developerRow(opens));
        }
        list.addView(card);
        list.addView(host.footnote("Patches these were checked together with, in this app or not."));
    }

    private View developerRow(Consumer<CompatModel.Partner> opens) {
        LinearLayout row = factRow(partner.name, partner.set.developer);
        row.setPaddingRelative(dp(16), dp(10), dp(16), dp(10));
        ImageView tile = new ImageView(activity);
        tile.setImageDrawable(tile(partner));
        LinearLayout.LayoutParams tileLp = new LinearLayout.LayoutParams(dp(34), dp(34));
        tileLp.setMarginEnd(dp(12));
        row.addView(tile, 0, tileLp);
        CompatModel.Status now = CompatModel.status(partner, host.kept());
        TextView status = Fluid.text(activity, "", 14, p.sub, Typeface.DEFAULT);
        status.setText(now.words);
        status.setGravity(Gravity.END);
        status.setMaxWidth(dp(130));
        row.addView(status);
        ImageView chev = new ImageView(activity);
        chev.setImageDrawable(CompatTiles.glyph("chev", p.sub, density, 13, 2.4f));
        LinearLayout.LayoutParams chevLp = new LinearLayout.LayoutParams(dp(13), dp(13));
        chevLp.setMarginStart(dp(8));
        row.addView(chev, chevLp);
        row.setBackground(host.ripple());
        row.setTag("setting:compat:" + partner.name);
        row.setOnClickListener(v -> opens.accept(partner));
        return row;
    }

    /** A quarter turn that points the arrow down ({@code 1}) or up ({@code -1}), mirrored or not. */
    private float down(int way) {
        boolean rtl = Dims.menuRtl(activity);
        return 90 * way * (rtl ? -1 : 1);
    }

    /** Marks a known conflict's details as folding away, so a tap mid-fold opens them again. */
    private static final int R_CLOSING = 0x7f5a0002;

    /**
     * A known conflict: a tinted tile, their setting and ours under it. Tapping it shows what
     * happens with both on, and how it stands.
     */
    /** Their setting as their own menu names it, also where this menu has a translation for the same words. */
    private TextView theirs(CompatModel.Entry entry) {
        TextView name = Fluid.text(activity, "", 17, p.text, Fluid.REGULAR);
        name.setText(entry.theirs);
        return name;
    }

    private View knownRow(CompatModel.Entry entry) {
        LinearLayout row = new LinearLayout(activity);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPaddingRelative(dp(8), dp(10), dp(10), dp(10));
        row.setTag("setting:" + entry.key);
        GradientDrawable openBg = new GradientDrawable();
        openBg.setCornerRadius(dp(16));
        openBg.setColor(Color.TRANSPARENT);
        row.setBackground(openBg);

        LinearLayout top = new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView tile = new ImageView(activity);
        tile.setImageDrawable(CompatTiles.topic(entry.icon, entry.color, density));
        top.addView(tile, new LinearLayout.LayoutParams(dp(34), dp(34)));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(theirs(entry));
        TextView ours = Fluid.text(activity, Tr.path(entry.ours), 13, p.sub, Typeface.DEFAULT);
        ours.setCompoundDrawablesRelativeWithIntrinsicBounds(
                CompatTiles.glyph("swap", p.sub, density, 12, 2.4f), null, null, null);
        ours.setCompoundDrawablePadding(dp(6));
        ours.setPadding(0, dp(4), 0, 0);
        words.addView(ours);
        LinearLayout.LayoutParams wordsLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        wordsLp.setMarginStart(dp(12));
        top.addView(words, wordsLp);
        ImageView chev = new ImageView(activity);
        chev.setImageDrawable(CompatTiles.glyph("chev", p.sub, density, 13, 2.4f));
        top.addView(chev, new LinearLayout.LayoutParams(dp(13), dp(13)));
        row.addView(top);

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable boxBg = new GradientDrawable();
        boxBg.setCornerRadius(dp(12));
        boxBg.setColor(host.dark() ? 0xFF141417 : 0xFFEDEEF2);
        box.setBackground(boxBg);
        TextView what = Fluid.text(activity, entry.what, 14, p.text, Typeface.DEFAULT);
        what.setLineSpacing(0, 1.2f);
        box.addView(what);
        // How it stands right now, which only means something with the set in the app.
        if (partner.installed && entry.state != null) {
            TextView now = Fluid.text(activity, entry.state, 13, p.sub, Fluid.MEDIUM);
            now.setPadding(0, dp(8), 0, 0);
            box.addView(now);
        }
        // The box's gap and indent are the holder's padding, so they fold with it, not snap.
        FrameLayout holder = new FrameLayout(activity);
        holder.setPaddingRelative(dp(46), dp(10), 0, 0);
        holder.setClipToPadding(false);
        holder.addView(box, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        holder.setVisibility(View.GONE);
        row.addView(holder, matchWrap());

        int openColor = host.dark() ? 0xFF232328 : 0x0F000000;
        float[] lit = {0f};
        ValueAnimator[] fade = {null};
        row.setContentDescription(Tr.f("%1$s and %2$s", entry.theirs, Tr.path(entry.ours)));
        row.setOnClickListener(v -> {
            boolean open = holder.getVisibility() != View.VISIBLE || holder.getTag(R_CLOSING) != null;
            holder.setTag(R_CLOSING, open ? null : Boolean.TRUE);
            if (open) {
                box.setTranslationY(-dp(8));
                box.animate().translationY(0f).setDuration(Motion.SLOW).setInterpolator(Motion.EASE).start();
                Motion.expand(holder);
            } else {
                box.animate().translationY(-dp(6)).setDuration(280).setInterpolator(Motion.EASE).start();
                Motion.collapse(holder, 1f);
            }
            // The row's highlight fades with the fold.
            if (fade[0] != null) fade[0].cancel();
            fade[0] = ValueAnimator.ofFloat(lit[0], open ? 1f : 0f);
            fade[0].setDuration(open ? 320 : 280);
            fade[0].setInterpolator(Motion.EASE);
            fade[0].addUpdateListener(an -> {
                lit[0] = (float) an.getAnimatedValue();
                int alpha = Math.round((openColor >>> 24) * lit[0]);
                openBg.setColor((alpha << 24) | (openColor & 0xFFFFFF));
            });
            fade[0].start();
            chev.animate().rotation(open ? down(1) : 0).setDuration(Motion.SLOW).setInterpolator(Motion.EASE).start();
        });
        return row;
    }
}
