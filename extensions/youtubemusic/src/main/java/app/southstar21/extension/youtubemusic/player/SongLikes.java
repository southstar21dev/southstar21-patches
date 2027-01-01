package app.southstar21.extension.youtubemusic.player;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * How many likes each song has, in YouTube Music's own words ("4K"): what its like button says, read
 * from the data the button is made of. The data names the song, so a bar built ahead for the next song
 * is never taken for the one that's on. Nothing is asked of the server.
 */
final class SongLikes {
    private static final int KEPT = 24;
    /** The button's icon; its words are the field right after it. */
    private static final String ICON = "yt_outline_", ICON_NAME = "thumb_up";
    /** A video's id, as a field of its own: 11 characters. */
    private static final int ID_LENGTH = 11;

    private static final Map<String, String> likes = new LinkedHashMap<String, String>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, String> eldest) {
            return size() > KEPT;
        }
    };

    private SongLikes() {
    }

    /** The song's likes, or null when they aren't known (yet) or its button doesn't tell. */
    static String of(String song) {
        synchronized (likes) {
            return likes.get(song);
        }
    }

    /**
     * From Litho's threads, with the data of each button under a song.
     *
     * @return whether this was the like button
     */
    static boolean read(byte[] button) {
        if (button == null) return false;
        String text = new String(button, StandardCharsets.ISO_8859_1);
        int[] words = words(text);
        if (words == null) return false;
        String count = new String(button, words[0], words[1] - words[0], StandardCharsets.UTF_8).trim();
        String song = song(text, words[1]);
        // "Like" for a song without any, or one that keeps them to itself.
        if (song == null || !hasDigit(count)) return true;
        synchronized (likes) {
            likes.put(song, count);
        }
        return true;
    }

    /** Where the words beside the like icon start and end, or null for another button. */
    private static int[] words(String data) {
        for (int at = data.indexOf(ICON); at > 0; at = data.indexOf(ICON, at + 1)) {
            int end = at + data.charAt(at - 1);
            if (end + 2 > data.length() || !data.substring(at, end).contains(ICON_NAME)) continue;
            // The next field, if it's text, is short enough for its length to be one byte.
            int length = data.charAt(end + 1);
            boolean isText = (data.charAt(end) & 7) == 2 && length > 0 && length < 0x40;
            return isText && end + 2 + length <= data.length() ? new int[]{end + 2, end + 2 + length} : new int[]{end, end};
        }
        return null;
    }

    private static String song(String data, int from) {
        for (int at = data.indexOf(ID_LENGTH, from); at > 0; at = data.indexOf(ID_LENGTH, at + 1)) {
            if ((data.charAt(at - 1) & 7) != 2 || at + 1 + ID_LENGTH > data.length()) continue;
            String id = data.substring(at + 1, at + 1 + ID_LENGTH);
            if (isId(id)) return id;
        }
        return null;
    }

    private static boolean isId(String id) {
        for (int i = 0; i < id.length(); i++) {
            char c = id.charAt(i);
            if (!(c >= 'a' && c <= 'z' || c >= 'A' && c <= 'Z' || c >= '0' && c <= '9' || c == '-' || c == '_')) return false;
        }
        return true;
    }

    private static boolean hasDigit(String text) {
        for (int i = 0; i < text.length(); i++) if (Character.isDigit(text.charAt(i))) return true;
        return false;
    }
}
