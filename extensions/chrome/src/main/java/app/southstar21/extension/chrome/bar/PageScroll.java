package app.southstar21.extension.chrome.bar;

/** How far a web page is scrolled and how high it is, in its own pixels ({@code scale} is how far it is zoomed in). */
public final class PageScroll {
    final float y, scale, content, height;

    /**
     * @param content the page's whole height, at least {@code height}
     * @param height  how much of it is on screen
     */
    public PageScroll(float y, float scale, float content, float height) {
        this.y = y;
        this.scale = scale;
        this.content = content;
        this.height = height;
    }

    PageScroll at(float y) {
        return new PageScroll(y, scale, content, height);
    }

    /** How much of the page is still below the screen. */
    float left() {
        return content - y - height;
    }
}
