package app.southstar21.extension.shared.community;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

public class MetadataTest {
    private static final String SECRET = "GPS 59.3293N 18.0686E Pixel 9 Pro";

    private static boolean contains(byte[] bytes, String text) {
        return new String(bytes, StandardCharsets.ISO_8859_1).contains(text);
    }

    private static byte[] join(byte[]... parts) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (byte[] p : parts) out.write(p, 0, p.length);
        return out.toByteArray();
    }

    private static byte[] slice(byte[] b, int from, int to) {
        return java.util.Arrays.copyOfRange(b, from, to);
    }

    // region JPEG

    private static byte[] segment(int marker, byte[] data) {
        int length = data.length + 2;
        return join(new byte[]{(byte) 0xff, (byte) marker, (byte) (length >> 8), (byte) length}, data);
    }

    private static byte[] bytes(int... values) {
        byte[] b = new byte[values.length];
        for (int i = 0; i < values.length; i++) b[i] = (byte) values[i];
        return b;
    }

    /**
     * A JPEG as a camera writes one, without its metadata: JFIF, a table, the frame, two scans
     * (as a progressive one has) whose data holds stuffed 0xFF bytes and a restart marker.
     */
    private static byte[] cleanJpeg() {
        return join(bytes(0xff, 0xd8),
                segment(0xe0, "JFIF\0\1\1\0\0\1\0\1\0\0".getBytes(StandardCharsets.ISO_8859_1)),
                segment(0xdb, bytes(0, 1, 2, 3, 4)),
                segment(0xc2, bytes(8, 0, 16, 0, 24, 1, 1, 0x11, 0)),
                segment(0xc4, bytes(0, 1, 0, 0)),
                segment(0xda, bytes(1, 1, 0, 0, 63, 0)), bytes(0x12, 0xff, 0x00, 0x34, 0xff, 0xd0, 0x56),
                segment(0xc4, bytes(0x10, 2, 0, 0)),
                segment(0xda, bytes(1, 1, 0, 1, 63, 0)), bytes(0x78, 0xff, 0x00, 0x9a),
                bytes(0xff, 0xd9));
    }

    @Test
    public void jpegLosesExifXmpAndCommentsButNotAByteOfThePicture() {
        byte[] clean = cleanJpeg();
        byte[] exif = segment(0xe1, ("Exif\0\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1));
        byte[] xmp = segment(0xe1, ("http://ns.adobe.com/xap/1.0/\0<x:xmpmeta>" + SECRET).getBytes(StandardCharsets.ISO_8859_1));
        byte[] iptc = segment(0xed, ("Photoshop 3.0\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1));
        byte[] comment = segment(0xfe, SECRET.getBytes(StandardCharsets.ISO_8859_1));
        byte[] icc = segment(0xe2, join("ICC_PROFILE\0\1\1".getBytes(StandardCharsets.ISO_8859_1), profile("")));
        byte[] mpf = segment(0xe2, ("MPF\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1));
        // A second picture after the end, as some cameras add.
        byte[] trailer = join(bytes(0xff, 0xd8), SECRET.getBytes(StandardCharsets.ISO_8859_1));
        int app0End = 2 + 18;
        byte[] tagged = join(slice(clean, 0, app0End), exif, xmp, icc, mpf, iptc, comment,
                slice(clean, app0End, clean.length), trailer);
        assertTrue(contains(tagged, SECRET));

        byte[] stripped = Metadata.strip(tagged, "image/jpeg");
        assertArrayEquals(join(slice(clean, 0, app0End), icc, slice(clean, app0End, clean.length)), stripped);
        assertFalse(contains(stripped, SECRET));
    }

    @Test
    public void aCleanJpegComesBackTheSame() {
        assertArrayEquals(cleanJpeg(), Metadata.strip(cleanJpeg(), "image/jpeg"));
    }

    // endregion

    // region PNG

    private static byte[] chunk(String type, byte[] data) {
        byte[] t = type.getBytes(StandardCharsets.ISO_8859_1);
        CRC32 crc = new CRC32();
        crc.update(t);
        crc.update(data);
        long c = crc.getValue();
        int n = data.length;
        return join(new byte[]{(byte) (n >> 24), (byte) (n >> 16), (byte) (n >> 8), (byte) n}, t, data,
                new byte[]{(byte) (c >> 24), (byte) (c >> 16), (byte) (c >> 8), (byte) c});
    }

    private static byte[] cleanPng() {
        return join(bytes(0x89, 'P', 'N', 'G', '\r', '\n', 0x1a, '\n'),
                chunk("IHDR", bytes(0, 0, 0, 1, 0, 0, 0, 1, 8, 2, 0, 0, 0)),
                chunk("sRGB", bytes(0)),
                chunk("pHYs", bytes(0, 0, 0x0b, 0x13, 0, 0, 0x0b, 0x13, 1)),
                chunk("IDAT", bytes(0x78, 0x9c, 0x63, 0x60, 0x60, 0x60, 0, 0, 0, 4, 0, 1)),
                chunk("IEND", new byte[0]));
    }

    @Test
    public void pngLosesTextExifAndTimeButNotAByteOfThePicture() {
        byte[] clean = cleanPng();
        int afterHeader = 8 + 25, beforeEnd = clean.length - 12;
        byte[] tagged = join(slice(clean, 0, afterHeader),
                chunk("tEXt", ("Location\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1)),
                chunk("tIME", bytes(0x07, 0xea, 12, 10, 9, 30, 0)),
                slice(clean, afterHeader, beforeEnd),
                chunk("eXIf", ("MM\0*" + SECRET).getBytes(StandardCharsets.ISO_8859_1)),
                chunk("zTXt", ("Comment\0\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1)),
                chunk("iTXt", ("Comment\0\0\0\0\0" + SECRET).getBytes(StandardCharsets.ISO_8859_1)),
                chunk("prVt", SECRET.getBytes(StandardCharsets.ISO_8859_1)),
                slice(clean, beforeEnd, clean.length),
                SECRET.getBytes(StandardCharsets.ISO_8859_1));

        assertArrayEquals(clean, Metadata.strip(tagged, "image/png"));
    }

    // endregion

    // region WebP

    private static byte[] riffChunk(String id, byte[] data) {
        int n = data.length;
        byte[] head = join(id.getBytes(StandardCharsets.ISO_8859_1), new byte[]{(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)});
        return (n & 1) == 1 ? join(head, data, new byte[1]) : join(head, data);
    }

    private static byte[] riff(byte[]... chunks) {
        byte[] body = join(chunks);
        int n = body.length + 4;
        return join("RIFF".getBytes(StandardCharsets.ISO_8859_1), new byte[]{(byte) n, (byte) (n >> 8), (byte) (n >> 16), (byte) (n >> 24)},
                "WEBP".getBytes(StandardCharsets.ISO_8859_1), body);
    }

    @Test
    public void webpLosesExifAndXmpChunksAndTheirFlags() {
        // VP8X flags: alpha (0x10), EXIF (0x08) and XMP (0x04) set; then the size of a 1 x 1 canvas.
        byte[] vp8x = {0x1c, 0, 0, 0, 0, 0, 0, 0, 0, 0};
        byte[] image = {1, 2, 3, 4, 5};
        byte[] tagged = riff(riffChunk("VP8X", vp8x), riffChunk("ALPH", new byte[]{9}), riffChunk("VP8L", image),
                riffChunk("EXIF", ("MM\0*" + SECRET).getBytes(StandardCharsets.ISO_8859_1)),
                riffChunk("XMP ", SECRET.getBytes(StandardCharsets.ISO_8859_1)));

        byte[] stripped = Metadata.strip(tagged, "image/webp");
        byte[] expected = riff(riffChunk("VP8X", new byte[]{0x10, 0, 0, 0, 0, 0, 0, 0, 0, 0}),
                riffChunk("ALPH", new byte[]{9}), riffChunk("VP8L", image));
        assertArrayEquals(expected, stripped);
    }

    // endregion

    // region What a kept part may hold besides the picture

    /**
     * A color profile with one entry of numbers and two of text: a description as version 2 writes it, and a copyright.
     * With no {@code text} they're as empty as stripping leaves them.
     */
    private static byte[] profile(String text) {
        byte[] t = text.getBytes(StandardCharsets.ISO_8859_1);
        int start = 128 + 4 + 3 * 12;
        byte[] desc = new byte[100], cprt = new byte[60], xyz = new byte[20];
        System.arraycopy("desc".getBytes(StandardCharsets.ISO_8859_1), 0, desc, 0, 4);
        desc[11] = (byte) (t.length + 1);
        System.arraycopy(t, 0, desc, 12, t.length);
        System.arraycopy("text".getBytes(StandardCharsets.ISO_8859_1), 0, cprt, 0, 4);
        System.arraycopy(t, 0, cprt, 8, t.length);
        System.arraycopy("XYZ ".getBytes(StandardCharsets.ISO_8859_1), 0, xyz, 0, 4);
        for (int i = 8; i < 20; i++) xyz[i] = (byte) (i * 7);
        byte[] b = new byte[start + desc.length + cprt.length + xyz.length];
        put32(b, 0, b.length);
        System.arraycopy("acsp".getBytes(StandardCharsets.ISO_8859_1), 0, b, 36, 4);
        put32(b, 128, 3);
        int at = start, entry = 132;
        for (byte[] data : new byte[][]{desc, cprt, xyz}) {
            System.arraycopy(data, 0, b, entry, 4);
            put32(b, entry + 4, at);
            put32(b, entry + 8, data.length);
            System.arraycopy(data, 0, b, at, data.length);
            at += data.length;
            entry += 12;
        }
        return b;
    }

    private static void put32(byte[] b, int at, int n) {
        for (int i = 0; i < 4; i++) b[at + i] = (byte) (n >> (24 - 8 * i));
    }

    @Test
    public void aColorProfileKeepsItsNumbersAndLosesItsText() {
        byte[] tagged = profile(SECRET);
        assertTrue(contains(tagged, SECRET));
        assertArrayEquals(profile(""), ColorProfile.withoutText(tagged));
        // Padded to an even length, as some are.
        assertArrayEquals(join(profile(""), new byte[1]), ColorProfile.withoutText(join(tagged, new byte[]{'x'})));
        assertNull(ColorProfile.withoutText(slice(tagged, 0, tagged.length - 1)));
        assertNull(ColorProfile.withoutText(new byte[200]));
    }

    @Test
    public void aBlankedListKeepsOneRow() {
        // One entry, a list of 60 bytes, as Display P3's description is.
        byte[] text = SECRET.getBytes(StandardCharsets.ISO_8859_1), list = new byte[60], icc = new byte[128 + 4 + 12 + 60];
        System.arraycopy(join("mluc".getBytes(StandardCharsets.ISO_8859_1), new byte[24], text), 0, list, 0, 28 + Math.min(32, text.length));
        put32(icc, 0, icc.length);
        System.arraycopy("acsp".getBytes(StandardCharsets.ISO_8859_1), 0, icc, 36, 4);
        put32(icc, 128, 1);
        System.arraycopy("desc".getBytes(StandardCharsets.ISO_8859_1), 0, icc, 132, 4);
        put32(icc, 136, 144);
        put32(icc, 140, 60);
        System.arraycopy(list, 0, icc, 144, 60);
        byte[] row = join("mluc".getBytes(StandardCharsets.ISO_8859_1), bytes(0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 12),
                "enUS".getBytes(StandardCharsets.ISO_8859_1), bytes(0, 0, 0, 2, 0, 0, 0, 28, 0, '-'), new byte[30]);
        assertArrayEquals(join(slice(icc, 0, 144), row), ColorProfile.withoutText(icc));
    }

    @Test
    public void jpegLosesTheSmallPictureOfItself() {
        byte[] clean = cleanJpeg();
        byte[] body = slice(clean, 2 + 18, clean.length);
        byte[] small = SECRET.getBytes(StandardCharsets.ISO_8859_1);
        byte[] jfif = segment(0xe0, join("JFIF\0\1\1\0\0\1\0\1".getBytes(StandardCharsets.ISO_8859_1), bytes(4, 3), small));
        byte[] jfxx = segment(0xe0, join("JFXX\0".getBytes(StandardCharsets.ISO_8859_1), bytes(0x13), small));
        byte[] stripped = Metadata.strip(join(bytes(0xff, 0xd8), jfif, jfxx, body), "image/jpeg");
        assertArrayEquals(clean, stripped);
    }

    @Test
    public void jpegKeepsOnlyHowItsColorsAreStored() {
        byte[] clean = cleanJpeg();
        byte[] colors = join("Adobe".getBytes(StandardCharsets.ISO_8859_1), bytes(0, 100, 0, 0, 0, 0, 1));
        byte[] text = SECRET.getBytes(StandardCharsets.ISO_8859_1);
        byte[] tagged = join(slice(clean, 0, 20), segment(0xee, join(colors, text)), segment(0xee, text),
                // Markers no picture uses.
                segment(0xf4, text), segment(0xc8, text), slice(clean, 20, clean.length));
        assertArrayEquals(join(slice(clean, 0, 20), segment(0xee, colors), slice(clean, 20, clean.length)),
                Metadata.strip(tagged, "image/jpeg"));
    }

    @Test
    public void aProfileInSeveralSegmentsIsReadAsOne() {
        byte[] clean = cleanJpeg();
        byte[] tagged = profile(SECRET), blank = profile("");
        // Cut in the middle of the text.
        int cut = 128 + 4 + 36 + 12 + 5;
        byte[] first = "ICC_PROFILE\0\1\2".getBytes(StandardCharsets.ISO_8859_1), second = "ICC_PROFILE\0\2\2".getBytes(StandardCharsets.ISO_8859_1);
        byte[] in = join(slice(clean, 0, 20), segment(0xe2, join(first, slice(tagged, 0, cut))),
                segment(0xe2, join(second, slice(tagged, cut, tagged.length))), slice(clean, 20, clean.length));
        byte[] expected = join(slice(clean, 0, 20), segment(0xe2, join(first, slice(blank, 0, cut))),
                segment(0xe2, join(second, slice(blank, cut, blank.length))), slice(clean, 20, clean.length));
        assertArrayEquals(expected, Metadata.strip(in, "image/jpeg"));
        // One missing: saved again from its pixels.
        assertNull(Metadata.strip(join(slice(clean, 0, 20), segment(0xe2, join(first, slice(tagged, 0, cut))),
                slice(clean, 20, clean.length)), "image/jpeg"));
    }

    private static byte[] packed(byte[] data) {
        java.util.zip.Deflater d = new java.util.zip.Deflater();
        d.setInput(data);
        d.finish();
        byte[] out = new byte[4096];
        return slice(out, 0, d.deflate(out));
    }

    @Test
    public void pngLosesItsProfilesNameAndText() {
        byte[] clean = cleanPng();
        int afterHeader = 8 + 25;
        byte[] tagged = join(slice(clean, 0, afterHeader),
                chunk("iCCP", join((SECRET + "\0\0").getBytes(StandardCharsets.ISO_8859_1), packed(profile(SECRET)))),
                // The colors of a wide or HDR picture, in numbers, and one that says it is that and isn't.
                chunk("cICP", bytes(12, 13, 0, 1)), chunk("gAMA", SECRET.getBytes(StandardCharsets.ISO_8859_1)),
                slice(clean, afterHeader, clean.length));
        byte[] stripped = Metadata.strip(tagged, "image/png");
        assertArrayEquals(join(slice(clean, 0, afterHeader),
                chunk("iCCP", join("ICC\0\0".getBytes(StandardCharsets.ISO_8859_1), packed(profile("")))),
                chunk("cICP", bytes(12, 13, 0, 1)), slice(clean, afterHeader, clean.length)), stripped);
    }

    @Test
    public void webpLosesUnknownChunksInItsFramesToo() {
        byte[] text = SECRET.getBytes(StandardCharsets.ISO_8859_1);
        byte[] vp8x = {0x22, 0, 0, 0, 0, 0, 0, 0, 0, 0}, place = new byte[16], image = {1, 2, 3, 4};
        byte[] tagged = riff(riffChunk("VP8X", vp8x), riffChunk("ICCP", profile(SECRET)), riffChunk("ANIM", new byte[6]),
                riffChunk("NOTE", text), riffChunk("ANMF", join(place, riffChunk("VP8L", image), riffChunk("NOTE", text))));
        assertArrayEquals(riff(riffChunk("VP8X", vp8x), riffChunk("ICCP", profile("")), riffChunk("ANIM", new byte[6]),
                riffChunk("ANMF", join(place, riffChunk("VP8L", image)))), Metadata.strip(tagged, "image/webp"));
    }

    @Test
    public void theFileIsWrittenAgainEvenWhenItsLengthIsTheSame() throws Exception {
        byte[] clean = cleanJpeg();
        byte[] head = "ICC_PROFILE\0\1\1".getBytes(StandardCharsets.ISO_8859_1);
        byte[] tagged = join(slice(clean, 0, 20), segment(0xe2, join(head, profile(SECRET))), slice(clean, 20, clean.length));
        java.io.File file = java.io.File.createTempFile("shot", ".jpg");
        try {
            java.nio.file.Files.write(file.toPath(), tagged);
            assertTrue(Attachments.stripMetadata(file, "image/jpeg"));
            byte[] written = java.nio.file.Files.readAllBytes(file.toPath());
            assertEquals(tagged.length, written.length);
            assertFalse(contains(written, SECRET));
            assertNotNull(Metadata.strip(written, "image/jpeg"));
        } finally {
            file.delete();
        }
    }

    // endregion

    @Test
    public void whatItCantReadIsNotGuessedAt() {
        assertNull(Metadata.strip("not a picture at all".getBytes(StandardCharsets.ISO_8859_1), "image/png"));
        assertNull(Metadata.strip(new byte[]{(byte) 0xff, (byte) 0xd8, (byte) 0xff, (byte) 0xe1, 0x7f}, "image/jpeg"));
        assertNull(Metadata.strip(new byte[4], "image/webp"));
        assertNull(Metadata.strip(new byte[16], "image/heic"));
    }

}
