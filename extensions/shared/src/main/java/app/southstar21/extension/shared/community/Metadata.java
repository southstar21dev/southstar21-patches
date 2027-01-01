package app.southstar21.extension.shared.community;

import java.io.ByteArrayOutputStream;

/**
 * Takes what a picture says about itself out of a screenshot before it's sent: EXIF (where and
 * when it was taken, the phone), XMP, IPTC, comments, text, the small picture of itself it may carry, which can
 * show what was cut off, and anything unknown. The pixels and their colors aren't touched, so nothing is lost
 * the way saving it again would. PNG, JPEG and WebP, the kinds sent as they are.
 */
final class Metadata {
    private Metadata() {
    }

    /**
     * {@code bytes} without its metadata, or null if it isn't a picture of {@code mime} this can read to the end:
     * then it has to be saved again from its pixels.
     */
    static byte[] strip(byte[] bytes, String mime) {
        try {
            if ("image/png".equals(mime)) return png(bytes);
            if ("image/jpeg".equals(mime)) return jpeg(bytes);
            if ("image/webp".equals(mime)) return webp(bytes);
        } catch (RuntimeException e) {
            // Cut short or malformed: not ours to guess at.
        }
        return null;
    }

    // region PNG

    private static final byte[] PNG_SIGNATURE = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'};
    /**
     * The chunks kept: the image itself, and what's needed to draw it right (transparency, color,
     * pixel size, animation). Text, EXIF, the time and anything unknown go.
     */
    private static final String[] PNG_KEPT = {"IHDR", "PLTE", "IDAT", "IEND", "tRNS", "gAMA", "cHRM", "sRGB",
            "iCCP", "cICP", "mDCV", "cLLI", "sBIT", "bKGD", "pHYs", "acTL", "fcTL", "fdAT"};
    /** How long each of them can be at most, -1 for any length: a longer one isn't what it says. */
    private static final int[] PNG_LONGEST = {13, 768, -1, 0, 256, 4, 32, 1, -1, 4, 24, 8, 4, 6, 9, 8, 26, -1};
    private static final int LONGEST_PROFILE = 4 * 1024 * 1024;

    private static byte[] png(byte[] b) {
        for (int i = 0; i < PNG_SIGNATURE.length; i++) if (b[i] != PNG_SIGNATURE[i]) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(b, 0, 8);
        int at = 8;
        while (true) {
            long length = u32(b, at);
            String type = new String(b, at + 4, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
            long end = at + 12 + length;
            if (length > Integer.MAX_VALUE || end > b.length) return null;
            if ("iCCP".equals(type)) {
                byte[] profile = pngProfile(java.util.Arrays.copyOfRange(b, at + 8, (int) end - 4));
                if (profile == null) return null;
                out.write(profile, 0, profile.length);
            } else if (kept(type, length)) {
                out.write(b, at, (int) (end - at));
            }
            at = (int) end;
            if ("IEND".equals(type)) return out.toByteArray();
        }
    }

    private static boolean kept(String type, long length) {
        for (int i = 0; i < PNG_KEPT.length; i++) {
            if (PNG_KEPT[i].equals(type)) return PNG_LONGEST[i] < 0 || length <= PNG_LONGEST[i];
        }
        return false;
    }

    /** The color profile's chunk made again: its name is anything its maker wrote, and so is the text in it. */
    private static byte[] pngProfile(byte[] data) {
        int name = 0;
        while (data[name] != 0) name++;
        // One way to pack it, 0, is all there is.
        if (data[name + 1] != 0) return null;
        byte[] profile = unpacked(data, name + 2);
        profile = profile == null ? null : ColorProfile.withoutText(profile);
        if (profile == null) return null;
        ByteArrayOutputStream chunk = new ByteArrayOutputStream(data.length);
        byte[] head = {'i', 'C', 'C', 'P', 'I', 'C', 'C', 0, 0};
        chunk.write(head, 0, head.length);
        java.util.zip.Deflater deflater = new java.util.zip.Deflater();
        try {
            deflater.setInput(profile);
            deflater.finish();
            byte[] buffer = new byte[4096];
            while (!deflater.finished()) chunk.write(buffer, 0, deflater.deflate(buffer));
        } finally {
            deflater.end();
        }
        byte[] named = chunk.toByteArray();
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(named);
        ByteArrayOutputStream out = new ByteArrayOutputStream(named.length + 8);
        writeU32(out, named.length - 4);
        out.write(named, 0, named.length);
        writeU32(out, crc.getValue());
        return out.toByteArray();
    }

    private static byte[] unpacked(byte[] data, int from) {
        java.util.zip.Inflater inflater = new java.util.zip.Inflater();
        try {
            inflater.setInput(data, from, data.length - from);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[4096];
            while (!inflater.finished()) {
                int n = inflater.inflate(buffer);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) return null;
                out.write(buffer, 0, n);
                if (out.size() > LONGEST_PROFILE) return null;
            }
            return out.toByteArray();
        } catch (java.util.zip.DataFormatException e) {
            return null;
        } finally {
            inflater.end();
        }
    }

