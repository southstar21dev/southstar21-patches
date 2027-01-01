package app.southstar21.extension.shared.settings;

import android.graphics.Bitmap;

import java.lang.ref.SoftReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Pictures that are slow to draw and always come out the same (the logo's glass, with its blurs), kept while there
 * is memory for them: a page built again, as going back does, shows the one drawn before. Never recycle one, another
 * page may still show it. For the main thread.
 */
public final class Pictures {
    private static final Map<String, SoftReference<Bitmap>> KEPT = new HashMap<>();

    private Pictures() {
    }

    /** The picture {@code name}, drawn by {@code draw} the first time; the name says all that makes it look different. */
    public static Bitmap get(String name, Supplier<Bitmap> draw) {
        SoftReference<Bitmap> kept = KEPT.get(name);
        Bitmap picture = kept != null ? kept.get() : null;
        if (picture == null || picture.isRecycled()) {
            picture = draw.get();
            KEPT.put(name, new SoftReference<>(picture));
        }
        return picture;
    }
}
