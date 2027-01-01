package app.southstar21.extension.shared.bar;

/**
 * Frames that aren't drawn because something in them was just laid out anew. Only a few in a row: with one that
 * changes every time, the app would never draw again.
 */
final class SkippedFrames {
    private static final int MOST = 2;
    private int inARow;

    /** Whether to skip this frame, with a reason to ({@code stale}) or without. */
    boolean skip(boolean stale) {
        if (stale && inARow < MOST) {
            inARow++;
            return true;
        }
        inARow = 0;
        return false;
    }
}
