package app.southstar21.extension.youtubemusic.library;

import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Library tweaks. Search in downloads: YouTube Music can search your downloads itself (a
 * Downloads tab in search, from an index of the downloads kept on the phone), behind a server
 * setting that's off for most accounts. The patch passes that setting through here.
 */
@SuppressWarnings("unused")
public final class LibraryTweaksPatch {
    private LibraryTweaksPatch() {
    }

    /** The patch makes this return true. */
    public static boolean isIncluded() {
        return false;
    }

    /** Called by the patch with the server's setting for searching downloads. */
    public static boolean searchDownloads(boolean original) {
        try {
            if (!isIncluded()) return original;
            return original || Settings.searchDownloads();
        } catch (Throwable t) {
            return original;
        }
    }
}
