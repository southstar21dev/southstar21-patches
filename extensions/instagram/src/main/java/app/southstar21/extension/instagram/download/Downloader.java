package app.southstar21.extension.instagram.download;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.media.MediaCodec;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.media.MediaMuxer;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import app.southstar21.extension.shared.Background;

/**
 * Loads a photo, a video or its sound and puts it in the gallery, off the main thread. Nothing half
 * loaded is left behind.
 */
final class Downloader {
    private static final String TAG = "southstar21/Download";
    private static final int CONNECT_MS = 15_000, READ_MS = 30_000, TRIES = 2, SCAN_MS = 5_000;
    static final String PICTURES = Environment.DIRECTORY_PICTURES, MOVIES = Environment.DIRECTORY_MOVIES,
            MUSIC = Environment.DIRECTORY_MUSIC;
    /** More than any video Instagram takes, so a server that never stops can't fill the phone. */
    private static final long MAX_BYTES = 4L * 1024 * 1024 * 1024;

    /** A file in the gallery. */
    static final class Saved {
        /** Null if the phone didn't say where it put it. */
        final Uri uri;
        final String mime;

        Saved(Uri uri, String mime) {
            this.uri = uri;
            this.mime = mime;
        }
    }

    /** Told how much of a file is there, from 0 to 1, on the thread that loads it. */
    interface Progress {
        void at(float part);
    }

    /** Neither the sound's own stream nor the video has any sound in it. */
    static final class NoSound extends IOException {
        NoSound(String found) {
            super("No audio stream" + found);
        }
    }

    /** Instagram answered, but not with the file. */
    static final class Refused extends IOException {
        Refused(int code) {
            super("Server said " + code);
        }
    }

    private Downloader() {
    }

    static void say(Context app, String text) {
        Background.post(() -> Toast.makeText(app, text, Toast.LENGTH_SHORT).show());
    }

    /**
     * Saves one photo, or what's to {@code keep} of a video. Takes as long as the network does: never
     * on the main thread. {@code name} is the file's name without its ending.
     */
    static Saved save(Context app, Item item, Job.Keep keep, String name, Progress progress) throws Exception {
        if (!item.video) return picture(app, item.file, name, progress);
        switch (keep) {
            case COVER:
                if (item.cover == null) throw new IOException("No cover");
                return picture(app, item.cover, name, progress);
            case SOUND:
                return sound(app, item, name, progress);
            default:
                return video(app, item, name, progress);
        }
    }

    private static Saved picture(Context app, Rendition from, String name, Progress progress) throws IOException {
        HttpURLConnection c = open(from.url);
        try {
            String mime = type(c), ending = Item.imageEnding(mime);
            if (ending == null) throw new IOException("Not a photo: " + mime);
            return write(app, name + "." + ending, mime, PICTURES, out -> copy(c, out, progress));
        } finally {
            c.disconnect();
        }
    }

    private static Saved video(Context app, Item item, String name, Progress progress) throws Exception {
        if (item.streams != null) {
            try {
                File joined = join(app, item.streams, progress);
                try {
                    return write(app, name + ".mp4", "video/mp4", MOVIES, out -> copy(joined, out));
                } finally {
                    delete(joined);
                }
            } catch (Exception e) {
                if (item.file == null) throw e;
                Log.w(TAG, "The sharper version didn't work, saving the ordinary one", e);
            }
        }
        HttpURLConnection c = open(item.file.url);
        try {
            String mime = type(c);
            if (mime != null && (mime.startsWith("text/") || mime.startsWith("image/"))) {
                throw new IOException("Not a video: " + mime);
            }
            return write(app, name + ".mp4", "video/mp4", MOVIES, out -> copy(c, out, progress));
        } finally {
            c.disconnect();
        }
    }

    /**
     * The sound as an M4A: from its own stream, or if that has none or doesn't come, taken out of
     * the video, as it is.
     */
    private static Saved sound(Context app, Item item, String name, Progress progress) throws Exception {
        List<String> from = new ArrayList<>(2);
        if (item.sound != null) from.add(item.sound);
        if (item.file != null) from.add(item.file.url);
        IOException failed = null;
        NoSound none = new NoSound("");
        for (String address : from) {
            File whole = null, sound = null;
            try {
                whole = fetch(app, address, progress);
                sound = temporary(app, ".m4a");
                mux(null, whole, sound);
                File ready = sound;
                return write(app, name + ".m4a", "audio/mp4", MUSIC, out -> copy(ready, out));
            } catch (NoSound e) {
                Log.w(TAG, (address.equals(item.sound) ? "The sound's stream" : "The video") + ": " + e.getMessage()); // i18n: skip
                none = e;
            } catch (IOException e) {
                Log.w(TAG, "Couldn't take the sound from " + (address.equals(item.sound) ? "its stream" : "the video"), e); // i18n: skip
                failed = e;
            } finally {
                delete(whole);
                delete(sound);
            }
        }
        if (failed != null) throw failed;
        throw none;
    }

    // region Loading

