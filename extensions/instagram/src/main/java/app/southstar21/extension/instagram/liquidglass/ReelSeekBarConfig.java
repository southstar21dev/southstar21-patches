package app.southstar21.extension.instagram.liquidglass;

import android.util.Log;

/**
 * Keeps a seek bar under every reel. Instagram gives short reels none, or one hidden until you
 * hold the reel, going by two server settings: the shortest reel that gets a bar, and whether a
 * short reel's bar is the hidden kind. The patch hands each read of them here: {@link #ask} with
 * the setting's key just before, {@link #answer} with the value right after. Reads of anything
 * else made the same way (the ads' own values among them) keep their value.
 *
 * <p>Instagram may read them off the main thread, so the key asked is kept per thread, and taken
 * by the answer that follows it.
 */
public final class ReelSeekBarConfig {
    private static final ThreadLocal<long[]> asked = new ThreadLocal<>();

    private ReelSeekBarConfig() {
    }

    // The two methods below are overwritten by the patch with the settings' keys in this build.

    public static long minSecondsKey() {
        return 0L;
    }

    public static long hiddenKey() {
        return 0L;
    }

    @SuppressWarnings("unused")
    public static void ask(long key) {
        long[] slot = asked.get();
        if (slot == null) {
            slot = new long[1];
            asked.set(slot);
        }
        slot[0] = key;
    }

    /** The shortest reel that gets a seek bar, in seconds: one, for every reel with a length. */
    @SuppressWarnings("unused")
    public static long answer(long value) {
        long key = take();
        try {
            if (key != 0L && key == minSecondsKey() && on()) return Math.min(value, 1L);
        } catch (Throwable t) {
            Log.e(LiquidGlassNavBarPatch.TAG, "Seek bar setting failed", t);
        }
        return value;
    }

    /** Whether a short reel's seek bar is hidden until a hold: no. */
    @SuppressWarnings("unused")
    public static boolean answer(boolean value) {
        long key = take();
        try {
            if (key != 0L && key == hiddenKey() && on()) return false;
        } catch (Throwable t) {
            Log.e(LiquidGlassNavBarPatch.TAG, "Seek bar setting failed", t);
        }
        return value;
    }

    /** The key asked just before, once: a read the patch didn't see asked for keeps its value. */
    private static long take() {
        long[] slot = asked.get();
        if (slot == null) return 0L;
        long key = slot[0];
        slot[0] = 0L;
        return key;
    }

    private static boolean on() {
        return LiquidGlassNavBarPatch.EFFECTS.isActive() && LiquidGlassNavBarPatch.REELS_SEEK_ALWAYS.get();
    }
}
