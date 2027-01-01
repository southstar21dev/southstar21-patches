package app.southstar21.extension.youtubemusic.player;

import android.util.Log;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;

/**
 * The audio of the song that's on: its codec, bitrate, sample rate and channels, as YouTube Music's player
 * picked it. The player tells its own Stats for nerds of each audio and video format it turns to;
 * the patch hands the audio's on here. A format is a message from YouTube's server, read here by
 * its field numbers, which are the server's and stay the same across versions.
 */
@SuppressWarnings("unused")
public final class AudioQuality {
    // The format's fields.
    private static final int MIME_TYPE = 5, BITRATE = 6, AVERAGE_BITRATE = 31, SAMPLE_RATE = 45, CHANNELS = 46;
    /** The songs whose format is kept: the one that's on, and those loaded ahead. */
    private static final int KEPT = 12;

    private static final Map<String, Audio> songs = new LinkedHashMap<String, Audio>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Audio> eldest) {
            return size() > KEPT;
        }
    };
    /** Told when a song's format came in or changed. */
    private static final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    private AudioQuality() {
    }

    public static void onChange(Runnable changed) {
        listeners.add(changed);
    }

    /** Called by the patch with each audio format the player turns to; null when there's none. */
    public static void playing(Object format) {
        if (format == null) return;
        try {
            String song = song(format);
            byte[] message = song == null ? null : message(format);
            Audio audio = message == null ? null : read(message);
            if (audio == null) return;
            synchronized (songs) {
                if (audio.same(songs.get(song))) return;
                songs.remove(song);
                songs.put(song, audio);
            }
            for (Runnable changed : listeners) changed.run();
        } catch (Throwable t) {
            Log.w(YouTubeMusicHooks.TAG, "Audio quality", t);
        }
    }

    /** Replaced by the patch: the video id of the song a format belongs to. */
    public static String song(Object format) {
        return null;
    }

    /** Replaced by the patch: a format's message, as the server sent it. */
    public static byte[] message(Object format) {
        return null;
    }

    /** The audio of the song that's on, e.g. "Opus, 141 kbps, 48 kHz"; null when it isn't known. */
    public static String now() {
        Audio audio = playing();
        return audio == null ? null : audio.words();
    }

    /** The audio of the song that's on; null when it isn't known. */
    static Audio playing() {
        String song = PlayingSong.id();
        if (song == null) return null;
        synchronized (songs) {
            return songs.get(song);
        }
    }

    /** What the player plays a song in. A number that the server left out is 0. */
    static final class Audio {
        final String codec;
        final long bits, rate, channels;

        Audio(String codec, long bits, long rate, long channels) {
            this.codec = codec;
            this.bits = bits;
            this.rate = rate;
            this.channels = channels;
        }

        boolean same(Audio other) {
            return other != null && codec.equals(other.codec) && bits == other.bits && rate == other.rate
                    && channels == other.channels;
        }

        private String kbps() {
            return Math.round(bits / 1000f) + " kbps";
        }

        /** "Opus, 141 kbps, 48 kHz". */
        String words() {
            String words = codec + ", " + kbps();
            return rate > 0 ? words + ", " + kilohertz(rate) + " kHz" : words;
        }

        /** "Opus, 48 kHz, 141 kbps, Stereo". */
        String line() {
            StringBuilder line = new StringBuilder(codec);
            if (rate > 0) line.append(", ").append(kilohertz(rate)).append(" kHz");
            line.append(", ").append(kbps());
            if (channels > 0) {
                line.append(", ").append(channels == 1 ? Tr.t("Mono") : channels == 2 ? Tr.t("Stereo")
                        : Tr.f("%s channels", channels));
            }
            return line.toString();
        }
    }

    /** What a format's message says of its audio, in words; null when it's missing its codec or its bitrate. */
    static String words(byte[] message) {
        Audio audio = read(message);
        return audio == null ? null : audio.words();
    }

    /** What a format's message says of its audio; null when it's missing its codec or its bitrate. */
    static Audio read(byte[] message) {
        String mime = null;
        long bitrate = 0, average = 0, rate = 0, channels = 0;
        int[] at = {0};
        while (at[0] < message.length) {
            long tag = varint(message, at);
            int field = (int) (tag >>> 3), wire = (int) (tag & 7);
            if (wire == 0) {
                long value = varint(message, at);
                if (field == BITRATE) bitrate = value;
                else if (field == AVERAGE_BITRATE) average = value;
                else if (field == SAMPLE_RATE) rate = value;
                else if (field == CHANNELS) channels = value;
            } else if (wire == 2) {
                int length = (int) varint(message, at);
                if (length < 0 || length > message.length - at[0]) return null;
                if (field == MIME_TYPE) mime = new String(message, at[0], length, StandardCharsets.UTF_8);
                at[0] += length;
            } else if (wire == 1) {
                at[0] += 8;
            } else if (wire == 5) {
                at[0] += 4;
            } else {
                return null;
            }
        }
        String codec = codec(mime);
        // What it averages, as people know a bitrate; the other one is its peak.
        long bits = average > 0 ? average : bitrate;
        return codec == null || bits < 1000 ? null : new Audio(codec, bits, rate, channels);
    }

    static long varint(byte[] message, int[] at) {
        long value = 0;
        for (int shift = 0; shift < 64; shift += 7) {
            if (at[0] >= message.length) throw new IllegalArgumentException("Cut short");
            byte b = message[at[0]++];
            value |= (long) (b & 0x7F) << shift;
            if (b >= 0) return value;
        }
        throw new IllegalArgumentException("Not a number");
    }

    /** "44.1", "48". */
    private static String kilohertz(long rate) {
        String text = String.format(Locale.ROOT, "%.1f", rate / 1000f);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }

    /** The codec's name, from e.g. {@code audio/webm; codecs="opus"}; as it is when it's an unknown one. */
    static String codec(String mime) {
        if (mime == null || !mime.startsWith("audio/")) return null;
        int start = mime.indexOf("codecs=\"");
        int end = start < 0 ? -1 : mime.indexOf('"', start + 8);
        if (end <= start + 8) return null;
        String codec = mime.substring(start + 8, end).trim();
        String name = codec.toLowerCase(Locale.ROOT);
        if (name.equals("opus")) return "Opus";
        if (name.equals("mp4a.40.2")) return "AAC";
        if (name.equals("mp4a.40.5") || name.equals("mp4a.40.29")) return "HE-AAC";
        if (name.equals("mp4a.40.42")) return "xHE-AAC";
        if (name.equals("flac")) return "FLAC";
        if (name.equals("vorbis")) return "Vorbis";
        if (name.equals("ac-3")) return "Dolby Digital";
        if (name.equals("ec-3")) return "Dolby Digital Plus";
        if (name.startsWith("iamf")) return "IAMF";
        return codec.isEmpty() ? null : codec;
    }
}
