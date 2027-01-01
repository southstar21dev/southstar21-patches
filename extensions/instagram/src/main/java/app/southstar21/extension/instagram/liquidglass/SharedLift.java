package app.southstar21.extension.instagram.liquidglass;

/**
 * Our part of a lift when another patch set raises the same seek bar over the bar.
 * HushGram's Run Reels behind the tab bar moves it by a fixed amount, scrolling a view or, as soon
 * as that view holds a scroll that isn't its own, translating it. Each frame both sides then undid
 * what the other had just written, and the seek bar jumped up and down (#193). Here only what the
 * other side leaves missing is added, so the two settle. The caption is held by ReelsBlur alone (#246).
 */
final class SharedLift {
    private SharedLift() {
    }

    /**
     * @param need  how far up it has to be in all (px)
     * @param total how far up it is now, by everyone together
     * @param ours  the part of {@code total} written here last
     * @return the part to write now: what the others leave missing, never less than nothing
     */
    static int own(int need, int total, int ours) {
        return Math.max(0, need - (total - ours));
    }
}
