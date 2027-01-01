package app.southstar21.extension.chrome.bar;

import java.util.Arrays;

/** The color of the page behind the bar, for what it fades to there. Lines of text don't change it. */
final class PageColor {
    /** How many pixels of a copy are looked at. */
    private static final int SAMPLES = 121;
    /** How much of the way to a new color each copy goes. */
    private static final float STEP = 0.3f;
    /** Nearer than this, per channel, is the same color. */
    private static final int CLOSE = 4;

    private final int[] channel = new int[SAMPLES];
    private int color;

    /** Opaque, or 0 before anything was looked at. */
    int get() {
        return color;
    }

    void forget() {
        color = 0;
    }

    /** @return whether the color moved a little towards that of {@code pixels} and isn't there yet */
    boolean look(int[] pixels) {
        if (pixels.length == 0) return false;
        int target = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            for (int i = 0; i < SAMPLES; i++) {
                channel[i] = pixels[(int) ((long) i * pixels.length / SAMPLES)] >> shift & 0xFF;
            }
            Arrays.sort(channel);
            target |= channel[SAMPLES / 2] << shift;
        }
        if (color == 0 || close(color, target)) {
            color = target;
            return false;
        }
        int next = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = color >> shift & 0xFF, to = target >> shift & 0xFF;
            next |= Math.round(from + (to - from) * STEP) << shift;
        }
        color = next;
        return true;
    }

    private static boolean close(int a, int b) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)) >= CLOSE) return false;
        }
        return true;
    }
}
