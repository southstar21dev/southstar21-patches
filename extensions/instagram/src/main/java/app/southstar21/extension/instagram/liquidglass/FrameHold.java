package app.southstar21.extension.instagram.liquidglass;

/**
 * Decides whether a frame whose layout just changed is held back (a pre-draw listener returning
 * false), so the old layout isn't drawn. A reel opening moves things for a frame or two. A fight
 * over a margin with the app, or another patch, moves them on every frame, and holding those
 * froze the whole window (#188). So at most {@link #IN_A_ROW} frames in a row are held, and
 * {@link #IN_ALL} until the layout has stayed put for {@link #CALM} frames.
 */
final class FrameHold {
    static final int IN_A_ROW = 2;
    static final int IN_ALL = 6;
    static final int CALM = 3;

    private long frame = Long.MIN_VALUE;
    private boolean held;
    private int inARow, inAll, calm;

    /**
     * @param frame the frame's time: asked twice about one frame, the second answer changes
     *              nothing that was counted for the first
     * @return whether to hold this frame back
     */
    boolean hold(boolean relaidOut, long frame) {
        if (frame == this.frame) {
            // Already held: it isn't drawn, whatever a second call finds.
            if (held || !relaidOut) return held;
            calm = 0;
        } else {
            this.frame = frame;
            // The last frame was drawn.
            if (!held) inARow = 0;
            held = false;
            if (!relaidOut) {
                if (++calm >= CALM) inAll = 0;
                return false;
            }
            calm = 0;
        }
        if (inARow >= IN_A_ROW || inAll >= IN_ALL) return false;
        inARow++;
        inAll++;
        held = true;
        return true;
    }
}
