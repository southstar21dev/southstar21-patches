package app.southstar21.extension.instagram.download;

import java.util.ArrayList;
import java.util.List;

/** One photo or video to save. */
final class Item {
    /** Wide enough in pixels for a preview on the sharpest screens. */
    private static final int PREVIEW_WIDTH = 320;
    /** The photo, or the video as one ready file. */
    final Rendition file;
    final boolean video;
    /** The video's separate picture and sound, when they are sharper than {@link #file}. */
    final Dash streams;
    /** The photo itself, or the picture a video shows before it plays. Null for a video without one. */
    final Rendition cover;
    /** The cover in a size for a small preview. */
    final Rendition small;
    /** The address of a video's sound alone. Null if it's only in the video, or there's none. */
    final String sound;
    /** A video known to have no sound. */
    final boolean silent;
    /** How long a video is, 0 if that's not known. */
    final int seconds;

    private Item(Rendition file, boolean video, Dash streams, List<Rendition> images, String sound, boolean silent,
                 int seconds) {
        this.file = file;
        this.video = video;
        this.streams = streams;
        cover = Rendition.best(images);
        small = Rendition.smallest(images, PREVIEW_WIDTH);
        this.sound = sound;
        this.silent = silent;
        this.seconds = seconds;
    }

    /** The size of what's saved: the sharper of the two for a video. */
    Rendition size() {
        return streams != null ? streams.video : file;
    }

    /**
     * What to save of one photo or video. {@code images} is the photo, or the video's cover;
     * {@code videos} is empty for a photo. Null if there's nothing to load.
     */
    static Item of(List<Rendition> images, List<Rendition> videos, String manifest) {
        return of(images, videos, manifest, null);
    }

    /** The same, with what Instagram says about sound: FALSE is none, null is not said. */
    static Item of(List<Rendition> images, List<Rendition> videos, String manifest, Boolean hasAudio) {
        if (videos.isEmpty() && manifest == null) {
            Rendition image = Rendition.best(images);
            return image == null ? null : new Item(image, false, null, images, null, false, 0);
        }
        Rendition ready = Rendition.best(videos);
        Dash streams = Dash.parse(manifest), all = Dash.read(manifest);
        boolean silent = Boolean.FALSE.equals(hasAudio) || all != null && !all.hasSound;
        if (streams != null && ready != null && streams.video.pixels() <= ready.pixels()) streams = null;
        if (ready == null && streams == null) return null;
        return new Item(ready, true, streams, images, silent || all == null ? null : all.audio, silent,
                Dash.seconds(manifest));
    }

    /** The file's name without its ending, e.g. "mira_C8xY2_3": who posted it, the post, and the page. */
    static String name(String user, String code, int page, int pages) {
        List<String> parts = new ArrayList<>();
        parts.add(clean(user, "instagram"));
        parts.add(clean(code, String.valueOf(System.currentTimeMillis())));
        if (pages > 1) parts.add(String.valueOf(page));
        return String.join("_", parts);
    }

    private static String clean(String s, String otherwise) {
        if (s == null) return otherwise;
        String cleaned = s.replaceAll("[^A-Za-z0-9._-]", "_");
        // A name that starts with a dot is hidden from the gallery.
        while (cleaned.startsWith(".")) cleaned = cleaned.substring(1);
        if (cleaned.length() > 60) cleaned = cleaned.substring(0, 60);
        return cleaned.isEmpty() ? otherwise : cleaned;
    }

    /** The ending for a photo of this type. Null for a type that isn't a photo. */
    static String imageEnding(String mime) {
        if (mime == null) return null;
        switch (mime) {
            case "image/jpeg":
            case "image/jpg":
                return "jpg";
            case "image/webp":
                return "webp";
            case "image/png":
                return "png";
            case "image/heic":
            case "image/heif":
                return "heic";
            case "image/avif":
                return "avif";
            case "image/gif":
                return "gif";
            default:
                return null;
        }
    }
}
