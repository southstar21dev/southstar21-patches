package app.southstar21.extension.instagram.look;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashSet;

public class FontAxesTest {
    /** A font file with only an fvar table, placed [start] bytes into the file. */
    private static ByteBuffer font(int start, String... axes) {
        ByteBuffer b = ByteBuffer.allocate(start + 28 + 16 + axes.length * 20);
        b.position(start);
        b.putInt(0x00010000).putShort((short) 1).position(start + 12);
        b.put("fvar".getBytes(StandardCharsets.US_ASCII)).putInt(0).putInt(start + 28).putInt(0);
        b.putInt(0x00010000).putShort((short) 16).putShort((short) 2);
        b.putShort((short) axes.length).putShort((short) 20);
        for (int i = 0; i < axes.length; i++) {
            b.position(start + 44 + i * 20);
            b.put(axes[i].getBytes(StandardCharsets.US_ASCII));
        }
        b.position(0);
        return b;
    }

    @Test
    public void readsTheAxes() {
        assertEquals(new HashSet<>(Arrays.asList("wght", "ital")), FontAxes.of(font(0, "wght", "ital"), 0));
    }

    @Test
    public void readsAFontInACollection() {
        ByteBuffer b = font(20, "wght");
        b.putInt(0, 0x74746366).putInt(8, 1).putInt(12, 20);
        assertEquals(new HashSet<>(Arrays.asList("wght")), FontAxes.of(b, 0));
    }

    @Test
    public void brokenFilesHaveNone() {
        assertTrue(FontAxes.of(ByteBuffer.allocate(0), 0).isEmpty());
        assertTrue(FontAxes.of(ByteBuffer.allocate(40), 0).isEmpty());
        ByteBuffer cut = font(0, "wght", "ital");
        cut.limit(50);
        assertTrue(FontAxes.of(cut, 0).isEmpty());
    }
}
