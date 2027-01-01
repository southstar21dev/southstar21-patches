package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

public class AudioQualityTest {
    /** A message as the server writes it. */
    private static final class Message {
        private final ByteArrayOutputStream out = new ByteArrayOutputStream();

        private void varint(long value) {
            while ((value & ~0x7FL) != 0) {
                out.write((int) (value & 0x7F | 0x80));
                value >>>= 7;
            }
            out.write((int) value);
        }

        Message number(int field, long value) {
            varint((long) field << 3);
            varint(value);
            return this;
        }

        Message text(int field, String value) {
            byte[] bytes = value.getBytes(StandardCharsets.UTF_8);
            varint((long) field << 3 | 2);
            varint(bytes.length);
            out.write(bytes, 0, bytes.length);
            return this;
        }

        Message fixed(int field, int wire, int size) {
            varint((long) field << 3 | wire);
            for (int i = 0; i < size; i++) out.write(0xFF);
            return this;
        }

        byte[] bytes() {
            return out.toByteArray();
        }
    }

    private static final String OPUS = "audio/webm; codecs=\"opus\"";

    @Test
    public void readsWhatPlays() {
        byte[] message = new Message().number(1, 251).text(2, "https://example.com/a").text(5, OPUS)
                .number(6, 160_123).fixed(29, 1, 8).fixed(30, 5, 4).number(31, 140_900).number(45, 48_000).bytes();
        assertEquals("Opus, 141 kbps, 48 kHz", AudioQuality.words(message));
    }

    @Test
    public void saysOnlyWhatItKnows() {
        assertEquals("AAC, 256 kbps", AudioQuality.words(
                new Message().text(5, "audio/mp4; codecs=\"mp4a.40.2\"").number(6, 256_000).bytes()));
        assertEquals("AAC, 129 kbps, 44.1 kHz", AudioQuality.words(
                new Message().text(5, "audio/mp4; codecs=\"mp4a.40.2\"").number(6, 129_000).number(45, 44_100).bytes()));
        assertNull(AudioQuality.words(new Message().text(5, OPUS).number(45, 48_000).bytes()));
        assertNull(AudioQuality.words(new Message().number(6, 160_000).bytes()));
        assertNull(AudioQuality.words(new byte[0]));
        // A video's format isn't the audio's.
        assertNull(AudioQuality.words(new Message().text(5, "video/mp4; codecs=\"avc1.4d401e\"").number(6, 900_000).bytes()));
    }

    @Test
    public void saysTheChannelsInItsLine() {
        Message aac = new Message().text(5, "audio/mp4; codecs=\"mp4a.40.2\"").number(31, 305_100).number(45, 44_100);
        assertEquals("AAC, 44.1 kHz, 305 kbps", AudioQuality.read(aac.bytes()).line());
        assertEquals("AAC, 44.1 kHz, 305 kbps, Stereo", AudioQuality.read(aac.number(46, 2).bytes()).line());
        // The lock screen's words stay as they were.
        assertEquals("AAC, 305 kbps, 44.1 kHz", AudioQuality.words(aac.bytes()));
        assertEquals("Opus, 141 kbps, Mono", AudioQuality.read(
                new Message().text(5, OPUS).number(31, 141_000).number(46, 1).bytes()).line());
        assertEquals("Opus, 48 kHz, 480 kbps, 6 channels", AudioQuality.read(
                new Message().text(5, OPUS).number(31, 480_000).number(45, 48_000).number(46, 6).bytes()).line());
    }

    @Test
    public void namesCodecs() {
        assertEquals("HE-AAC", AudioQuality.codec("audio/mp4; codecs=\"mp4a.40.5\""));
        assertEquals("FLAC", AudioQuality.codec("audio/mp4; codecs=\"fLaC\""));
        assertEquals("newone.1", AudioQuality.codec("audio/mp4; codecs=\"newone.1\""));
        assertNull(AudioQuality.codec("audio/mp4"));
        assertNull(AudioQuality.codec(null));
    }

    @Test(expected = IllegalArgumentException.class)
    public void refusesACutMessage() {
        AudioQuality.words(new byte[]{(byte) 0x80});
    }
}
