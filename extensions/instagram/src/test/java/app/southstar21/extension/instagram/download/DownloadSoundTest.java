package app.southstar21.extension.instagram.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

public class DownloadSoundTest {
    private static final List<Rendition> NONE = Collections.emptyList();
    private static final List<Rendition> READY =
            Collections.singletonList(new Rendition("https://cdn.example/ready", 720, 1280));

    private static String representation(String mime, String codecs, String url) {
        return "<Representation mimeType=\"" + mime + "\" codecs=\"" + codecs + "\" width=\"1080\" height=\"1920\""
                + " bandwidth=\"100\"><BaseURL>https://cdn.example/" + url + "</BaseURL></Representation>";
    }

    private static Item item(Boolean hasAudio, String... representations) {
        String manifest = "<MPD><Period><AdaptationSet>" + String.join("", representations)
                + "</AdaptationSet></Period></MPD>";
        return Item.of(NONE, READY, manifest, hasAudio);
    }

    @Test
    public void theSoundsOwnStreamIsKeptWhenThePictureCantBeJoined() {
        Item item = item(null, representation("video/mp4", "vp09.00.40.08", "v"),
                representation("audio/mp4", "mp4a.40.2", "a"));
        assertNull(item.streams);
        assertEquals("https://cdn.example/a", item.sound);
        assertFalse(item.silent);
    }

    @Test
    public void aVideoWithoutSoundIsKnown() {
        assertTrue(item(null, representation("video/mp4", "avc1.640028", "v")).silent);
        assertTrue(item(null, representation("video/mp4", "vp09.00.40.08", "v")).silent);
        Item told = item(Boolean.FALSE, representation("audio/mp4", "mp4a.40.2", "a"),
                representation("video/mp4", "avc1.640028", "v"));
        assertTrue(told.silent);
        assertNull(told.sound);
        Item noManifest = Item.of(NONE, READY, null, Boolean.FALSE);
        assertTrue(noManifest.silent);
        assertFalse(Item.of(NONE, READY, null, null).silent);
        assertFalse(Item.of(NONE, READY, "<MPD></MPD>", Boolean.TRUE).silent);
    }

    @Test
    public void timesBelowZeroMoveTogether() {
        assertEquals(-114_700, Downloader.start(0, -114_700));
        assertEquals(-20, Downloader.start(-20, -10));
        assertEquals(0, Downloader.start(0, 0));
        assertEquals(0, Downloader.start(5_000, 9_000));
    }

    @Test
    public void whatHappenedIsSaid() {
        assertEquals(Job.Why.NO_SOUND, Job.Why.of(new Downloader.NoSound("")));
        assertEquals(Job.Why.REFUSED, Job.Why.of(new Downloader.Refused(403)));
        assertEquals(Job.Why.NETWORK, Job.Why.of(new UnknownHostException("cdn")));
        assertEquals(Job.Why.NETWORK, Job.Why.of(new SocketTimeoutException()));
        assertEquals(Job.Why.NETWORK, Job.Why.of(new IOException("Cut off at 3 of 9")));
        assertEquals(Job.Why.FULL, Job.Why.of(new IOException("write failed: ENOSPC (No space left on device)")));
        assertEquals(Job.Why.GALLERY, Job.Why.of(new IOException("The gallery refused the file")));
        assertEquals(Job.Why.FILE, Job.Why.of(new IOException("No video/ stream in an empty file")));
        assertEquals(Job.Why.FILE, Job.Why.of(new IllegalStateException()));
        assertNotNull(Job.Why.of(new IOException()).words);
    }
}
