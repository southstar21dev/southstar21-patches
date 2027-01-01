package app.southstar21.extension.instagram.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class DownloadPickTest {
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    private static final List<Rendition> NONE = Collections.emptyList();

    private static Rendition r(String name, int w, int h) {
        return new Rendition("https://example.com/" + name, w, h);
    }

    private static String manifest(String... representations) {
        return "<?xml version=\"1.0\"?><MPD xmlns=\"urn:mpeg:dash:schema:mpd:2011\"><Period>"
                + String.join("", representations) + "</Period></MPD>";
    }

    private static String video(String name, String codecs, int w, int h, int rate) {
        return "<AdaptationSet contentType=\"video\"><Representation mimeType=\"video/mp4\" codecs=\"" + codecs
                + "\" width=\"" + w + "\" height=\"" + h + "\" bandwidth=\"" + rate + "\"><BaseURL>https://example.com/"
                + name + "?a=1&amp;b=2</BaseURL></Representation></AdaptationSet>";
    }

    private static String audio(String name, String codecs, int rate) {
        return "<AdaptationSet contentType=\"audio\"><Representation mimeType=\"audio/mp4\" codecs=\"" + codecs
                + "\" bandwidth=\"" + rate + "\"><BaseURL>https://example.com/" + name
                + "</BaseURL></Representation></AdaptationSet>";
    }

    @Test
    public void takesTheLargestPhoto() {
        Rendition large = r("large", 1440, 1800);
        assertSame(large, Rendition.best(Arrays.asList(r("small", 640, 800), large, r("square", 1080, 1080))));
    }

    @Test
    public void keepsInstagramsOrderAmongEquals() {
        Rendition first = r("a", 1080, 1350);
        assertSame(first, Rendition.best(Arrays.asList(first, r("b", 1080, 1350))));
        // Without any sizes too.
        Rendition unknown = r("c", 0, 0);
        assertSame(unknown, Rendition.best(Arrays.asList(unknown, r("d", 0, 0))));
    }

    @Test
    public void onlyLoadsSecureAddresses() {
        assertNull(Rendition.best(Arrays.asList(new Rendition("http://example.com/a", 9, 9), new Rendition(null, 9, 9),
                new Rendition("file:///data/a", 9, 9), new Rendition("https://", 9, 9), null)));
    }

    @Test
    public void aPhotoIsAPhoto() {
        Item item = Item.of(Collections.singletonList(r("p", 1080, 1350)), NONE, null);
        assertFalse(item.video);
        assertNull(item.streams);
        assertNull(Item.of(NONE, NONE, null));
    }

    @Test
    public void takesSharperStreamsOverTheReadyFile() {
        String m = manifest(video("sd", "avc1.4d401f", 720, 1280, 900), video("hd", "hvc1.1.6.L120", 1080, 1920, 2500),
                audio("low", "mp4a.40.5", 48), audio("high", "mp4a.40.2", 128));
        Item item = Item.of(NONE, Collections.singletonList(r("ready", 720, 1280)), m);
        assertTrue(item.video);
        assertEquals("https://example.com/hd?a=1&b=2", item.streams.video.url);
        assertEquals("https://example.com/high", item.streams.audio);
        assertEquals("https://example.com/ready", item.file.url);
    }

    @Test
    public void keepsTheReadyFileWhenStreamsAreNoSharper() {
        String m = manifest(video("hd", "avc1.640028", 720, 1280, 2500), audio("a", "mp4a.40.2", 128));
        assertNull(Item.of(NONE, Collections.singletonList(r("ready", 720, 1280)), m).streams);
    }

    @Test
    public void skipsStreamsAPhoneCantJoin() {
        String m = manifest(video("vp9", "vp09.00.40.08", 1080, 1920, 3000), video("av1", "av01.0.08M", 1440, 2560, 3000),
                video("avc", "avc1.640028", 720, 1280, 1500), audio("a", "mp4a.40.2", 128));
        assertEquals(720, Dash.parse(m).video.width);
        assertNull(Dash.parse(manifest(video("vp9", "vp09.00.40.08", 1080, 1920, 3000), audio("a", "mp4a.40.2", 9))));
    }

    @Test
    public void neverSavesAVideoWithItsSoundMissing() {
        assertNull(Dash.parse(manifest(video("hd", "avc1.640028", 1080, 1920, 2500), audio("x", "mp4a.40.42", 128))));
        assertNull(Dash.parse(manifest(video("hd", "avc1.640028", 1080, 1920, 2500), audio("o", "opus", 128))));
        // A video that has none is fine.
        Dash silent = Dash.parse(manifest(video("hd", "avc1.640028", 1080, 1920, 2500)));
        assertNotNull(silent);
        assertNull(silent.audio);
    }

    @Test
    public void brokenManifestsAreIgnored() {
        assertNull(Dash.parse(null));
        assertNull(Dash.parse(""));
        assertNull(Dash.parse("not xml"));
        assertNull(Dash.parse("<MPD><Period>"));
        assertNull(Dash.parse("<!DOCTYPE a [<!ENTITY x SYSTEM \"file:///etc/hosts\">]>" + manifest()));
        Item item = Item.of(NONE, Collections.singletonList(r("ready", 720, 1280)), "<MPD>");
        assertEquals("https://example.com/ready", item.file.url);
        assertNull(Item.of(NONE, NONE, "<MPD>"));
    }

    @Test
    public void namesFilesAfterThePost() {
        assertEquals("mira.hale_C8xY2", Item.name("mira.hale", "C8xY2", 1, 1));
        assertEquals("mira_C8xY2_3", Item.name("mira", "C8xY2", 3, 10));
        assertEquals("a_b_c_d", Item.name("a/b", "c:d", 1, 1));
        assertTrue(Item.name("..hidden", "x", 1, 1).startsWith("hidden"));
        assertTrue(Item.name(null, null, 1, 1).startsWith("instagram_"));
    }

    @Test
    public void knowsPhotosFromErrorPages() {
        assertEquals("jpg", Item.imageEnding("image/jpeg"));
        assertEquals("heic", Item.imageEnding("image/heic"));
        assertNull(Item.imageEnding("text/html"));
        assertNull(Item.imageEnding(null));
    }

    @Test
    public void aCutOffFileFails() throws IOException {
        byte[] data = new byte[200_000];
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Downloader.copy(new ByteArrayInputStream(data), out, data.length, null);
        assertEquals(data.length, out.size());
        Downloader.copy(new ByteArrayInputStream(data), new ByteArrayOutputStream(), -1, null);
        assertThrows(IOException.class, () -> Downloader.copy(new ByteArrayInputStream(data),
                new ByteArrayOutputStream(), data.length + 1, null));
        assertThrows(IOException.class, () -> Downloader.copy(new ByteArrayInputStream(new byte[0]),
                new ByteArrayOutputStream(), -1, null));
    }

    @Test
    public void neverWritesOverAFile() throws IOException {
        File first = folder.newFile("a.jpg");
        File second = Downloader.free(folder.getRoot(), "a.jpg");
        assertNotEquals(first, second);
        assertEquals("a (1).jpg", second.getName());
    }

    @Test
    public void keysAreTheOnesInstagramUses() {
        assertEquals(0x2a8375df, DownloadPatch.Key.VIDEO_VERSIONS);
        assertEquals(-0x15be53bb, DownloadPatch.Key.CAROUSEL);
        assertEquals(-0x6fd6bced, DownloadPatch.Key.IMAGES);
        assertEquals(-0x80a3888, DownloadPatch.Key.MANIFEST);
    }
}
