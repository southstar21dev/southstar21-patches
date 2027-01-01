package app.southstar21.extension.reddit.bar;

import android.util.Log;

import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.reddit.Bridge;
import app.southstar21.extension.reddit.RedditHooks;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.BooleanSetting;

/**
 * The page beside a bar that stands at the side of a wide screen: the screen with Reddit's bar and the pages over it
 * keeps that much free at its start. Its background is under both.
 */
@SuppressWarnings("unused")
public final class PageSide {
    static final BooleanSetting ON = new BooleanSetting("reddit_bar_at_side",
            "Bar at the side", "On a wide screen the bar stands at the side, with the page beside it.", false, false)
            .help("On a tablet or an unfolded phone, the floating bar stands upright at the edge of the screen. It covers nothing there, so it doesn't shrink or hide while you scroll. Folded, the bar is at the bottom again. The Material 3 Expressive bars stay at the bottom.")
            .preview(SideDemo::new)
            .appliesWhen(() -> !BarSettings.expressiveChosen());

    /** What the bar takes, a Compose state of a Float in dp. Null as long as this start has no bar of ours. */
    private static Object beside;
    /** Reddit's modifiers with ours in them. There are one or two. */
    private static final Map<Object, Object> ours = new HashMap<>();
    private static float oursFor;
    private static final int MOST = 16;

    private PageSide() {
    }

    /** Returns true once the patch has found that screen. */
    public static boolean isIncluded() {
        return false;
    }

    /** Before Reddit composes anything: a state made during that couldn't be read outside of it yet. */
    static void prepare() {
        if (beside == null && isIncluded()) beside = Bridge.newState(0f);
    }

    static boolean wanted() {
        return beside != null && ON.get();
    }

    static void set(float dp) {
        if (beside != null && (Float) Bridge.readState(beside) != dp) Bridge.writeState(beside, dp);
    }

    /**
     * The modifier of that screen, while it's composed: composed again for another width. The same for the same one, or
     * Compose would lay it out anew each time.
     */
    public static Object modifier(Object given) {
        if (beside == null || given == null) return given;
        try {
            float dp = (Float) Bridge.readState(beside);
            if (dp <= 0f) return given;
            if (oursFor != dp || ours.size() >= MOST) {
                ours.clear();
                oursFor = dp;
            }
            Object known = ours.get(given);
            if (known != null) return known;
            known = Bridge.padded(given, Bridge.startPadding(dp));
            ours.put(given, known);
            return known;
        } catch (Throwable t) {
            Log.e(RedditHooks.TAG, "The page can't go beside the bar", t);
            return given;
        }
    }
}
