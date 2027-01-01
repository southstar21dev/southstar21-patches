package app.southstar21.extension.chrome.bar;

/**
 * Whether anything of a web page would stay out of reach behind the bar, and what to do about it. All of a
 * page that scrolls can be moved out from behind the bar but its last lines, for which the bar gets out of the way,
 * and what the site keeps at the bottom of the screen. A page with something like that, or that doesn't scroll, gets
 * room for the bar instead. Plain numbers, in the page's own pixels; no Android in here.
 */
final class PageFit {
    /** So long a page has to be too short to scroll before it gets room: every page is, while it loads. */
    static final long SHORT_MS = 700;
    /** The bar leaves this near the page's end, and is back this far from it. */
    static final float END = 2f, NOT_END = 24f;
    private static final float SLACK = 1.5f;

    private long shortSince = -1;
    private boolean fits, ending, stuck;
    /** Something stays at the bottom while the page moves. */
    private boolean fixed;
    private float stuckAt;

    /** Another page. */
    void forget() {
        shortSince = -1;
        fits = ending = stuck = fixed = false;
    }

    /**
     * @param bar how high the bar is
     * @param now whether the page has the room now
     * @param whole whether the address bar is there, whose place a page gets as it scrolls: sizes only compare then
     */
    void look(PageScroll page, float bar, boolean now, boolean whole, long time) {
        if (whole) {
            boolean isShort = page.content <= page.height + (now ? bar : 0f) + SLACK;
            if (!isShort) {
                shortSince = -1;
                fits = false;
            } else if (shortSince < 0) {
                shortSince = time;
            } else if (time - shortSince >= SHORT_MS) {
                fits = true;
            }
        }
        if (stuck && Math.abs(page.y - stuckAt) > SLACK) stuck = false;
        boolean scrolls = page.content > page.height + SLACK;
        ending = scrolls && page.left() <= (ending ? NOT_END : END);
    }

    /** Too short, but not for long enough: {@link #look} has to be asked again. */
    boolean waits() {
        return shortSince >= 0 && !fits;
    }

    /** A finger pushed the page up at {@code y} and it didn't move: its own scrolling is off, as under many a cookie banner. */
    void pushed(PageScroll page) {
        if (ending || page.left() <= END) return;
        stuck = true;
        stuckAt = page.y;
    }

    void fixed() {
        fixed = true;
    }

    boolean needsRoom() {
        return fits || stuck || fixed;
    }

    /**
     * @param scrolled whether the address bar is scrolled away, and the room with it
     * @param room     whether the page has room for the bar otherwise, for whatever reason
     * @param blind    whether nobody can tell if something stays at the bottom, because the page isn't copied
     */
    boolean barLeaves(boolean scrolled, boolean room, boolean blind) {
        return ending && (scrolled || !room) || scrolled && (needsRoom() || blind);
    }
}