    private static void writeU32(ByteArrayOutputStream out, long n) {
        for (int shift = 24; shift >= 0; shift -= 8) out.write((int) (n >> shift) & 0xff);
    }

    private static long u32(byte[] b, int at) {
        return ((b[at] & 0xffL) << 24) | ((b[at + 1] & 0xffL) << 16) | ((b[at + 2] & 0xffL) << 8) | (b[at + 3] & 0xffL);
    }

    // endregion

    // region JPEG

    private static byte[] jpeg(byte[] b) {
        if ((b[0] & 0xff) != 0xff || (b[1] & 0xff) != 0xd8) return null;
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(b, 0, 2);
        int at = 2;
        boolean jfif = false;
        Profile profile = new Profile();
        while (true) {
            if ((b[at] & 0xff) != 0xff) return null;
            int marker = b[at + 1] & 0xff;
            if (marker == 0xff) {
                // Fill before a marker.
                at++;
                continue;
            }
            if (marker == 0xd9) {
                // The end. Anything after it (a second picture some cameras add) stays out.
                out.write(b, at, 2);
                return profile.putInto(out.toByteArray());
            }
            if (marker == 0x01 || (marker >= 0xd0 && marker <= 0xd7)) {
                out.write(b, at, 2);
                at += 2;
                continue;
            }
            int length = ((b[at + 2] & 0xff) << 8) | (b[at + 3] & 0xff);
            int end = at + 2 + length;
            if (length < 2 || end > b.length) return null;
            if (keptSegment(marker)) {
                out.write(b, at, end - at);
            } else if (marker == 0xe0 && !jfif && length >= 16 && startsWith(b, at + 4, "JFIF\0")) {
                // Its version and pixel size, without the small picture that may follow: 0 by 0.
                jfif = true;
                out.write(b, at, 2);
                out.write(0);
                out.write(16);
                out.write(b, at + 4, 12);
                out.write(0);
                out.write(0);
            } else if (marker == 0xee && length >= 14 && startsWith(b, at + 4, "Adobe")) {
                // How its colors are stored: 12 bytes, and nothing after them.
                out.write(b, at, 2);
                out.write(0);
                out.write(14);
                out.write(b, at + 4, 12);
            } else if (marker == 0xe2 && length > 16 && startsWith(b, at + 4, "ICC_PROFILE\0")) {
                profile.add(b, at + 16, end, out.size() + 16);
                out.write(b, at, end - at);
            }
            at = end;
            if (marker == 0xda) {
                // The picture's data, up to the next marker that isn't part of it.
                int from = at;
                while (true) {
                    if ((b[at] & 0xff) == 0xff) {
                        int next = b[at + 1] & 0xff;
                        if (next != 0x00 && !(next >= 0xd0 && next <= 0xd7) && next != 0xff) break;
                    }
                    at++;
                }
                out.write(b, from, at - from);
            }
        }
    }

    /** Whether a segment stays as it is: the tables, the frame and the scans. The rest is looked at, or goes. */
    private static boolean keptSegment(int marker) {
        return marker >= 0xc0 && marker <= 0xdf && marker != 0xc8;
    }

    private static boolean startsWith(byte[] b, int at, String text) {
        for (int i = 0; i < text.length(); i++) if (b[at + i] != text.charAt(i)) return false;
        return true;
    }

    /** A JPEG's color profile. A long one is in several segments, numbered from 1, so it can only be read at the end. */
    private static final class Profile {
        private final java.util.TreeMap<Integer, byte[]> parts = new java.util.TreeMap<>();
        private final java.util.TreeMap<Integer, Integer> places = new java.util.TreeMap<>();
        private int size, total = -1;
        private boolean broken;

        /** A segment's part, which starts with its number and how many there are, and lands at {@code place}. */
        void add(byte[] b, int from, int to, int place) {
            int number = b[from] & 0xff, of = b[from + 1] & 0xff;
            byte[] part = java.util.Arrays.copyOfRange(b, from + 2, to);
            if (parts.put(number, part) != null || (total >= 0 && total != of)) broken = true;
            places.put(number, place + 2);
            total = of;
            size += part.length;
        }

