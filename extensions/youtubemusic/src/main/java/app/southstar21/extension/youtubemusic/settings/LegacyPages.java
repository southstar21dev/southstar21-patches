package app.southstar21.extension.youtubemusic.settings;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;


import app.southstar21.extension.youtubemusic.askmusic.HideAskMusicPatch;
import app.southstar21.extension.youtubemusic.home.HomeBackgroundPatch;
import app.southstar21.extension.youtubemusic.home.HomeShelvesPatch;
import app.southstar21.extension.youtubemusic.lists.ListCoverSizePatch;
import app.southstar21.extension.youtubemusic.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.youtubemusic.notification.NotificationTweaksPatch;
import app.southstar21.extension.youtubemusic.player.ButtonOrder;
import app.southstar21.extension.youtubemusic.player.PlayerFade;
import app.southstar21.extension.youtubemusic.player.PlayerTweaksPatch;
import app.southstar21.extension.youtubemusic.playercolor.PlayerColorPatch;

import static app.southstar21.extension.youtubemusic.settings.Patches.*;

/**
 * The patch pages as they were before the menu's redesign, shown in the redesigned menu's frame
 * until each is rebuilt from its {@link PatchSettings} groups. Their sheets and confirmations
 * already go through the menu's {@link BottomSheet}.
 */
@SuppressWarnings("deprecation")
final class LegacyPages {
    private static final int ACCENT = 0xFF0095F6;
    private static final int GREEN = 0xFF34C759;
    private static final int RED = 0xFFFF3B30;
    private static final int PURPLE = 0xFF5E5CE6;
    private static final int ORANGE = 0xFFFF9500;
    private static final int TEAL = 0xFF30B0C7;
    private static final int INDIGO = 0xFF5856D6;
    private static final int PINK = 0xFFFF2D55;
    /** Neutral, so the red line through the Ask Music sparkle stands out. */
    private static final int GRAPHITE = 0xFF48484A;

    private static final int CARD = 0xFF1C1C1E;
    private static final int TEXT_PRIMARY = 0xFFF5F5F5;
    private static final int TEXT_SECONDARY = 0xFF98989F;
    private static final int DIVIDER = 0xFF38383A;
    private static final int PRESSED = 0x33FFFFFF;

    private final Activity activity;
    private final float density;

    private final SettingsMenu menu;

    LegacyPages(SettingsMenu menu, Activity activity) {
        this.menu = menu;
        this.activity = activity;
        this.density = activity.getResources().getDisplayMetrics().density;
    }

    // region Pages