    private static HttpURLConnection open(String address) throws IOException {
        IOException last = null;
        for (int i = 0; i < TRIES; i++) {
            HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
            try {
                c.setConnectTimeout(CONNECT_MS);
                c.setReadTimeout(READ_MS);
                // Without this the length isn't known, so a cut off file would look whole.
                c.setRequestProperty("Accept-Encoding", "identity");
                int code = c.getResponseCode();
                if (code == HttpURLConnection.HTTP_OK) return c;
                throw new Refused(code);
            } catch (IOException e) {
                c.disconnect();
                last = e;
            }
        }
        throw last;
    }

    private static String type(HttpURLConnection c) {
        String type = c.getContentType();
        if (type == null) return null;
        int end = type.indexOf(';');
        return (end < 0 ? type : type.substring(0, end)).trim().toLowerCase(Locale.ROOT);
    }

    private static void copy(HttpURLConnection from, OutputStream to, Progress progress) throws IOException {
        try (InputStream in = from.getInputStream()) {
            copy(in, to, from.getContentLengthLong(), progress);
        }
    }

    private static void copy(File from, OutputStream to) throws IOException {
        try (InputStream in = new FileInputStream(from)) {
            copy(in, to, from.length(), null);
        }
    }

    /** Copies everything. {@code length} is how much there should be, or below 0 if that's not known. */
    static void copy(InputStream in, OutputStream out, long length, Progress progress) throws IOException {
        byte[] buffer = new byte[64 * 1024];
        long total = 0;
        for (int n; (n = in.read(buffer)) >= 0; ) {
            total += n;
            if (total > MAX_BYTES) throw new IOException("Too large");
            out.write(buffer, 0, n);
            if (progress != null && length > 0) progress.at(Math.min(1f, (float) total / length));
        }
        if (total == 0) throw new IOException("Empty");
        if (length >= 0 && total != length) throw new IOException("Cut off at " + total + " of " + length);
    }

    // endregion

    // region Joining picture and sound

    private static File temporary(Context app, String ending) throws IOException {
        File dir = new File(app.getCacheDir(), "southstar21_download");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Can't create " + dir);
        return File.createTempFile("part", ending, dir);
    }

    private static void delete(File file) {
        if (file != null && file.exists() && !file.delete()) Log.w(TAG, "Couldn't delete a temporary file");
    }

    private static File fetch(Context app, String address, Progress progress) throws IOException {
        File file = temporary(app, ".mp4");
        HttpURLConnection c = null;
        boolean done = false;
        try {
            c = open(address);
            try (OutputStream out = new FileOutputStream(file)) {
                copy(c, out, progress);
            }
            done = true;
            return file;
        } finally {
            if (c != null) c.disconnect();
            if (!done) delete(file);
        }
    }

    private static File join(Context app, Dash streams, Progress progress) throws Exception {
        File video = null, audio = null, out = null;
        boolean done = false;
        try {
            // The picture is nearly all of it.
            video = fetch(app, streams.video.url, f -> progress.at(f * 0.9f));
            audio = streams.audio == null ? null : fetch(app, streams.audio, f -> progress.at(0.9f + f * 0.1f));
            out = temporary(app, ".mp4");
            mux(video, audio, out);
            done = true;
            return out;
        } finally {
            delete(video);
            delete(audio);
            if (!done) delete(out);
        }
    }

    /**
     * Puts the picture of {@code video} and the sound of {@code audio} into one file, as they are.
     * Either can be null, for a file with only the other.
     */
    static void mux(File video, File audio, File out) throws IOException {
        MediaExtractor picture = video == null ? null : new MediaExtractor(),
                sound = audio == null ? null : new MediaExtractor();
        MediaMuxer muxer = null;
        boolean started = false;
        try {
            MediaFormat pictureFormat = picture == null ? null : select(picture, video, "video/");
            MediaFormat soundFormat = sound == null ? null : select(sound, audio, "audio/");
            muxer = new MediaMuxer(out.getAbsolutePath(), MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            int pictureTrack = pictureFormat == null ? -1 : muxer.addTrack(pictureFormat);
            int soundTrack = soundFormat == null ? -1 : muxer.addTrack(soundFormat);
            muxer.start();
            started = true;
            ByteBuffer buffer = ByteBuffer.allocateDirect(Math.max(size(pictureFormat), size(soundFormat)));
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            boolean morePicture = picture != null, moreSound = sound != null;
            long start = start(morePicture ? picture.getSampleTime() : 0, moreSound ? sound.getSampleTime() : 0);
            // Whichever comes first in time, so the file plays without jumping around in it.
            while (morePicture || moreSound) {
                boolean takePicture = morePicture
                        && (!moreSound || picture.getSampleTime() <= sound.getSampleTime());
                boolean more = sample(takePicture ? picture : sound, muxer, takePicture ? pictureTrack : soundTrack,
                        buffer, info, start);
                if (takePicture) morePicture = more;
                else moreSound = more;
            }
            started = false;
            muxer.stop();
        } finally {
            if (picture != null) picture.release();
            if (sound != null) sound.release();
            if (muxer != null) {
                try {
                    if (started) muxer.stop();
                } catch (RuntimeException ignored) {
                    // Already failing: the file is thrown away.
                }
                muxer.release();
            }
        }
    }

    private static MediaFormat select(MediaExtractor extractor, File file, String kind) throws IOException {
        extractor.setDataSource(file.getAbsolutePath());
        StringBuilder found = new StringBuilder();
        for (int i = 0; i < extractor.getTrackCount(); i++) {
            MediaFormat format = extractor.getTrackFormat(i);
            String mime = format.getString(MediaFormat.KEY_MIME);
            found.append(' ').append(mime);
            if (mime == null || !mime.startsWith(kind)) continue;
            extractor.selectTrack(i);
            // Not the time: AAC may start a little before zero.
            if (extractor.getSampleTrackIndex() < 0) break;
            return format;
        }
        String what = " in" + (found.length() == 0 ? " an empty file" : found); // i18n: skip
        if (kind.startsWith("audio")) throw new NoSound(what);
        throw new IOException("No " + kind + " stream" + what);
    }

    /**
     * What to take off every time so that none is below zero, which the muxer refuses. The same for
     * picture and sound, so they stay together. 0 when both start at or after zero.
     */
    static long start(long picture, long sound) {
        return Math.min(0, Math.min(picture, sound));
    }

    private static int size(MediaFormat format) {
        int least = 4 * 1024 * 1024;
        if (format == null || !format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) return least;
        return Math.max(least, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE));
    }