        /** {@code jpeg} with the profile's text blanked, or null if the profile can't be read. */
        byte[] putInto(byte[] jpeg) {
            if (parts.isEmpty()) return jpeg;
            if (broken || parts.size() != total || parts.firstKey() != 1 || parts.lastKey() != total) return null;
            ByteArrayOutputStream all = new ByteArrayOutputStream(size);
            for (byte[] part : parts.values()) all.write(part, 0, part.length);
            byte[] clean = ColorProfile.withoutText(all.toByteArray());
            if (clean == null) return null;
            int at = 0;
            for (int number : parts.keySet()) {
                int length = parts.get(number).length;
                System.arraycopy(clean, at, jpeg, places.get(number), length);
                at += length;
            }
            return jpeg;
        }
    }

    // endregion

    // region WebP

    private static byte[] webp(byte[] b) {
        if (!"RIFF".equals(fourCc(b, 0)) || !"WEBP".equals(fourCc(b, 8))) return null;
        long riff = u32le(b, 4);
        int end = (int) Math.min(b.length, 8 + riff);
        ByteArrayOutputStream chunks = new ByteArrayOutputStream(b.length);
        int at = 12;
        while (at + 8 <= end) {
            String id = fourCc(b, at);
            long size = u32le(b, at + 4);
            long next = at + 8 + size + (size & 1);
            if (size > Integer.MAX_VALUE || at + 8 + size > end) return null;
            if (webpKept(id)) {
                byte[] chunk = java.util.Arrays.copyOfRange(b, at, (int) Math.min(next, end));
                // The header says which extra chunks follow: no EXIF (bit 3) or XMP (bit 2) any more.
                if ("VP8X".equals(id) && size >= 1) chunk[8] &= (byte) ~0x0c;
                if ("ICCP".equals(id)) {
                    byte[] profile = ColorProfile.withoutText(java.util.Arrays.copyOfRange(chunk, 8, 8 + (int) size));
                    if (profile == null) return null;
                    System.arraycopy(profile, 0, chunk, 8, profile.length);
                }
                // A frame of an animation has chunks of its own, after 16 bytes on where and how long.
                if ("ANMF".equals(id)) chunk = webpFrame(chunk, 8 + (int) size);
                if (chunk == null) return null;
                chunks.write(chunk, 0, chunk.length);
            }
            at = (int) next;
        }
        byte[] body = chunks.toByteArray();
        ByteArrayOutputStream out = new ByteArrayOutputStream(body.length + 12);
        out.write('R');
        out.write('I');
        out.write('F');
        out.write('F');
        int size = body.length + 4;
        out.write(size & 0xff);
        out.write((size >> 8) & 0xff);
        out.write((size >> 16) & 0xff);
        out.write((size >> 24) & 0xff);
        out.write(b, 8, 4);
        out.write(body, 0, body.length);
        return out.toByteArray();
    }

    /** The picture, its transparency, animation and colors. Anything else may say something about somebody. */
    private static boolean webpKept(String id) {
        switch (id) {
            case "VP8 ":
            case "VP8L":
            case "VP8X":
            case "ALPH":
            case "ANIM":
            case "ANMF":
            case "ICCP":
                return true;
            default:
                return false;
        }
    }

    /** An animation's frame with only its picture and transparency. */
    private static byte[] webpFrame(byte[] b, int end) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(b.length);
        out.write(b, 0, 24);
        int at = 24;
        while (at + 8 <= end) {
            String id = fourCc(b, at);
            long size = u32le(b, at + 4);
            if (at + 8 + size > end) return null;
            int next = (int) Math.min(at + 8 + size + (size & 1), b.length);
            if ("VP8 ".equals(id) || "VP8L".equals(id) || "ALPH".equals(id)) out.write(b, at, next - at);
            at = next;
        }
        byte[] frame = out.toByteArray();
        int size = frame.length - 8;
        for (int i = 0; i < 4; i++) frame[4 + i] = (byte) (size >> (8 * i));
        return frame;
    }

    private static String fourCc(byte[] b, int at) {
        return new String(b, at, 4, java.nio.charset.StandardCharsets.ISO_8859_1);
    }

    private static long u32le(byte[] b, int at) {
        return (b[at] & 0xffL) | ((b[at + 1] & 0xffL) << 8) | ((b[at + 2] & 0xffL) << 16) | ((b[at + 3] & 0xffL) << 24);
    }

    // endregion
}
