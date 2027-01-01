package app.southstar21.extension.shared.community;

import java.nio.charset.StandardCharsets;

/**
 * An ICC color profile without what its maker wrote in it: the description, copyright, names of a device and
 * private notes. The colors stay as they were, so a wide-gamut picture still looks right, and so does the length.
 */
final class ColorProfile {
    private static final int HEADER = 128, ENTRY = 12, MAX_TAGS = 100;
    /** The kinds of entries that hold only numbers. Any other may hold text. */
    private static final String[] NUMBERS = {"XYZ ", "curv", "para", "sf32", "mft1", "mft2", "mAB ", "mBA ", "chrm",
            "cicp", "view", "meas", "sig "};

    private ColorProfile() {
    }

    /** {@code icc} with its text blanked, or null when it isn't a profile this can read. */
    static byte[] withoutText(byte[] icc) {
        if (icc.length < HEADER + 4 || !"acsp".equals(name(icc, 36))) return null;
        // Some are padded, so there can be more than the profile's own length, never less.
        long end = u32(icc, 0), tags = u32(icc, HEADER);
        long dataStart = HEADER + 4 + tags * ENTRY;
        if (tags > MAX_TAGS || end > icc.length || dataStart > end) return null;
        // From zeros: what no entry points at stays out too.
        byte[] out = new byte[icc.length];
        System.arraycopy(icc, 0, out, 0, (int) dataStart);
        // The profile's own checksum is over the text as well. All zeros is "not computed".
        java.util.Arrays.fill(out, 84, 100, (byte) 0);
        // Reserved, so nothing belongs there.
        java.util.Arrays.fill(out, 100, HEADER, (byte) 0);
        for (int i = 0; i < tags; i++) {
            int entry = HEADER + 4 + i * ENTRY;
            long from = u32(icc, entry + 4), size = u32(icc, entry + 8);
            if (from < dataStart || size < 8 || from + size > end) return null;
            int at = (int) from, length = (int) size;
            String kind = name(icc, at);
            if (numbers(kind)) {
                System.arraycopy(icc, at, out, at, length);
            } else {
                System.arraycopy(icc, at, out, at, 4);
                // Empty in each kind's own way: a description counts the zero that ends it.
                if ("desc".equals(kind) && length >= 13) out[at + 11] = 1;
                // A list needs a row, or the whole description counts as damaged: a dash, in English.
                if ("mluc".equals(kind) && length >= 30) {
                    out[at + 11] = 1;
                    out[at + 15] = 12;
                    System.arraycopy(new byte[]{'e', 'n', 'U', 'S', 0, 0, 0, 2, 0, 0, 0, 28, 0, '-'}, 0, out, at + 16, 14);
                }
            }
        }
        return out;
    }

    private static boolean numbers(String kind) {
        for (String k : NUMBERS) if (k.equals(kind)) return true;
        return false;
    }

    private static String name(byte[] b, int at) {
        return new String(b, at, 4, StandardCharsets.ISO_8859_1);
    }

    private static long u32(byte[] b, int at) {
        return ((b[at] & 0xffL) << 24) | ((b[at + 1] & 0xffL) << 16) | ((b[at + 2] & 0xffL) << 8) | (b[at + 3] & 0xffL);
    }
}
