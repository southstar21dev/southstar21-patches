package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.junit.Test;

/** The views and likes under the artist, from messages like the ones YouTube Music gets with a song. */
public class SongCountsTest {
    private static final String OUTLINE = "yt_outline_experimental_thumb_up_vd_theme_24", FILL = "yt_fill_experimental_thumb_up_vd_theme_24";

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] part : parts) out.write(part, 0, part.length);
        return out.toByteArray();
    }

    private static byte[] number(long value) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (; value > 0x7f; value >>>= 7) out.write((int) (value & 0x7f | 0x80));
        out.write((int) value);
        return out.toByteArray();
    }

    private static byte[] field(int id, byte[] content) {
        return join(number(id << 3 | 2), number(content.length), content);
    }

    private static byte[] field(int id, String text) {
        return field(id, text.getBytes(StandardCharsets.UTF_8));
    }

    /** A button's data: its icon and words, then what a tap does, which names the song. */
    private static byte[] button(String icon, String words, String song) {
        byte[] face = words == null ? field(1, icon) : join(field(1, icon), field(2, words));
        return field(3, join(face, field(4, field(6, field(1, song)))));
    }

    @Test
    public void readsTheLikesOfTheSongTheButtonIsFor() {
        assertTrue(SongLikes.read(button(OUTLINE, "4K", "Og9pAGbJmJA")));
        assertTrue(SongLikes.read(button(OUTLINE, "1,2 mln", "abc-DEF_123")));
        assertEquals("4K", SongLikes.of("Og9pAGbJmJA"));
        assertEquals("1,2 mln", SongLikes.of("abc-DEF_123"));
        assertNull(SongLikes.of("00000000000"));
    }

    @Test
    public void readsTheLikesOfALikedSong() {
        assertTrue(SongLikes.read(join(button(FILL, "8K", "likedsong01"), button(OUTLINE, "8K", "likedsong01"))));
        assertEquals("8K", SongLikes.of("likedsong01"));
    }

    @Test
    public void saysNothingWithoutANumber() {
        assertTrue(SongLikes.read(button(OUTLINE, "Like", "nolikes0001")));
        assertTrue(SongLikes.read(button(OUTLINE, null, "nolikes0001")));
        assertNull(SongLikes.of("nolikes0001"));
        assertFalse(SongLikes.read(button("yt_outline_experimental_share_vd_theme_24", "244", "shared00001")));
        assertNull(SongLikes.of("shared00001"));
        assertFalse(SongLikes.read(null));
        assertFalse(SongLikes.read(OUTLINE.getBytes(StandardCharsets.UTF_8)));
    }

    @Test
    public void readsTheViews() {
        assertEquals(413573, SongCounts.views(join(field(1, "Og9pAGbJmJA"), number(16 << 3), number(180), field(32, "413573"))));
        assertEquals(0, SongCounts.views(field(1, "Og9pAGbJmJA")));
        assertEquals(0, SongCounts.views(field(32, "many")));
        assertEquals(0, SongCounts.views(new byte[0]));
    }

    @Test
    public void leavesOutWhatIsNotKnown() {
        assertNull(SongCounts.words(0, null, Locale.ENGLISH));
        assertEquals("4K likes", SongCounts.words(0, "4K", Locale.ENGLISH));
    }
}
