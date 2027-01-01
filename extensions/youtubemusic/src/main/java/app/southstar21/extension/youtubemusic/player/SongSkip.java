package app.southstar21.extension.youtubemusic.player;

/**
 * What the song bar shows between a skip and the next song. While a song that isn't loaded yet
 * loads, YouTube Music's media session says paused (about a second, mostly going back): the bar's
 * button turned to play and back. And the new song's title takes a few tenths of a second, longer
 * on a slow phone: it's looked for more often until it's there.
 */
public final class SongSkip {
    /** How long a skipped to song may take to load before the session is believed again. */
    static final long LOADING_MS = 4000;
    /** How long the new title is looked for: skipping back can also start the same song over. */
    public static final long TITLE_MS = 1500;
    private static final long READ_MS = 500, READ_SOON_MS = 100;

    private long playingUntil, titleUntil;
    /** The session said paused since the skip: once it says playing, the new song does. */
    private boolean paused;

    /** To another song; {@code playing}: the one before was. */
    public void start(boolean playing, long now) {
        playingUntil = playing ? now + LOADING_MS : 0;
        titleUntil = now + TITLE_MS;
        paused = false;
    }

    /** Paused or played by hand: what the session says counts again. */
    public void toggled() {
        playingUntil = 0;
    }

    /** The new song's title is there. */
    public void titled() {
        titleUntil = 0;
    }

    /** Whether the button shows pause, where the session says {@code playing}. */
    public boolean playing(boolean playing, long now) {
        if (now >= playingUntil) return playing;
        if (!playing) paused = true;
        else if (paused) playingUntil = 0;
        return true;
    }

    /** How long until the session is read again. */
    public long readIn(long now) {
        return now < titleUntil ? READ_SOON_MS : READ_MS;
    }
}