    View buildGlassPage() {
        LinearLayout list = pageList();

        list.addView(patchHeader(Icons.Glyph.GLASS, PURPLE, GLASS_TITLE, GLASS_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.GLASS, PURPLE, GLASS_TITLE, GLASS_WHAT, GLASS_WHY), true)));

        LinearLayout.LayoutParams cardsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardsLp.topMargin = dp(18);
        list.addView(styleCards(), cardsLp);

        list.addView(sectionHeader(null));
        LinearLayout reset = cardView();
        TextView resetText = text("Reset to defaults", 16, ACCENT, false);
        resetText.setGravity(Gravity.CENTER);
        resetText.setMinHeight(dp(50));
        resetText.setBackground(ripple());
        resetText.setOnClickListener(v -> confirm("Reset " + GLASS_TITLE + "?",
                "It goes back to lightweight glass.", "Reset", () -> {
                    setLightweight(true);
                    menu.replaceTop();
                }));
        reset.addView(resetText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        list.addView(reset);

        return page("Patches", list);
    }

    /**
     * The choice of glass: two big cards, each a small bar drawn in its style, the chosen one
     * ringed. Tapping the other switches to it.
     */
    private View styleCards() {
        boolean lightweight = Settings.lightweightGlass();
        LinearLayout column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        LinearLayout row = new LinearLayout(activity);
        String[] names = {"Lightweight", "Full Liquid Glass"};
        for (int i = 0; i < names.length; i++) {
            boolean isLightweight = i == 0;
            boolean chosen = isLightweight == lightweight;
            String badge = isLightweight ? "Smooth on any phone" : "For newer, faster phones";
            View card = styleCard(names[i], badge, isLightweight ? GREEN : PURPLE, !isLightweight, chosen);
            card.setContentDescription(names[i] + ", " + badge + (chosen ? ", chosen" : ""));
            card.setOnClickListener(v -> {
                if (Settings.lightweightGlass() == isLightweight) return;
                setLightweight(isLightweight);
                menu.replaceTop();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(140), 1f);
            if (i > 0) lp.leftMargin = dp(12);
            row.addView(card, lp);
        }
        column.addView(row);
        return column;
    }

    /** A style card: a small bar in that style on a colorful backdrop, its name and a badge. */
    private View styleCard(String title, String badge, int badgeColor, boolean full, boolean chosen) {
        LinearLayout card = new LinearLayout(activity);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(CARD);
        shape.setCornerRadius(dp(16));
        shape.setStroke(chosen ? dp(2) : dp(1), chosen ? ACCENT : DIVIDER);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(16));
        card.setBackground(new RippleDrawable(ColorStateList.valueOf(PRESSED), shape, mask));
        card.setClickable(true);

        View preview = new BarPreview(activity, full);
        card.addView(preview, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        TextView name = text(title, 15, TEXT_PRIMARY, true);
        name.setPadding(dp(2), dp(8), 0, 0);
        card.addView(name);
        TextView tag = text(badge, 12, badgeColor, false);
        tag.setPadding(dp(2), dp(1), 0, 0);
        tag.setSingleLine(true);
        tag.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(tag);
        return card;
    }

    /**
     * Neutral player color (the Disable dynamic player color patch): on/off and the neutral color, both applied to the player right
     * away.
     */
    View buildPlayerColorPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.DROP, ORANGE, COLOR_TITLE, COLOR_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.DROP, ORANGE, COLOR_TITLE, COLOR_WHAT, COLOR_WHY), true)));

        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(switchRow("Enabled", null, COLOR_ENABLED_HELP,
                Settings.playerColorEnabled(), on -> {
                    Settings.setPlayerColorEnabled(on);
                    PlayerColorPatch.reapply();
                    menu.replaceTop();
                }));
        main.addView(dividerView(false));
        main.addView(switchRow("Up next sheet", "The queue you pull up over the player.", QUEUE_HELP,
                Settings.queueColor(), on -> {
                    Settings.setQueueColor(on);
                    PlayerColorPatch.reapplyQueue();
                    menu.replaceTop();
                }));
        main.addView(dividerView(false));
        main.addView(switchRow("Lyrics", "No song color or blurred art behind them.", LYRICS_HELP,
                Settings.lyricsColor(), on -> {
                    Settings.setLyricsColor(on);
                    PlayerColorPatch.reapplyLyrics();
                    menu.replaceTop();
                }));
        list.addView(main);

        View colorHeader = sectionHeader("Color");
        list.addView(colorHeader);
        LinearLayout colors = cardView();
        colors.addView(swatchRow());
        if (Settings.playerColorChoice() == 3) {
            colors.addView(dividerView(false));
            colors.addView(customColorRow());
        }
        list.addView(colors);
        View footer = sectionFooter("YouTube Music is the dark grey it shows between songs.");
        list.addView(footer);
        if (!Settings.playerColorEnabled() && !Settings.queueColor() && !Settings.lyricsColor()) {
            for (View v : new View[]{colorHeader, colors, footer}) {
                v.setAlpha(0.4f);
                setEnabledRecursive(v, false);
            }
        }

        list.addView(sectionHeader(null));
        LinearLayout reset = cardView();
        TextView resetText = text("Reset to defaults", 16, ACCENT, false);
        resetText.setGravity(Gravity.CENTER);
        resetText.setMinHeight(dp(50));
        resetText.setBackground(ripple());
        resetText.setOnClickListener(v -> confirm("Reset " + COLOR_TITLE + "?",
                "It goes back to off for the player and the Up next sheet, on for the lyrics, with YouTube "
                        + "Music's own dark grey chosen.", "Reset", () -> {
                    resetPlayerColor();
                    menu.replaceTop();
                }));
        reset.addView(resetText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        list.addView(reset);
        return page("Patches", list);
    }

    /** Hide Ask Music: an on/off switch, applied right away. */
    View buildAskMusicPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.NO_ASK_MUSIC, GRAPHITE, ASK_TITLE, ASK_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.NO_ASK_MUSIC, GRAPHITE, ASK_TITLE, ASK_WHAT, ASK_WHY), true)));
        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(switchRow("Enabled", null, ASK_ENABLED_HELP, Settings.hideAskMusic(), on -> {
            Settings.setHideAskMusic(on);
            HideAskMusicPatch.refresh();
        }));
        list.addView(main);

        list.addView(sectionHeader(null));
        LinearLayout reset = cardView();
        TextView resetText = text("Reset to defaults", 16, ACCENT, false);
        resetText.setGravity(Gravity.CENTER);
        resetText.setMinHeight(dp(50));
        resetText.setBackground(ripple());
        resetText.setOnClickListener(v -> confirm("Reset " + ASK_TITLE + "?",
                "It goes back to on, with the Ask Music buttons hidden.", "Reset", () -> {
                    resetAskMusic();
                    menu.replaceTop();
                }));
        reset.addView(resetText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        list.addView(reset);
        return page("Patches", list);
    }

    private void resetAskMusic() {
        Settings.setHideAskMusic(true);
        if (HideAskMusicPatch.isIncluded()) HideAskMusicPatch.refresh();
    }

    private void resetPlayerColor() {
        Settings.setPlayerColorEnabled(false);
        Settings.setQueueColor(false);
        Settings.setLyricsColor(true);
        Settings.setPlayerColorChoice(0);
        Settings.setPlayerCustomColor(220, 40);
        if (PlayerColorPatch.isIncluded()) {
            PlayerColorPatch.reapply();
            PlayerColorPatch.reapplyQueue();
            PlayerColorPatch.reapplyLyrics();
        }
    }

    // region Player tweaks, Notification tweaks, Hide Home background

    View buildPlayerTweaksPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.PLAYER, ACCENT, PLAYER_TITLE, PLAYER_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.PLAYER, ACCENT, PLAYER_TITLE, PLAYER_WHAT, PLAYER_WHY), true)));

        list.addView(sectionHeader("Player"));
        LinearLayout main = cardView();
        main.addView(switchRow("Icon-only buttons", "Under the song: like, lyrics, save, mix...", ICONS_HELP,
                Settings.iconOnlyButtons(), on -> {
                    Settings.setIconOnlyButtons(on);
                    PlayerTweaksPatch.refresh();
                }));
        main.addView(dividerView(false));
        main.addView(switchRow("Hide dislike", "Like stays, on its own.", DISLIKE_HELP,
                Settings.hideDislike(), Settings::setHideDislike));
        main.addView(dividerView(false));
        main.addView(switchRow("Hide album art", "Songs in the full player.", COVER_HELP,
                Settings.hidePlayerCover(), on -> {
                    Settings.setHidePlayerCover(on);
                    PlayerTweaksPatch.refresh();
                    menu.replaceTop();
                }));
        main.addView(dividerView(false));
        View coverSize = choiceRow("Album art size", COVER_SIZE_HELP, PlayerTweaksPatch.COVER_SIZE_NAMES,
                Settings.coverSize(), index -> {
                    Settings.setCoverSize(index);
                    PlayerTweaksPatch.refresh();
                });
        if (Settings.hidePlayerCover()) dim(coverSize);
        main.addView(coverSize);
        main.addView(dividerView(false));
        main.addView(switchRow("Keep the player open on Mix", null, MIX_HELP, Settings.keepPlayerOnMix(),
                on -> Settings.setKeepPlayerOnMix(on)));
        list.addView(main);

        list.addView(sectionHeader("Button order"));
        LinearLayout order = cardView();
        fillButtonOrder(order);
        list.addView(order);
        list.addView(sectionFooter(BUTTON_ORDER_FOOTER));

        list.addView(sectionHeader("Mini player"));
        LinearLayout mini = cardView();
        mini.addView(switchRow("Hide album art", null, MINI_COVER_HELP, Settings.hideMiniCover(), on -> {
            Settings.setHideMiniCover(on);
            PlayerTweaksPatch.refresh();
            if (LiquidGlassNavBarPatch.isIncluded()) LiquidGlassNavBarPatch.onGlassModeChanged(activity);
            menu.replaceTop();
        }));
        // The Liquid Glass mini player has its own round art.
        if (!LiquidGlassNavBarPatch.isIncluded()) {
            mini.addView(dividerView(false));
            View miniSize = choiceRow("Album art size", MINI_COVER_SIZE_HELP, PlayerTweaksPatch.MINI_COVER_SIZE_NAMES,
                    Settings.miniCoverSize(), index -> {
                        Settings.setMiniCoverSize(index);
                        PlayerTweaksPatch.refresh();
                    });
            if (Settings.hideMiniCover()) dim(miniSize);
            mini.addView(miniSize);
        }
        mini.addView(dividerView(false));
        mini.addView(choiceRow("Long press previous or next", SEEK_HELP, PlayerTweaksPatch.SEEK_NAMES,
                Settings.miniSeek(), index -> {
                    Settings.setMiniSeek(index);
                    PlayerTweaksPatch.refresh();
                }));
        if (!LiquidGlassNavBarPatch.isIncluded()) {
            mini.addView(dividerView(false));
            mini.addView(switchRow("Drag the progress line to seek", null, DRAG_SEEK_HELP, Settings.miniDragSeek(),
                    on -> Settings.setMiniDragSeek(on)));
        }
        list.addView(mini);
        list.addView(sectionFooter("Long press skips back or forward in the song. A tap still changes the song."));

        list.addView(sectionHeader("Times"));
        LinearLayout times = cardView();
        times.addView(choiceRow("Size", TIMES_HELP, PlayerTweaksPatch.TIME_SIZE_NAMES, Settings.timeSize(), index -> {
            Settings.setTimeSize(index);
            PlayerTweaksPatch.refresh();
        }));
        list.addView(times);
        list.addView(sectionFooter("The elapsed and total time under the seek bar."));

        list.addView(sectionHeader("Fade"));
        LinearLayout fade = cardView();
        fade.addView(choiceRow("Fade in", FADE_IN_HELP, PlayerFade.FADE_IN_NAMES, Settings.fadeIn(), index -> {
            Settings.setFadeIn(index);
            PlayerFade.refresh();
        }));
        fade.addView(dividerView(false));
        fade.addView(choiceRow("Fade out", FADE_OUT_HELP, PlayerFade.FADE_OUT_NAMES, Settings.fadeOut(), index -> {
            Settings.setFadeOut(index);
            PlayerFade.refresh();
        }));
        fade.addView(dividerView(false));
        fade.addView(choiceRow("Intensity", FADE_DEPTH_HELP, PlayerFade.DEPTH_NAMES, Settings.fadeDepth(),
                Settings::setFadeDepth));
        list.addView(fade);
        list.addView(sectionFooter("The volume rises at the start of each song and falls at its end."));

        list.addView(resetCard(PLAYER_TITLE, "The album art shows again at its own size, the buttons get their labels "
                + "back and go back to their own order, dislike shows again, the times go back to their default "
                + "size, songs don't fade, the player stays open on Mix, and the mini player seeks 10 s on a long "
                + "press" + (LiquidGlassNavBarPatch.isIncluded() ? "." : " and with a drag."), this::resetPlayerTweaks));
        return page("Patches", list);
    }

    /** Greys out a row that does nothing with the current settings. */
    private static void dim(View row) {
        row.setAlpha(0.4f);
        setEnabledRecursive(row, false);
    }

    /** The buttons under the song, each with arrows to move it up or down the order. */
    private void fillButtonOrder(LinearLayout card) {
        card.removeAllViews();
        java.util.List<String> keys = new java.util.ArrayList<>(Settings.buttonOrder());
        for (String key : ButtonOrder.KEYS) if (!keys.contains(key)) keys.add(key);
        for (int i = 0; i < keys.size(); i++) {
            final int position = i;
            int known = java.util.Arrays.asList(ButtonOrder.KEYS).indexOf(keys.get(i));
            if (known < 0) continue;
            if (i > 0) card.addView(dividerView(false));
            LinearLayout row = rowContainer(dp(50));
            row.setPadding(dp(16), 0, dp(6), 0);
            TextView name = text(ButtonOrder.NAMES[known], 16, TEXT_PRIMARY, false);
            row.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            for (int direction = -1; direction <= 1; direction += 2) {
                final int step = direction;
                boolean enabled = position + step >= 0 && position + step < keys.size();
                TextView arrow = text(step < 0 ? "\u25B2" : "\u25BC", 14, enabled ? ACCENT : 0xFF48484A, false);
                arrow.setGravity(Gravity.CENTER);
                arrow.setContentDescription("Move " + ButtonOrder.NAMES[known] + (step < 0 ? " up" : " down"));
                if (enabled) {
                    arrow.setBackground(ripple());
                    arrow.setOnClickListener(v -> {
                        java.util.Collections.swap(keys, position, position + step);
                        Settings.setButtonOrder(keys);
                        fillButtonOrder(card);
                    });
                }
                row.addView(arrow, new LinearLayout.LayoutParams(dp(44), dp(44)));
            }
            card.addView(row);
        }
    }

    private void resetPlayerTweaks() {
        Settings.setIconOnlyButtons(false);
        Settings.setHideDislike(false);
        Settings.setButtonOrder(java.util.Collections.emptyList());
        Settings.setFadeIn(0);
        Settings.setFadeOut(0);
        Settings.setFadeDepth(2);
        PlayerFade.refresh();
        Settings.setHidePlayerCover(false);
        Settings.setHideMiniCover(false);
        Settings.setCoverSize(0);
        Settings.setMiniCoverSize(1);
        Settings.setTimeSize(0);
        Settings.setKeepPlayerOnMix(true);
        Settings.setMiniSeek(2);
        Settings.setMiniDragSeek(true);
        if (PlayerTweaksPatch.isIncluded()) {
            PlayerTweaksPatch.refresh();
            if (LiquidGlassNavBarPatch.isIncluded()) LiquidGlassNavBarPatch.onGlassModeChanged(activity);
        }
    }

    View buildNotificationPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.BELL, RED, NOTIFICATION_TITLE, NOTIFICATION_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.BELL, RED, NOTIFICATION_TITLE, NOTIFICATION_WHAT,
                        NOTIFICATION_WHY), true)));
        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(switchRow("Repeat instead of like", null, REPEAT_HELP, Settings.notificationRepeat(),
                on -> Settings.setNotificationRepeat(on)));
        main.addView(dividerView(false));
        main.addView(switchRow("Hide album art", "In the notification and on the lock screen.", NOTIFICATION_ART_HELP,
                Settings.notificationHideArt(), on -> {
                    Settings.setNotificationHideArt(on);
                    menu.replaceTop();
                }));
        main.addView(dividerView(false));
        // Shown in their own order; the stored values stay as they were.
        int[] artColors = NotificationTweaksPatch.ART_COLOR_ORDER;
        String[] artColorNames = new String[artColors.length];
        int artColorShown = 0;
        for (int i = 0; i < artColors.length; i++) {
            artColorNames[i] = NotificationTweaksPatch.ART_COLOR_NAMES[artColors[i]];
            if (artColors[i] == Settings.notificationArtColor()) artColorShown = i;
        }
        View artColor = choiceRow("Instead of the album art", ART_COLOR_HELP, artColorNames, artColorShown,
                index -> Settings.setNotificationArtColor(artColors[index]));
        if (!Settings.notificationHideArt()) dim(artColor);
        main.addView(artColor);
        list.addView(main);
        list.addView(sectionFooter("The notification picks up changes the next time it updates, for example "
                + "on the next song."));
        list.addView(resetCard(NOTIFICATION_TITLE, "Repeat goes back to on, and the album art shows again.",
                this::resetNotification));
        return page("Patches", list);
    }

    private void resetNotification() {
        Settings.setNotificationRepeat(true);
        Settings.setNotificationHideArt(false);
        Settings.setNotificationArtColor(1);
    }

    View buildHomePage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.HOME, GREEN, HOME_TITLE, HOME_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.HOME, GREEN, HOME_TITLE, HOME_WHAT, HOME_WHY), true)));
        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(switchRow("Enabled", null, HOME_HELP, Settings.hideHomeBackground(), on -> {
            Settings.setHideHomeBackground(on);
            HomeBackgroundPatch.refresh();
        }));
        list.addView(main);
        list.addView(resetCard(HOME_TITLE, "It goes back to on, with Home's picture hidden.", this::resetHome));
        return page("Patches", list);
    }

    private void resetHome() {
        Settings.setHideHomeBackground(true);
        if (HomeBackgroundPatch.isIncluded()) HomeBackgroundPatch.refresh();
    }

    View buildShelvesPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.SHELVES, TEAL, SHELVES_TITLE, SHELVES_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.SHELVES, TEAL, SHELVES_TITLE, SHELVES_WHAT, SHELVES_WHY), true)));
        list.addView(sectionHeader(null));
        LinearLayout top = cardView();
        top.addView(switchRow("Hide speed dial", "The grid of tiles at the top.", SPEED_DIAL_HELP,
                Settings.hideSpeedDial(), Settings::setHideSpeedDial));
        top.addView(dividerView(false));
        top.addView(switchRow("Hide smart downloads prompts", "Premium's \"Turn on Smart downloads\".",
                SMART_DOWNLOADS_HELP, Settings.hideSmartDownloads(), on -> {
                    Settings.setHideSmartDownloads(on);
                    HomeShelvesPatch.refresh();
                }));
        list.addView(top);

        list.addView(sectionHeader("Hide shelves"));
        LinearLayout shelves = cardView();
        java.util.List<String> titles = HomeShelvesPatch.knownShelves();
        if (titles.isEmpty()) {
            TextView none = text("None seen yet. Open Home and scroll through it, then come back.", 15,
                    TEXT_SECONDARY, false);
            none.setPadding(dp(16), dp(14), dp(16), dp(14));
            shelves.addView(none);
        }
        java.util.Set<String> hidden = Settings.hiddenShelves();
        for (int i = 0; i < titles.size(); i++) {
            String title = titles.get(i);
            if (i > 0) shelves.addView(dividerView(false));
            shelves.addView(switchRow(title, null, null, hidden.contains(title),
                    on -> Settings.setShelfHidden(title, on)));
        }
        list.addView(shelves);
        list.addView(sectionFooter(SHELVES_FOOTER));
        list.addView(resetCard(SHELVES_TITLE, "Every shelf and the speed dial show again, and the smart downloads prompts stay hidden.", this::resetShelves));
        return page("Patches", list);
    }

    private void resetShelves() {
        Settings.setHideSpeedDial(false);
        Settings.setHideSmartDownloads(true);
        Settings.showAllShelves();
        if (HomeShelvesPatch.isIncluded()) HomeShelvesPatch.refresh();
    }

    View buildLibraryPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.LIBRARY, PINK, LIBRARY_TITLE, LIBRARY_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.LIBRARY, PINK, LIBRARY_TITLE, LIBRARY_WHAT, LIBRARY_WHY),
                        true)));
        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(switchRow("Search in downloads", "A Downloads tab in search.", SEARCH_DOWNLOADS_HELP,
                Settings.searchDownloads(), on -> {
                    Settings.setSearchDownloads(on);
                    // Counted in the menu's restart bar.
                    menu.trackChange(Patches.SEARCH_DOWNLOADS, !on, on);
                }));
        main.addView(dividerView(true));
        main.addView(switchRow("Remember the filter", "The Library opens with your last chip.", REMEMBER_FILTER_HELP,
                Settings.rememberLibraryFilter(), Settings::setRememberLibraryFilter));
        list.addView(main);
        list.addView(sectionFooter("Search in downloads applies the next time YouTube Music starts."));
        list.addView(resetCard(LIBRARY_TITLE, "Both go back to on, and the filter noted is forgotten.", this::resetLibrary));
        return page("Patches", list);
    }

    private void resetLibrary() {
        boolean before = Settings.searchDownloads();
        Settings.setSearchDownloads(true);
        menu.trackChange(Patches.SEARCH_DOWNLOADS, before, true);
        Settings.setRememberLibraryFilter(true);
        // The filter noted goes too: the Library opens on everything again.
        Settings.setLibraryChip(-1, null);
    }

    View buildListCoversPage() {
        LinearLayout list = pageList();
        list.addView(patchHeader(Icons.Glyph.LIST_COVERS, INDIGO, LIST_COVERS_TITLE, LIST_COVERS_DESCRIPTION,
                () -> menu.push(() -> buildAboutPage(Icons.Glyph.LIST_COVERS, INDIGO, LIST_COVERS_TITLE, LIST_COVERS_WHAT,
                        LIST_COVERS_WHY), true)));
        list.addView(sectionHeader(null));
        LinearLayout main = cardView();
        main.addView(choiceRow("Cover size", LIST_COVERS_HELP, ListCoverSizePatch.SIZE_NAMES, Settings.listCoverSize(),
                Settings::setListCoverSize));
        list.addView(main);
        list.addView(sectionFooter("Lists pick up a new size as they're filled in again: scroll, or open them again."));
        list.addView(resetCard(LIST_COVERS_TITLE, "The covers go back to Large.", this::resetListCovers));
        return page("Patches", list);
    }

    private void resetListCovers() {
        Settings.setListCoverSize(1);
    }

    /** A "Reset to defaults" card, asking first. */
    private View resetCard(String title, String message, Runnable reset) {
        LinearLayout wrapper = new LinearLayout(activity);
        wrapper.setOrientation(LinearLayout.VERTICAL);
        wrapper.addView(sectionHeader(null));
        LinearLayout card = cardView();
        TextView resetText = text("Reset to defaults", 16, ACCENT, false);
        resetText.setGravity(Gravity.CENTER);
        resetText.setMinHeight(dp(50));
        resetText.setBackground(ripple());
        resetText.setOnClickListener(v -> confirm("Reset " + title + "?", message, "Reset", () -> {
            reset.run();
            menu.replaceTop();
        }));
        card.addView(resetText, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        wrapper.addView(card);
        return wrapper;
    }

    private interface IndexListener {
        void onChosen(int index);
    }

    /** A title and a row of chips, one per choice, the chosen one filled. */
    private View choiceRow(String title, String help, String[] names, int chosen, IndexListener listener) {
        LinearLayout row = rowContainer(dp(52));
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.NO_GRAVITY);
        row.setPadding(dp(16), dp(12), dp(16), dp(14));
        row.addView(titleWithHelp(title, help));
        ViewGroup options = new ChipFlow(activity, dp(8));
        for (int i = 0; i < names.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            TextView chip = text(names[i], 14, on ? Color.WHITE : TEXT_PRIMARY, on);
            chip.setPadding(dp(12), dp(6), dp(12), dp(6));
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(16));
            pill.setColor(on ? ACCENT : 0xFF2C2C2E);
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(dp(16));
            chip.setBackground(new RippleDrawable(ColorStateList.valueOf(PRESSED), pill, mask));
            chip.setContentDescription(names[i] + (on ? ", chosen" : ""));
            chip.setOnClickListener(v -> {
                if (index == chosen) return;
                listener.onChosen(index);
                menu.replaceTop();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            options.addView(chip, lp);
        }
        LinearLayout.LayoutParams optionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        optionsLp.topMargin = dp(12);
        row.addView(options, optionsLp);
        return row;
    }

    /** The custom color's hue and shade, with a preview of the color; shown while Custom is chosen. */
    private View customColorRow() {
        LinearLayout row = rowContainer(dp(52));
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.NO_GRAVITY);
        row.setPadding(dp(16), dp(12), dp(16), dp(14));
        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(titleWithHelp("Custom color", CUSTOM_COLOR_HELP), new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        View preview = new View(activity);
        GradientDrawable swatch = new GradientDrawable();
        swatch.setCornerRadius(dp(8));
        swatch.setStroke(Math.max(1, dp(1)), 0x66FFFFFF);
        swatch.setColor(PlayerColorPatch.custom(Settings.playerCustomHue(), Settings.playerCustomShade()));
        preview.setBackground(swatch);
        titleRow.addView(preview, new LinearLayout.LayoutParams(dp(44), dp(28)));
        row.addView(titleRow);

        int[] values = {Settings.playerCustomHue(), Settings.playerCustomShade()};
        String[] names = {"Hue", "Shade"};
        int[] max = {359, 100};
        for (int i = 0; i < 2; i++) {
            final int which = i;
            LinearLayout line = new LinearLayout(activity);
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView label = text(names[i], 14, TEXT_SECONDARY, false);
            line.addView(label, new LinearLayout.LayoutParams(dp(52), ViewGroup.LayoutParams.WRAP_CONTENT));
            android.widget.SeekBar bar = new android.widget.SeekBar(activity);
            bar.setMax(max[i]);
            bar.setProgress(values[i]);
            bar.setContentDescription(names[i]);
            bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
            bar.setThumbTintList(ColorStateList.valueOf(Color.WHITE));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(0xFF48484A));
            bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(android.widget.SeekBar seekBar, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    values[which] = progress;
                    swatch.setColor(PlayerColorPatch.custom(values[0], values[1]));
                }

                @Override
                public void onStartTrackingTouch(android.widget.SeekBar seekBar) {
                }

                @Override
                public void onStopTrackingTouch(android.widget.SeekBar seekBar) {
                    Settings.setPlayerCustomColor(values[0], values[1]);
                    PlayerColorPatch.reapply();
                    PlayerColorPatch.reapplyQueue();
                    PlayerColorPatch.reapplyLyrics();
                }
            });
            line.addView(bar, new LinearLayout.LayoutParams(0, dp(40), 1f));
            LinearLayout.LayoutParams lineLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lineLp.topMargin = dp(i == 0 ? 8 : 0);
            row.addView(line, lineLp);
        }
        return row;
    }

    // endregion

    /**
     * The color choices as chips, each a dot of its color and its name, the chosen one filled.
     * The colors are all near black, so the names do the telling apart.
     */
    private View swatchRow() {
        LinearLayout row = rowContainer(dp(52));
        row.setOrientation(LinearLayout.VERTICAL);
        row.setGravity(Gravity.NO_GRAVITY);
        row.setPadding(dp(16), dp(12), dp(16), dp(14));
        row.addView(titleWithHelp("Background", BACKGROUND_HELP));

        ViewGroup options = new ChipFlow(activity, dp(8));
        int chosen = Settings.playerColorChoice();
        int[] colors = {PlayerColorPatch.youTubeMusicDefault(), Color.BLACK, 0xFF1C1C1E,
                PlayerColorPatch.custom(Settings.playerCustomHue(), Settings.playerCustomShade())};
        for (int i = 0; i < colors.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            LinearLayout chip = new LinearLayout(activity);
            chip.setGravity(Gravity.CENTER_VERTICAL);
            chip.setPadding(dp(8), dp(6), dp(12), dp(6));
            GradientDrawable pill = new GradientDrawable();
            pill.setCornerRadius(dp(16));
            pill.setColor(on ? ACCENT : 0xFF2C2C2E);
            GradientDrawable mask = new GradientDrawable();
            mask.setColor(Color.WHITE);
            mask.setCornerRadius(dp(16));
            chip.setBackground(new RippleDrawable(ColorStateList.valueOf(PRESSED), pill, mask));

            View dot = new View(activity);
            GradientDrawable circle = new GradientDrawable();
            circle.setShape(GradientDrawable.OVAL);
            circle.setColor(colors[i]);
            circle.setStroke(Math.max(1, dp(1)), on ? 0xCCFFFFFF : 0x66FFFFFF);
            dot.setBackground(circle);
            chip.addView(dot, new LinearLayout.LayoutParams(dp(16), dp(16)));
            TextView label = text(PlayerColorPatch.COLOR_NAMES[i], 14, on ? Color.WHITE : TEXT_PRIMARY, on);
            LinearLayout.LayoutParams labelLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            labelLp.leftMargin = dp(6);
            chip.addView(label, labelLp);

            chip.setContentDescription(PlayerColorPatch.COLOR_NAMES[i] + (on ? ", chosen" : ""));
            chip.setOnClickListener(v -> {
                if (Settings.playerColorChoice() == index) return;
                Settings.setPlayerColorChoice(index);
                PlayerColorPatch.reapply();
                menu.replaceTop();
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.rightMargin = dp(8);
            options.addView(chip, lp);
        }
        LinearLayout.LayoutParams optionsLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        optionsLp.topMargin = dp(12);
        row.addView(options, optionsLp);
        return row;
    }

    /**
     * Chips side by side, going on to a new line when the next one doesn't fit, so every choice
     * stays in view (a row that scrolls hides the first ones once a later one is chosen).
     */
    private static final class ChipFlow extends ViewGroup {
        private final int lineGap;

        ChipFlow(Context context, int lineGap) {
            super(context);
            this.lineGap = lineGap;
        }

        @Override
        protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
            int maxWidth = MeasureSpec.getSize(widthMeasureSpec) - getPaddingLeft() - getPaddingRight();
            boolean bounded = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED;
            int x = 0, lineHeight = 0, height = 0, widest = 0;
            for (int i = 0; i < getChildCount(); i++) {
                View child = getChildAt(i);
                if (child.getVisibility() == GONE) continue;
                measureChildWithMargins(child, widthMeasureSpec, 0, heightMeasureSpec, 0);
                MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                int w = child.getMeasuredWidth();
                if (bounded && x > 0 && x + w > maxWidth) {
                    height += lineHeight + lineGap;
                    x = 0;
                    lineHeight = 0;
                }
                widest = Math.max(widest, x + w);
                x += w + lp.leftMargin + lp.rightMargin;
                lineHeight = Math.max(lineHeight, child.getMeasuredHeight());
            }
            height += lineHeight;
            setMeasuredDimension(resolveSize(widest + getPaddingLeft() + getPaddingRight(), widthMeasureSpec),
                    resolveSize(height + getPaddingTop() + getPaddingBottom(), heightMeasureSpec));
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
            int maxWidth = r - l - getPaddingLeft() - getPaddingRight();
            int x = 0, y = 0, lineStart = 0;
            while (lineStart < getChildCount()) {
                // One line: as many as fit, each centered on the line's height.
                int lineHeight = 0, lineEnd = lineStart;
                for (int width = 0; lineEnd < getChildCount(); lineEnd++) {
                    View child = getChildAt(lineEnd);
                    if (child.getVisibility() == GONE) continue;
                    MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                    if (width > 0 && width + child.getMeasuredWidth() > maxWidth) break;
                    width += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                    lineHeight = Math.max(lineHeight, child.getMeasuredHeight());
                }
                x = 0;
                for (int i = lineStart; i < lineEnd; i++) {
                    View child = getChildAt(i);
                    if (child.getVisibility() == GONE) continue;
                    MarginLayoutParams lp = (MarginLayoutParams) child.getLayoutParams();
                    int left = getPaddingLeft() + x + lp.leftMargin;
                    int top = getPaddingTop() + y + (lineHeight - child.getMeasuredHeight()) / 2;
                    child.layout(left, top, left + child.getMeasuredWidth(), top + child.getMeasuredHeight());
                    x += child.getMeasuredWidth() + lp.leftMargin + lp.rightMargin;
                }
                y += lineHeight + lineGap;
                lineStart = lineEnd;
            }
        }

        @Override
        protected boolean checkLayoutParams(ViewGroup.LayoutParams p) {
            return p instanceof MarginLayoutParams;
        }

        @Override
        protected ViewGroup.LayoutParams generateDefaultLayoutParams() {
            return new MarginLayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        @Override
        protected ViewGroup.LayoutParams generateLayoutParams(ViewGroup.LayoutParams p) {
            return new MarginLayoutParams(p);
        }

        @Override
        public ViewGroup.LayoutParams generateLayoutParams(AttributeSet attrs) {
            return new MarginLayoutParams(getContext(), attrs);
        }
    }

    private interface BooleanListener {
        void onChanged(boolean value);
    }

    /** A title, a summary and an iOS style switch, toggled by tapping anywhere on the row. */
    private View switchRow(String title, String summary, String help, boolean checked, BooleanListener listener) {
        LinearLayout row = rowContainer(dp(52));
        LinearLayout labels = new LinearLayout(activity);
        labels.setOrientation(LinearLayout.VERTICAL);
        labels.addView(titleWithHelp(title, help));
        if (!TextUtils.isEmpty(summary)) {
            TextView s = text(summary, 13, TEXT_SECONDARY, false);
            s.setPadding(0, dp(2), dp(8), 0);
            labels.addView(s);
        }
        row.addView(labels, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        android.widget.Switch toggle = new android.widget.Switch(activity);
        toggle.setChecked(checked);
        int[][] states = {{android.R.attr.state_checked}, {}};
        toggle.setThumbTintList(new ColorStateList(states, new int[]{Color.WHITE, 0xFFCCCCCC}));
        toggle.setTrackTintList(new ColorStateList(states, new int[]{GREEN, 0xFF39393D}));
        toggle.setOnCheckedChangeListener((button, on) -> listener.onChanged(on));
        row.addView(toggle);
        row.setBackground(ripple());
        row.setOnClickListener(v -> toggle.toggle());
        return row;
    }

    private static void setEnabledRecursive(View view, boolean enabled) {
        view.setEnabled(enabled);
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) setEnabledRecursive(group.getChildAt(i), enabled);
        }
    }

    /** A patch page's header: big icon, name, what the patch does and a "What is this?" link. */
    private View patchHeader(Icons.Glyph glyph, int color, String title, String description, Runnable onAbout) {
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(dp(16), dp(8), dp(16), dp(8));
        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(PatchIcons.tile(glyph, color, density, 64));
        // Flies in from the patch's row on the menu's first page, and back.
        icon.setTag("shared_icon");
        header.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView name = text(title, 24, TEXT_PRIMARY, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(12), 0, 0);
        header.addView(name);
        TextView text = text(description, 15, TEXT_SECONDARY, false);
        text.setGravity(Gravity.CENTER);
        text.setPadding(dp(8), dp(4), dp(8), 0);
        header.addView(text);
        if (onAbout != null) {
            TextView about = text("What is this?", 15, ACCENT, false);
            about.setGravity(Gravity.CENTER);
            about.setPadding(dp(12), dp(6), dp(12), dp(6));
            about.setBackground(ripple());
            about.setOnClickListener(v -> onAbout.run());
            LinearLayout.LayoutParams aboutLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            aboutLp.topMargin = dp(4);
            header.addView(about, aboutLp);
        }
        return header;
    }

    /** "What is this?": what a patch does and what it's for, in plain words. */
    private View buildAboutPage(Icons.Glyph glyph, int color, String title, String what, String why) {
        LinearLayout list = pageList();
        LinearLayout header = new LinearLayout(activity);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(dp(16), dp(8), dp(16), dp(8));
        ImageView icon = new ImageView(activity);
        icon.setImageDrawable(PatchIcons.tile(glyph, color, density, 64));
        header.addView(icon, new LinearLayout.LayoutParams(dp(64), dp(64)));
        TextView name = text(title, 24, TEXT_PRIMARY, true);
        name.setGravity(Gravity.CENTER);
        name.setPadding(0, dp(12), 0, 0);
        header.addView(name);
        list.addView(header);
        addAboutSection(list, "What it does", what);
        addAboutSection(list, "What it's for", why);
        return page(title, list);
    }

    private void addAboutSection(LinearLayout list, String title, String body) {
        if (TextUtils.isEmpty(body)) return;
        list.addView(sectionHeader(title));
        LinearLayout section = cardView();
        TextView text = text(body, 16, TEXT_PRIMARY, false);
        text.setLineSpacing(0, 1.2f);
        text.setPadding(dp(16), dp(14), dp(16), dp(14));
        section.addView(text);
        list.addView(section);
    }

    /** A setting's title, with a "?" after it that explains the setting when {@code help} is set. */
    private View titleWithHelp(String title, String help) {
        if (TextUtils.isEmpty(help)) return text(title, 16, TEXT_PRIMARY, false);
        LinearLayout titleRow = new LinearLayout(activity);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        titleRow.addView(text(title, 16, TEXT_PRIMARY, false));
        TextView button = text("?", 13, ACCENT, true);
        button.setGravity(Gravity.CENTER);
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor((ACCENT & 0x00FFFFFF) | 0x40000000);
        button.setBackground(circle);
        button.setContentDescription("What " + title + " does");
        button.setOnClickListener(v -> showHelp(title, help));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(22), dp(22));
        lp.leftMargin = dp(8);
        titleRow.addView(button, lp);
        return titleRow;
    }

    /** The menu's sheet explaining a setting. */
    private void showHelp(String title, String help) {
        menu.showHelp(title, help);
    }

    private void setLightweight(boolean lightweight) {
        Settings.setLightweightGlass(lightweight);
        LiquidGlassNavBarPatch.onGlassModeChanged(activity);
    }

    /** A page in the menu's frame: its round back button, the content scrolling under the glass band. */
    private View page(String backLabel, LinearLayout content) {
        return menu.frame(backLabel, content);
    }

    private LinearLayout pageList() {
        LinearLayout list = new LinearLayout(activity);
        list.setOrientation(LinearLayout.VERTICAL);
        list.setPadding(dp(16), 0, dp(16), dp(32));
        return list;
    }

    // endregion

    // region Building blocks

    private void confirm(String title, String message, String action, Runnable onConfirm) {
        menu.confirm(title, message, action, onConfirm);
    }

    private LinearLayout cardView() {
        LinearLayout cardView = new LinearLayout(activity);
        cardView.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(CARD);
        shape.setCornerRadius(dp(14));
        cardView.setBackground(shape);
        cardView.setClipToOutline(true);
        return cardView;
    }

    private View sectionHeader(String title) {
        if (TextUtils.isEmpty(title)) {
            View space = new View(activity);
            space.setLayoutParams(new LinearLayout.LayoutParams(1, dp(20)));
            return space;
        }
        TextView header = text(title.toUpperCase(), 13, TEXT_SECONDARY, false);
        header.setLetterSpacing(0.03f);
        header.setPadding(dp(16), dp(24), dp(16), dp(7));
        return header;
    }

    private View sectionFooter(String value) {
        TextView footer = text(value, 13, TEXT_SECONDARY, false);
        footer.setPadding(dp(16), dp(7), dp(16), 0);
        return footer;
    }

    private LinearLayout rowContainer(int minHeight) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(minHeight);
        row.setPadding(dp(16), dp(10), dp(14), dp(10));
        return row;
    }

    /** Hairline between rows, indented past the icon when the rows have one. */
    private View dividerView(boolean pastIcon) {
        View line = new View(activity);
        line.setBackgroundColor(DIVIDER);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                Math.max(1, Math.round(0.5f * density)));
        lp.leftMargin = pastIcon ? dp(16 + 32 + 12) : dp(16);
        line.setLayoutParams(lp);
        return line;
    }

    private RippleDrawable ripple() {
        return new RippleDrawable(ColorStateList.valueOf(PRESSED), null, new ColorDrawable(Color.WHITE));
    }

    private TextView text(String value, int sp, int color, boolean bold) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        return view;
    }

    private int dp(int value) {
        return Math.round(value * density);
    }

    // endregion

    /**
     * A small tab bar over a colorful page, in one of the two styles: lightweight is a frosted
     * pill with a soft sheen, full glass adds a bright, bent rim with colored fringes.
     */
    private static final class BarPreview extends View {
        private final boolean full;
        private final float density;
        private final Paint page = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint blob = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint sheen = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint rim = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fringe = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        BarPreview(Context context, boolean full) {
            super(context);
            this.full = full;
            this.density = context.getResources().getDisplayMetrics().density;
            rim.setStyle(Paint.Style.STROKE);
            fringe.setStyle(Paint.Style.STROKE);
            dot.setColor(0xCCFFFFFF);
            setClipToOutline(true);
            setOutlineProvider(new android.view.ViewOutlineProvider() {
                @Override
                public void getOutline(View view, android.graphics.Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), 10 * density);
                }
            });
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float w = getWidth(), h = getHeight();
            if (w <= 0 || h <= 0) return;
            // The page: album art colors.
            page.setShader(new LinearGradient(0, 0, w, h, 0xFF3A1C71, 0xFF0B0B0F, Shader.TileMode.CLAMP));
            canvas.drawRect(0, 0, w, h, page);
            blob.setColor(0xFFD76D77);
            canvas.drawCircle(w * 0.28f, h * 0.42f, h * 0.26f, blob);
            blob.setColor(0xFFFFAF7B);
            canvas.drawCircle(w * 0.74f, h * 0.50f, h * 0.22f, blob);

            float margin = 8 * density;
            float barH = Math.min(h * 0.42f, 30 * density);
            rect.set(margin, h - margin - barH, w - margin, h - margin);
            float r = barH / 2f;
            // Frosted: the page shows through as a soft wash of its colors.
            fill.setShader(new LinearGradient(rect.left, 0, rect.right, 0,
                    new int[]{0xFF4A2A55, 0xFF2A2030, 0xFF4F3A3A}, null, Shader.TileMode.CLAMP));
            fill.setAlpha(full ? 0xC8 : 0xE6);
            canvas.drawRoundRect(rect, r, r, fill);
            fill.setShader(null);
            fill.setAlpha(0xFF);
            sheen.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0x1FFFFFFF, 0x00FFFFFF,
                    Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, r, r, sheen);
            if (full) {
                // Colored fringes just inside the rim, then a bright lit edge.
                fringe.setStrokeWidth(2.5f * density);
                fringe.setShader(new LinearGradient(rect.left, 0, rect.right, 0,
                        new int[]{0x99FF4D6D, 0x4D5EB0FF, 0x4D7CFFB2, 0x99FFC94D},
                        null, Shader.TileMode.CLAMP));
                RectF inner = new RectF(rect);
                inner.inset(2.5f * density, 2.5f * density);
                canvas.drawRoundRect(inner, r - 2.5f * density, r - 2.5f * density, fringe);
                rim.setStrokeWidth(1.2f * density);
                rim.setShader(new LinearGradient(0, rect.top, 0, rect.bottom, 0xCCFFFFFF, 0x33FFFFFF,
                        Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, r, r, rim);
            }
            // Three tabs, the first one selected.
            float cy = rect.centerY();
            float step = rect.width() / 3f;
            fill.setColor(0x33FFFFFF);
            RectF sel = new RectF(rect.left + 3 * density, rect.top + 3 * density,
                    rect.left + step, rect.bottom - 3 * density);
            float sr = sel.height() / 2f;
            canvas.drawRoundRect(sel, sr, sr, fill);
            for (int i = 0; i < 3; i++) {
                canvas.drawCircle(rect.left + step * (i + 0.5f), cy, 3.5f * density, dot);
            }
        }
    }
}
