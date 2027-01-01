package app.southstar21.extension.instagram.download;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** What the download sheet counts and how it moves. */
public class DownloadJobTest {
    private static Rendition r(String name, int w, int h) {
        return new Rendition("https://example.com/" + name, w, h);
    }

    private static Item photo() {
        return Item.of(Collections.singletonList(r("p", 1440, 1800)), Collections.emptyList(), null);
    }

    private static Job job(int photos, int pages) {
        List<Item> items = new ArrayList<>();
        List<String> names = new ArrayList<>();
        for (int i = 0; i < photos; i++) {
            items.add(photo());
            names.add("mira_" + i);
        }
        return new Job("C8xY2", items, names, pages);
    }

    @Test
    public void onlyWhatIsPickedCounts() {
        Job job = job(4, 4);
        job.parts.get(1).picked = false;
        job.parts.get(0).state = Job.State.SAVED;
        job.parts.get(1).state = Job.State.SAVED;
        assertEquals(3, job.picked().size());
        assertEquals(1, job.count(Job.State.SAVED));
        assertEquals(1f / 3f, job.progress(), 0.001f);
        job.parts.get(2).state = Job.State.FAILED;
        // What didn't work doesn't fill the ring.
        assertEquals(1f / 3f, job.progress(), 0.001f);
        assertEquals(1, job.count(Job.State.FAILED));
    }

    @Test
    public void saysHowItWentWithoutASheet() {
        Job all = job(2, 2);
        for (Job.Part p : all.parts) p.state = Job.State.SAVED;
        assertEquals("Saved to the gallery", all.result());
        // A page that couldn't be read is missing too.
        Job unread = job(2, 3);
        for (Job.Part p : unread.parts) p.state = Job.State.SAVED;
        assertEquals("Saved 2 of 3. Try again for the rest.", unread.result());
        assertTrue(job(1, 1).result().startsWith("Couldn't download"));
    }

    @Test
    public void readsHowLongAVideoIs() {
        assertEquals(24, Dash.seconds("<MPD mediaPresentationDuration=\"PT24.3S\">"));
        assertEquals(64, Dash.seconds("<MPD mediaPresentationDuration=\"PT0H1M4.000S\">"));
        assertEquals(3661, Dash.seconds("<MPD mediaPresentationDuration=\"PT1H1M1S\">"));
        assertEquals(1, Dash.seconds("<MPD mediaPresentationDuration=\"PT0.2S\">"));
        assertEquals(0, Dash.seconds("<MPD mediaPresentationDuration=\"PT\">"));
        assertEquals(0, Dash.seconds("<MPD>"));
        assertEquals(0, Dash.seconds(null));
        assertEquals("1:04", ShotView.length(64));
        assertEquals("0:05", ShotView.length(5));
    }

    @Test
    public void aVideoKeepsItsCoverAndSound() {
        String manifest = "<MPD mediaPresentationDuration=\"PT24S\"><Period><AdaptationSet><Representation "
                + "mimeType=\"video/mp4\" codecs=\"avc1.640028\" width=\"720\" height=\"1280\" bandwidth=\"9\"><BaseURL>"
                + "https://example.com/v</BaseURL></Representation></AdaptationSet>%s</Period></MPD>";
        String sound = "<AdaptationSet><Representation mimeType=\"audio/mp4\" codecs=\"mp4a.40.2\" bandwidth=\"9\"><BaseURL>"
                + "https://example.com/a</BaseURL></Representation></AdaptationSet>";
        List<Rendition> cover = Arrays.asList(r("big", 1080, 1920), r("small", 360, 640), r("tiny", 150, 266));
        Item item = Item.of(cover, Collections.singletonList(r("ready", 1080, 1920)), String.format(manifest, sound));
        assertTrue(item.video);
        // The ready file is the sharper one here, but the sound alone still comes from the streams.
        assertNull(item.streams);
        assertEquals("https://example.com/a", item.sound);
        assertEquals("https://example.com/big", item.cover.url);
        assertEquals("https://example.com/small", item.small.url);
        assertEquals(24, item.seconds);
        assertFalse(item.silent);
        assertTrue(Item.of(cover, Collections.emptyList(), String.format(manifest, "")).silent);
        // Without a list of streams nobody knows: the choice stays.
        assertFalse(Item.of(cover, Collections.singletonList(r("ready", 1080, 1920)), null).silent);
    }

