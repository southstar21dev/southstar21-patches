package app.southstar21.extension.instagram.download;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.function.Consumer;

import app.southstar21.extension.shared.Background;

/** Loads the small pictures the sheet shows. They're only kept while it does. */
final class Previews {
    private static final String TAG = "southstar21/Download";
    private static final int TIMEOUT_MS = 10_000, MOST_BYTES = 12 * 1024 * 1024;

    private Previews() {
    }

    /** Hands over {@code from}, at least {@code width} pixels wide if it is, on the main thread. Nothing if it can't be loaded. */
    static void load(Rendition from, int width, Consumer<Bitmap> then) {
        if (from == null) return;
        Background.run(() -> {
            try {
                byte[] data = bytes(from.url);
                BitmapFactory.Options o = new BitmapFactory.Options();
                o.inJustDecodeBounds = true;
                BitmapFactory.decodeByteArray(data, 0, data.length, o);
                o.inJustDecodeBounds = false;
                o.inSampleSize = sample(o.outWidth, width);
                Bitmap picture = BitmapFactory.decodeByteArray(data, 0, data.length, o);
                if (picture != null) Background.post(() -> then.accept(picture));
            } catch (Throwable t) {
                Log.w(TAG, "No preview", t);
            }
        });
    }

    /** The largest power of two that still leaves {@code wanted} pixels of {@code has}. */
    static int sample(int has, int wanted) {
        int sample = 1;
        while (wanted > 0 && has / (sample * 2) >= wanted) sample *= 2;
        return sample;
    }

    private static byte[] bytes(String address) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(address).openConnection();
        try {
            c.setConnectTimeout(TIMEOUT_MS);
            c.setReadTimeout(TIMEOUT_MS);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            try (InputStream in = c.getInputStream()) {
                byte[] buffer = new byte[32 * 1024];
                for (int n; (n = in.read(buffer)) >= 0; ) {
                    out.write(buffer, 0, n);
                    if (out.size() > MOST_BYTES) throw new IllegalStateException("Too large for a preview");
                }
            }
            return out.toByteArray();
        } finally {
            c.disconnect();
        }
    }
}
