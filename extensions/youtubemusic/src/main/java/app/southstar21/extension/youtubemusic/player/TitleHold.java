package app.southstar21.extension.youtubemusic.player;

import android.view.View;

import java.lang.ref.WeakReference;

import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: a finger held on the full player's title does what YouTube Music's own tap on it does
 * right away, with Android's tick for a long press, instead of only once it's lifted.
 */
final class TitleHold {
    private static WeakReference<View> held = new WeakReference<>(null);

    private TitleHold() {
    }

    /** After a layout: listens on the title, or no longer. */
    static void apply(View root) {
        View title = held.get();
        if (!Settings.titleHold()) {
            if (title != null) {
                title.setOnLongClickListener(null);
                title.setLongClickable(false);
                held.clear();
            }
            return;
        }
        View song = AlbumArt.find(root, PlayerTweaksPatch.currentSongId);
        View found = song == null ? null : AlbumArt.find(song, PlayerTweaksPatch.titleId);
        // One YouTube Music listens to holds on itself is left alone.
        if (found == null || found == title || found.isLongClickable()) return;
        held = new WeakReference<>(found);
        // Android gives the tick for a hold that's taken, and drops the click of the finger lifting.
        found.setOnLongClickListener(view -> view.isClickable() && AlbumFromTitle.asHeld(view::performClick));
    }
}
