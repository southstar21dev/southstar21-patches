package app.southstar21.extension.instagram.liquidglass;

import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import app.southstar21.extension.shared.Errors;

/** A drawable of ours on Instagram's own views: after an error it draws only {@link #drawPlain}, and Instagram goes on (see {@link Guard}). */
abstract class GuardedDrawable extends Drawable {
    private final Guard guard = new Guard(t -> Errors.caught("Liquid Glass: " + part(), t));

    @Override
    public final void draw(Canvas canvas) {
        int depth = canvas.getSaveCount();
        if (!guard.broken()) {
            try {
                drawNow(canvas);
                return;
            } catch (Throwable t) {
                guard.caught(t, canvas, depth);
            }
        }
        try {
            drawPlain(canvas);
        } catch (Throwable t) {
            guard.caught(t, canvas, depth);
        }
    }

    /** Drawn once {@link #drawNow} has failed: nothing, unless something has to be there. */
    void drawPlain(Canvas canvas) {
    }

    /** What it belongs to, for the Health page. */
    abstract String part();

    abstract void drawNow(Canvas canvas);

    final boolean broken() {
        return guard.broken();
    }
}
