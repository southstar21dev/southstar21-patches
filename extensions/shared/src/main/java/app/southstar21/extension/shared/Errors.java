package app.southstar21.extension.shared;

import android.util.Log;

import java.util.function.BiConsumer;

/**
 * Where an error goes that was caught in the shared parts, so the app around them goes on: to the app's own
 * record of what stopped working, or the log. Without its message, which may quote what someone typed or was sent.
 */
public final class Errors {
    private static volatile BiConsumer<String, Throwable> to;

    private Errors() {
    }

    /** {@code report} hears what failed, in a few words, and the error, on any thread. */
    public static void to(BiConsumer<String, Throwable> report) {
        to = report;
    }

    /** Never throws. */
    public static void caught(String what, Throwable t) {
        try {
            Throwable plain = plain(t);
            BiConsumer<String, Throwable> report = to;
            if (report != null) report.accept(what, plain);
            else Log.e("southstar21", what + " stopped", plain); // i18n: skip
        } catch (Throwable ignored) {
            // Never more trouble than the error itself.
        }
    }

    /** What it was and where, its causes included, without a word of its own. */
    static Throwable plain(Throwable t) {
        Throwable first = null, last = null;
        for (int depth = 0; t != null && depth < 5; t = t.getCause(), depth++) {
            Throwable one = new Throwable(t.getClass().getName());
            one.setStackTrace(t.getStackTrace());
            if (first == null) first = one;
            else last.initCause(one);
            last = one;
        }
        return first;
    }
}
