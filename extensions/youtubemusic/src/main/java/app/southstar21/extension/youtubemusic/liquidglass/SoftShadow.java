package app.southstar21.extension.youtubemusic.liquidglass;

/**
 * The steps of Lightweight glass's painted shadow: shapes stacked from the furthest one in, each a bit
 * smaller and higher than the one before. Three are enough while it's faint. Stronger, their edges show
 * as rings, so it takes finer steps to the same reach.
 */
final class SoftShadow {
    private SoftShadow() {
    }

    /** How far the furthest shape reaches, in the same unit as {@link #offset}. */
    static final float REACH = 3f;
    private static final int COARSE = 3, FINE = 9;

    /** How many shapes, for the style's {@code strength} (0 to 1, 0.5 is the normal look). */
    static int steps(float strength) {
        return strength > 0.5f ? FINE : COARSE;
    }

    /** How far down shape {@code i} of {@code steps} (1 is the closest) goes, dp. It grows by half of that. */
    static float offset(int i, int steps) {
        return REACH * i / steps;
    }

    /** Shape {@code i}'s own alpha (0 to 255), where {@code alpha} is the closest shape's with three steps. */
    static int alpha(int i, int steps, int alpha) {
        if (steps == COARSE) return Math.min(255, alpha / i);
        float here = seen(i, steps, alpha), behind = i == steps ? 0f : seen(i + 1, steps, alpha);
        return Math.round(255 * (1f - (1f - here) / (1f - behind)));
    }

    /** How dark the stack is where shape {@code i} is the closest one that still reaches: 0 to 1. */
    private static float seen(int i, int steps, int alpha) {
        double left = 1 - (i - 0.5) / steps;
        return (float) Math.min(0.9, 2.35 * alpha / 255 * left * Math.sqrt(left));
    }
}
