package app.southstar21.extension.chrome.bar;

import java.util.Arrays;

/**
 * Finds out whether a site keeps something at the bottom of the screen, a bar of its own or a cookie banner,
 * from the copies made for the glass: while the page moves, such a thing doesn't. No Android in here.
 */
final class StillBottom {
    /** How far the page has to move from one copy to the next to count, in its own pixels. */
    static final float STEP = 10f;
    /** After so many of those, the pixels that never changed are something that stays. */
    static final int STEPS = 5;
    /** A copy can show the page as it was a moment ago. One that differs above the bar is new, or else it has to be this much later. */
    static final long LATER_MS = 150;
    /** So many have to, along the edges of what is drawn: plain ground looks the same wherever the page is. */
    static final int ENOUGH = 24;
    /** From one row to the next, the brightness has to change by this much for an edge. */
    private static final int EDGE = 28;
    /** So much a pixel may differ, per channel. */
    private static final int ALIKE = 10;

    private int[] first = new int[0];
    private boolean[] still = new boolean[0];
    private int width, steps;
    private float last;
    private long lastAt;
    /** What was above it in the last copy that counted. */
    private int[] above = new int[0];

    void forget() {
        first = new int[0];
        still = new boolean[0];
        steps = 0;
    }

    /**
     * Another copy of what is behind the bar.
     *
     * @param pixels the copy, {@code width} wide
     * @param from   the first row behind the bar
     * @param y      how far the page is scrolled
     * @param now    in ms
     * @return whether something stays there
     */
    boolean look(int[] pixels, int width, int from, float y, long now) {
        int start = Math.max(0, from) * width, size = pixels.length - start;
        if (width <= 0 || size < 2 * width) return false;
        if (first.length != size || this.width != width) {
            begin(pixels, width, start, size, y, now);
            return false;
        }
        if (Math.abs(y - last) < STEP || now - lastAt < LATER_MS && !movedAbove(pixels, start)) return false;
        last = y;
        lastAt = now;
        above = Arrays.copyOf(pixels, start);
        int left = 0;
        for (int i = 0; i < size; i++) {
            if (!still[i]) continue;
            // Both sides of the edge: the lighter one alone is found again anywhere on the page.
            if (alike(first[i], pixels[start + i]) && alike(first[i - width], pixels[start + i - width])) left++;
            else still[i] = false;
        }
        if (++steps < STEPS && left >= ENOUGH) return false;
        boolean found = left >= ENOUGH;
        // From here on anew: what stays may have come only now.
        begin(pixels, width, start, size, y, now);
        return found;
    }

    private void begin(int[] pixels, int width, int start, int size, float y, long now) {
        if (first.length != size) {
            first = new int[size];
            still = new boolean[size];
        }
        this.width = width;
        System.arraycopy(pixels, start, first, 0, size);
        for (int i = 0; i < size; i++) still[i] = i >= width && Math.abs(light(first[i]) - light(first[i - width])) >= EDGE;
        steps = 0;
        last = y;
        lastAt = now;
        above = Arrays.copyOf(pixels, start);
    }

    private boolean movedAbove(int[] pixels, int start) {
        if (above.length != start) return true;
        int moved = 0;
        for (int i = 0; i < start; i++) if (!alike(above[i], pixels[i]) && ++moved >= ENOUGH) return true;
        return false;
    }

    private static int light(int color) {
        return ((color >> 16 & 0xFF) * 3 + (color >> 8 & 0xFF) * 6 + (color & 0xFF)) / 10;
    }

    private static boolean alike(int a, int b) {
        for (int shift = 0; shift <= 16; shift += 8) {
            if (Math.abs((a >> shift & 0xFF) - (b >> shift & 0xFF)) > ALIKE) return false;
        }
        return true;
    }
}