    /** Moves one piece over. False once there are no more. */
    private static boolean sample(MediaExtractor from, MediaMuxer to, int track, ByteBuffer buffer,
                                  MediaCodec.BufferInfo info, long start) {
        int n = from.readSampleData(buffer, 0);
        if (n < 0) return false;
        boolean key = (from.getSampleFlags() & MediaExtractor.SAMPLE_FLAG_SYNC) != 0;
        info.set(0, n, Math.max(0, from.getSampleTime() - start), key ? MediaCodec.BUFFER_FLAG_KEY_FRAME : 0);
        to.writeSampleData(track, buffer, info);
        return from.advance();
    }

    // endregion

    // region The gallery

    private interface Content {
        void write(OutputStream out) throws IOException;
    }

    private static Saved write(Context app, String name, String mime, String folder, Content content) throws IOException {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return new Saved(writeFile(app, folder, name, mime, content), mime);
        }
        ContentResolver resolver = app.getContentResolver();
        ContentValues values = new ContentValues();
        values.put(MediaStore.MediaColumns.DISPLAY_NAME, name);
        values.put(MediaStore.MediaColumns.MIME_TYPE, mime);
        values.put(MediaStore.MediaColumns.RELATIVE_PATH, folder + "/Instagram");
        values.put(MediaStore.MediaColumns.IS_PENDING, 1);
        String disk = MediaStore.VOLUME_EXTERNAL_PRIMARY;
        Uri uri = resolver.insert(MOVIES.equals(folder) ? MediaStore.Video.Media.getContentUri(disk)
                : MUSIC.equals(folder) ? MediaStore.Audio.Media.getContentUri(disk)
                : MediaStore.Images.Media.getContentUri(disk), values);
        if (uri == null) throw new IOException("The gallery refused the file");
        boolean done = false;
        try {
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) throw new IOException("The gallery gave no file");
                content.write(out);
            }
            values.clear();
            values.put(MediaStore.MediaColumns.IS_PENDING, 0);
            resolver.update(uri, values, null, null);
            done = true;
            return new Saved(uri, mime);
        } finally {
            if (!done) resolver.delete(uri, null, null);
        }
    }

    /** Android 9 has no gallery that takes files itself: the file is written next to the others. */
    private static Uri writeFile(Context app, String folder, String name, String mime, Content content)
            throws IOException {
        File dir = new File(Environment.getExternalStoragePublicDirectory(folder), "Instagram");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("Can't create " + dir);
        File file = free(dir, name);
        boolean done = false;
        try {
            try (OutputStream out = new FileOutputStream(file)) {
                content.write(out);
            }
            done = true;
        } finally {
            if (!done) delete(file);
        }
        // The gallery's address of it, to open or share it. The file is there without it too.
        Uri[] found = {null};
        CountDownLatch scanned = new CountDownLatch(1);
        MediaScannerConnection.scanFile(app, new String[]{file.getAbsolutePath()}, new String[]{mime}, (path, uri) -> {
            found[0] = uri;
            scanned.countDown();
        });
        try {
            return scanned.await(SCAN_MS, TimeUnit.MILLISECONDS) ? found[0] : null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }

    /** A file in {@code dir} that doesn't exist yet: "name.jpg", then "name (1).jpg" and so on. */
    static File free(File dir, String name) {
        File file = new File(dir, name);
        int dot = name.lastIndexOf('.');
        for (int i = 1; file.exists(); i++) {
            file = new File(dir, name.substring(0, dot) + " (" + i + ")" + name.substring(dot));
        }
        return file;
    }

    // endregion
}