    @Test
    public void previewsAreAsSmallAsTheyCanBe() {
        Rendition large = r("large", 1080, 1350);
        assertSame(large, Rendition.smallest(Arrays.asList(r("tiny", 150, 188), large, r("larger", 1440, 1800)), 320));
        // None is wide enough: the best there is.
        assertEquals(240, Rendition.smallest(Arrays.asList(r("a", 150, 188), r("b", 240, 300)), 320).width);
        assertNull(Rendition.smallest(Collections.emptyList(), 320));
        assertEquals(4, Previews.sample(1440, 320));
        assertEquals(1, Previews.sample(320, 320));
        assertEquals(1, Previews.sample(0, 320));
    }

    @Test
    public void saysHowMuchIsThere() throws IOException {
        List<Float> seen = new ArrayList<>();
        Downloader.copy(new ByteArrayInputStream(new byte[200_000]), new ByteArrayOutputStream(), 200_000, seen::add);
        assertTrue(seen.size() > 2);
        assertEquals(1f, seen.get(seen.size() - 1), 0f);
        for (int i = 1; i < seen.size(); i++) assertTrue(seen.get(i) > seen.get(i - 1));
    }

    @Test
    public void sharesOneTypeForAll() {
        assertEquals("image/*", DownloadStage.common("image/jpeg", "image/webp"));
        assertEquals("*/*", DownloadStage.common("image/jpeg", "video/mp4"));
        assertEquals("image/*", DownloadStage.common("image/*", "image/png"));
    }

    @Test
    public void springsArriveAndRest() {
        Springs springs = new Springs(false);
        Springs.Spring s = springs.add(0f);
        s.to(1f, 320f, 0.55f);
        float most = 0f;
        int frames = 0;
        while (springs.step(1f / 60f)) {
            most = Math.max(most, s.x);
            assertTrue("never rests", ++frames < 300);
        }
        assertEquals(1f, s.x, 0f);
        assertTrue("a bouncy one goes past", most > 1.05f && most < 1.25f);
        assertFalse(springs.step(1f / 60f));
    }

    @Test
    public void aLateSpringWaitsItsTurn() {
        Springs springs = new Springs(false);
        Springs.Spring s = springs.add(0f);
        s.to(1f, 150f, 0.82f, 0.1f);
        for (int i = 0; i < 5; i++) assertTrue(springs.step(1f / 60f));
        assertEquals(0f, s.x, 0f);
        for (int i = 0; i < 10; i++) springs.step(1f / 60f);
        assertTrue(s.x > 0f);
    }

    @Test
    public void aHitchDoesNotThrowThemOff() {
        Springs springs = new Springs(false);
        Springs.Spring s = springs.add(0f);
        s.to(1f, 9000f, 1f);
        springs.step(3f);
        assertTrue(s.x > 0f && s.x < 1.2f);
    }

    @Test
    public void withoutAnimationsTheyAreThereAtOnce() {
        Springs springs = new Springs(true);
        Springs.Spring s = springs.add(0f);
        s.to(5f, 150f, 0.82f, 2f);
        assertFalse(springs.step(1f / 60f));
        assertEquals(5f, s.x, 0f);
        assertTrue(s.resting());
    }

    @Test
    public void theCheckMarkIsOneStroke() {
        // Only that it takes every length without failing: a path has nothing to read back here.
        for (float f = 0f; f <= 1f; f += 0.1f) ShotView.mark(new android.graphics.Path(), f);
        assertEquals(0x80FFFFFF, ShotView.alpha(0xFFFFFFFF, 0.5f));
        assertEquals(0x00FFFFFF, ShotView.alpha(0xFFFFFFFF, -1f));
    }
}
