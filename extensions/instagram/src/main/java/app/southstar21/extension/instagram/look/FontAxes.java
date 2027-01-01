package app.southstar21.extension.instagram.look;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.HashSet;
import java.util.Set;

/** Reads which axes a variable font has: weight ("wght"), italic ("ital") and so on. */
final class FontAxes {
    private static final int COLLECTION = 0x74746366, FVAR = 0x66766172;

    private FontAxes() {
    }

    /** The tags of the axes of font [index] in a font file. Empty for a font without any, or a broken file. */
    static Set<String> of(ByteBuffer file, int index) {
        Set<String> tags = new HashSet<>();
        try {
            ByteBuffer b = file.duplicate().order(ByteOrder.BIG_ENDIAN);
            int font = b.getInt(0) == COLLECTION ? b.getInt(12 + 4 * index) : 0;
            int tables = b.getShort(font + 4) & 0xFFFF;
            for (int i = 0; i < tables; i++) {
                int entry = font + 12 + 16 * i;
                if (b.getInt(entry) != FVAR) continue;
                int fvar = b.getInt(entry + 8);
                int axes = fvar + (b.getShort(fvar + 4) & 0xFFFF);
                int count = b.getShort(fvar + 8) & 0xFFFF, size = b.getShort(fvar + 10) & 0xFFFF;
                for (int a = 0; a < count; a++) {
                    int tag = b.getInt(axes + a * size);
                    tags.add("" + (char) (tag >> 24 & 0xFF) + (char) (tag >> 16 & 0xFF) + (char) (tag >> 8 & 0xFF)
                            + (char) (tag & 0xFF));
                }
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException broken) {
            return new HashSet<>();
        }
        return tags;
    }
}
