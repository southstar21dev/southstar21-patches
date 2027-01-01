package app.southstar21.extension.instagram.compat;

/**
 * Whether HushGram or Piko already shows a download button of its own in a place. Ours stays away
 * there until it's switched on by hand, so a post never gets two buttons without anyone asking.
 */
public final class DownloadButtons {
    private DownloadButtons() {
    }

    public static boolean theirsInFeed() {
        return hushGram("videoDownload", "hushgram_feed_download_button")
                || piko("feedDownloadButton", "feed_download_button");
    }

    public static boolean theirsInReels() {
        return hushGram("reelDownload", "hushgram_reel_download_button")
                || piko("reelDownloadButton", "reel_download_button");
    }

    private static boolean hushGram(String patch, String key) {
        return HushGram.installed() && HushGram.inBuild(patch) && HushGram.bool(key, false) && !HushGram.paused();
    }

    /** Piko's buttons are on until they're switched off. */
    private static boolean piko(String patch, String key) {
        return Piko.installed() && Piko.inBuild(patch) && Piko.bool(key, true);
    }
}
