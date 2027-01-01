package app.southstar21.extension.shared.settings;

import android.os.SystemClock;
import android.util.Log;
import android.view.View;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Builds a long list of rows without holding up the keyboard or a frame: what fills a screen at once, the rest a
 * few rows a frame. For search, where one letter can match a hundred settings, each a row of several views, and the
 * next letter throws them all away again.
 */
public final class LateRows {
    /** More than a screen of them. */
    static final int FIRST = 14;
    /** How long a frame may be spent on more rows. */
    static final long SLICE_MS = 4;

    private final Consumer<Runnable> nextFrame;
    private final LongSupplier clock;
    /** Counts the lists: one still being built stops when the next one starts. */
    private int list;

    public LateRows(View on) {
        this(on::postOnAnimation, SystemClock::uptimeMillis);
    }

    /** As above, the rest starting only after {@code wait} ms: once a page has slid in. */
    public LateRows(View on, long wait) {
        this(new Consumer<Runnable>() {
            private boolean waited;

            @Override
            public void accept(Runnable more) {
                if (waited) {
                    on.postOnAnimation(more);
                    return;
                }
                waited = true;
                on.postDelayed(more, wait);
            }
        }, SystemClock::uptimeMillis);
    }

    LateRows(Consumer<Runnable> nextFrame, LongSupplier clock) {
        this.nextFrame = nextFrame;
        this.clock = clock;
    }

    /** Runs {@code steps} in order, each adding a view or a few; {@code atOnce} for all of them right now. */
    public void build(List<Runnable> steps, boolean atOnce) {
        int mine = ++list;
        int now = atOnce ? steps.size() : Math.min(FIRST, steps.size());
        for (int i = 0; i < now; i++) steps.get(i).run();
        if (now < steps.size()) nextFrame.accept(() -> more(steps, now, mine));
    }

    /** What was still to come of the list being built is left out. */
    public void stop() {
        list++;
    }

    private void more(List<Runnable> steps, int from, int mine) {
        if (mine != list) return;
        long end = clock.getAsLong() + SLICE_MS;
        int i = from;
        try {
            do steps.get(i++).run(); while (i < steps.size() && clock.getAsLong() < end);
        } catch (Throwable t) {
            // Nothing above catches here: the rows so far stay, and the app stays open.
            Log.e("southstar21/LateRows", "Row failed", t);
            return;
        }
        int next = i;
        if (next < steps.size()) nextFrame.accept(() -> more(steps, next, mine));
    }
}
