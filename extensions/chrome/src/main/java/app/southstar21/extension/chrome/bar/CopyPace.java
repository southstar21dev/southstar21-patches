package app.southstar21.extension.chrome.bar;

/**
 * How often the page behind the glass is copied. Chrome doesn't tell when a page has drawn, so a copy that
 * looks different from the one before is what shows that it moves: every frame then, and only now and
 * then once it rests.
 */
final class CopyPace {
    /** After the last change, or a touch, copies go on every frame for this long. */
    static final long AWAKE_MS = 400;
    /** Between two copies of a page that rests. */
    static final long REST_MS = 500;

    private long awakeUntil;
    private long last = Long.MIN_VALUE / 2;

    /** A finger is on the page: it may move with the next frame. */
    void wake(long now) {
        awakeUntil = now + AWAKE_MS;
    }

    void copied(long now, boolean changed) {
        last = now;
        if (changed) wake(now);
    }

    /** How long until the next copy, in ms: 0 for the next frame. */
    long untilNext(long now) {
        return now < awakeUntil ? 0 : Math.max(0, last + REST_MS - now);
    }
}
