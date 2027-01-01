package app.southstar21.extension.youtubemusic.liquidglass;

import app.southstar21.extension.youtubemusic.player.PlayerTweaksPatch;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * The docked player: while something plays, the mini player shrinks to its round album art,
 * standing alone in the tab bar's row right of the tabs, and the tab bar narrows to make room.
 * A glass bar above them shows the title and artist with previous, play/pause and next.
 * <p>
 * The tab bar ({@link LiquidGlassController}) and the mini player ({@link MiniPlayerGlass})
 * share the layout through these fields. Both run on the main thread.
 */
final class Dock {
    /** The docked player's width: the album art standing alone, 56dp with 4dp around it. */
    static final int WIDTH_DP = 64;
    /** Between the tab bar and the capsule. */
    static final int GAP_DP = 8;
    /** Space between the glass and the top of YouTube Music's mini player (68dp tall). */
    static final int TOP_INSET_DP = 4;

    /**
     * The docked glass is always 64dp tall and sits in the middle of the bar's pill: how far below the pill's
     * top it starts, in dp. Less than 0 where the look made the pill lower than that.
     */
    static float belowPillTopDp(int barHeightDp) {
        return (barHeightDp - WIDTH_DP) / 2f;
    }

    /** From the bar's pill up to the song bar, in dp, as the settings have the docked player now. */
    static float songGapDp(int barHeightDp) {
        return songGapDp(barHeightDp, widthDp() == 0 ? 0f : 1f);
    }

    /**
     * @param beside how much of the album art stands beside the bar, 0 to 1: on a lower bar it is the taller
     *               one, and the song bar keeps its gap to that
     */
    static float songGapDp(int barHeightDp, float beside) {
        return MiniPlayerGlass.CHIP_GAP_DP + beside * Math.max(0f, -belowPillTopDp(barHeightDp));
    }

    /**
     * The player rests in the tab bar's row: set when WatchWhileLayout last measured the player
     * with the docked height (see {@link LiquidGlassNavBarPatch#miniPlayerHeight}).
     */
    static boolean resting;
    /** A mini player is on screen (the player isn't hidden), so the tab bar makes room for it. */
    static boolean playerShown;
    /** The tab bar's top padding: the pill starts this far below the bar's top. */
    static int barPadTop;
    /** From the screen's right edge to the right end of the capsule, in px (-1 before the bar is laid out). */
    static int rightInset = -1;
    /** From the screen's left edge to the tab bar's pill, in px. */
    static int leftInset;
    /** The capsule's glass on screen, while {@link #capsuleShown}. */
    static final android.graphics.RectF capsule = new android.graphics.RectF();
    static boolean capsuleShown;
    /** Where the cover and its ring are on screen: the capsule at rest, and with the cover as the player opens. */
    static final android.graphics.RectF cover = new android.graphics.RectF();
    /** The glass bar's top on screen while it shows, else {@link Integer#MAX_VALUE}. */
    static int songBarTop = Integer.MAX_VALUE;

    /**
     * The docked player is on its way out (its page slides down from its rest): in Jelly mode it
     * melts back into the bar then, instead of once it's gone.
     */
    static boolean leaving;
    /** A finger pulls the docked player down, or pulled it off the screen: it goes without melting. */
    static boolean pulled;
    /** How much of the mini player shows: 1 at rest, 0 once the player's own page is over the app's. */
    static float shown = 1f;

    /** What's left of anything of ours that lies over the app's page: nothing where the player covers it. */
    static float underPlayer() {
        return playerShown ? Math.max(0f, Math.min(1f, shown)) : 1f;
    }

    /** Jelly mode's motion of the docked player, while a glass tab bar is up. */
    static DockJelly jelly;

    /**
     * Whether the bar is hidden or on its way down as the player opens. Off its place with the
     * player's page down isn't: YouTube Music leaves it there for a moment after closing the player.
     */
    static boolean away(android.view.View bar) {
        return bar.getVisibility() != android.view.View.VISIBLE
                || bar.getTranslationY() != 0f && !pageDown;
    }

    /** The player's page is where it rests or below: no part of the open player shows. */
    static boolean pageDown;

    /** Where the player's page is: 1 at rest, 0 with the player open. */
    static float slide = 1f;

    /** The jelly's motion while it runs, else null. */
    static DockJelly melting() {
        return jelly != null && jelly.active() ? jelly : null;
    }

    private Dock() {
    }

    /**
     * The docked player's width now: none while Player tweaks hides the album art, or while it's in
     * the song bar, so the tab bar keeps the whole row and the glass bar above is the mini player.
     */
    static int widthDp() {
        return PlayerTweaksPatch.miniCoverHidden() || Settings.barSongArt() ? 0 : WIDTH_DP;
    }

    /** The gap between the tab bar and the docked player now (none without the album art). */
    static int gapDp() {
        return widthDp() == 0 ? 0 : GAP_DP;
    }

    /** The album art is in the song bar, left of the title, and the tab bar keeps the whole row. */
    static boolean artInBar() {
        return Settings.barSongArt() && !PlayerTweaksPatch.miniCoverHidden();
    }

    /** How far the song bar goes past each end of the tab bar's row, in px: next to a narrow bar, for the title. */
    static int songPast;
}
