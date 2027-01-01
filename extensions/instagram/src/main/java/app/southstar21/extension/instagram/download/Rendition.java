package app.southstar21.extension.instagram.download;

import java.util.List;

/** One version of a photo or video, as Instagram lists it: its address and size in pixels. */
final class Rendition {
    final String url;
    final int width, height;

    Rendition(String url, int width, int height) {
        this.url = url;
        this.width = width;
        this.height = height;
    }

    long pixels() {
        return (long) Math.max(0, width) * Math.max(0, height);
    }

    /** The one with the most pixels, the first of equals: Instagram lists its preferred one first. */
    static Rendition best(List<Rendition> all) {
        Rendition best = null;
        for (Rendition r : all) {
            if (r == null || !usable(r.url)) continue;
            if (best == null || r.pixels() > best.pixels()) best = r;
        }
        return best;
    }

    /** The one with the fewest pixels that's at least {@code width} wide, or the best if none is. */
    static Rendition smallest(List<Rendition> all, int width) {
        Rendition small = null;
        for (Rendition r : all) {
            if (r == null || !usable(r.url) || r.width < width) continue;
            if (small == null || r.pixels() < small.pixels()) small = r;
        }
        return small != null ? small : best(all);
    }

    /** Only Instagram's encrypted addresses are ever loaded. */
    static boolean usable(String url) {
        return url != null && url.regionMatches(true, 0, "https://", 0, 8) && url.length() > 8;
    }
}
