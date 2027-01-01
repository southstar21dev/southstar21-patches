package app.southstar21.extension.instagram.liquidglass;

import android.graphics.Canvas;

import java.util.function.Consumer;

/**
 * Between the bar's own code and Instagram: Android calls that code to draw and for touches, and an
 * error thrown back there closes Instagram. The first one ends the bar's effects instead: from then
 * on they do and draw nothing, and whoever put them up is told, once.
 */
final class Guard {
    private final Consumer<Throwable> stopped;
    private boolean broken;

    Guard(Consumer<Throwable> stopped) {
        this.stopped = stopped;
    }

    boolean broken() {
        return broken;
    }

    void caught(Throwable error) {
        if (broken) return;
        broken = true;
        stopped.accept(error);
    }

    /** The same while drawing: what was saved on {@code canvas} since {@code depth} goes with it. */
    void caught(Throwable error, Canvas canvas, int depth) {
        if (canvas.getSaveCount() > depth) canvas.restoreToCount(depth);
        caught(error);
    }
}
