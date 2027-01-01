package app.southstar21.extension.youtubemusic.player;

/**
 * The light behind the album art: how it drifts, and its small picture made from the cover's colors.
 * Without Android types, for the tests.
 */
final class LightDrift {
    /** The cover is boiled down to this many colors each way. */
    static final int GRID = 5;
    /** The picture's width and height. */
    static final int SIZE = 64;
    /** A whole number of every turn below, in seconds: the time starts over there without a jump. */
    static final float ROUND = 180f;

    /** Seconds the light has drifted, and how fast it goes now: 1 while playing, 0 at rest. */
    private float time, speed;

    /** Moves it on. It picks up and comes to rest over about a second. */
    void step(boolean playing, float seconds) {
        float dt = Math.max(0f, Math.min(0.1f, seconds));
        speed += ((playing ? 1f : 0f) - speed) * (1f - (float) Math.exp(-dt / 0.35f));
        if (!playing && speed < 0.02f) speed = 0f;
        time = (time + dt * speed) % ROUND;
    }

    boolean moving() {
        return speed > 0f;
    }

    void halt() {
        speed = 0f;
    }

    float time() {
        return time;
    }

    /** From 0 to 1 with a slow start and a slow end. */
    static float ease(float t) {
        float x = Math.max(0f, Math.min(1f, t));
        return x * x * (3f - 2f * x);
    }

    /** How far the first or the second of the two pictures is turned, in degrees: they turn against each other. */
    float angle(int which) {
        return which == 0 ? time * 360f / 30f : 180f - time * 360f / 45f;
    }

    /** How far off the cover's middle it is, against the cover's width. */
    float x(int which) {
        return 0.09f * (float) Math.cos(2 * Math.PI * time / 20 + which * Math.PI);
    }

    float y(int which) {
        return 0.11f * (float) Math.sin(2 * Math.PI * time / 18 + which * Math.PI);
    }

    /** Its size, breathing a little. */
    float scale(int which) {
        return 1f + 0.06f * (float) Math.sin(2 * Math.PI * time / 15 + which * Math.PI);
    }

    /** The average of each part of a square picture of {@code size} pixels each way, as light. */
    static int[] colors(int[] pixels, int size) {
        int[] colors = new int[GRID * GRID];
        for (int row = 0; row < GRID; row++) {
            for (int column = 0; column < GRID; column++) {
                int top = row * size / GRID, bottom = (row + 1) * size / GRID;
                int left = column * size / GRID, right = (column + 1) * size / GRID;
                int r = 0, g = 0, b = 0;
                for (int y = top; y < bottom; y++) {
                    for (int x = left; x < right; x++) {
                        int c = pixels[y * size + x];
                        r += c >> 16 & 0xFF;
                        g += c >> 8 & 0xFF;
                        b += c & 0xFF;
                    }
                }
                int count = Math.max(1, (bottom - top) * (right - left));
                colors[row * GRID + column] = lit(r / count, g / count, b / count);
            }
        }
        return colors;
    }

    /** A color as light: fuller, neither too dark to show nor too bright for white text over it. */
    static int lit(int r, int g, int b) {
        float gray = (r + g + b) / 3f;
        float red = gray + (r - gray) * 1.35f, green = gray + (g - gray) * 1.35f, blue = gray + (b - gray) * 1.35f;
        float most = Math.max(1f, Math.max(red, Math.max(green, blue)));
        float scale = Math.max(90f, Math.min(200f, most)) / most;
        return 0xFF000000 | channel(red * scale) << 16 | channel(green * scale) << 8 | channel(blue * scale);
    }

    private static int channel(float value) {
        return Math.max(0, Math.min(255, Math.round(value)));
    }

    /** The colors flowing into each other in a round picture that fades to nothing before its edge. */
    static int[] picture(int[] colors) {
        int[] picture = new int[SIZE * SIZE];
        float middle = (SIZE - 1) / 2f;
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                float distance = (float) Math.hypot(x - middle, y - middle) / middle;
                // Still bright where the album art ends, about halfway out.
                int alpha = Math.round(255 * smooth(Math.max(0f, Math.min(1f, 1.6f * (1f - distance)))));
                picture[y * SIZE + x] = alpha << 24 | at(colors, x / (float) (SIZE - 1), y / (float) (SIZE - 1));
            }
        }
        return picture;
    }

    private static int at(int[] colors, float x, float y) {
        float column = x * (GRID - 1), row = y * (GRID - 1);
        int left = Math.min(GRID - 2, (int) column), top = Math.min(GRID - 2, (int) row);
        float right = smooth(column - left), down = smooth(row - top);
        int upper = mix(colors[top * GRID + left], colors[top * GRID + left + 1], right);
        int lower = mix(colors[(top + 1) * GRID + left], colors[(top + 1) * GRID + left + 1], right);
        return mix(upper, lower, down);
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    /** Between two colors, without their alpha. */
    private static int mix(int a, int b, float t) {
        int color = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 0xFF, to = b >> shift & 0xFF;
            color |= Math.round(from + (to - from) * t) << shift;
        }
        return color;
    }
}
