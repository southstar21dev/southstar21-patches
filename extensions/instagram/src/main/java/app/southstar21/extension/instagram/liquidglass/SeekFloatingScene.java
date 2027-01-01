package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;

/**
 * The bottom of a reel, close up: the seek bar runs from edge to edge, or floats as a thin line in line
 * with the caption. A finger drags either one the same way.
 */
@SuppressLint("ViewConstructor")
final class SeekFloatingScene extends SeekScene {
    private static final long LOOP_MS = 5200, GRAB_MS = 1500, HELD_MS = 2400;
    /** Where the reel is at first, how far the finger takes it, and what plays in a second. */
    private static final float AT = 0.3f, TO = 0.72f, PLAYS = 0.02f;

    SeekFloatingScene(Activity activity) {
        super(activity, LiquidGlassNavBarPatch.REELS_SEEK_FLOATING);
    }

    @Override
    protected void paintScene(Canvas c) {
        float cy = h - 44f, in = 16f * CLOSE * shown();
        long t = act(LOOP_MS);
        boolean held = !resting() && t >= GRAB_MS && t < GRAB_MS + HELD_MS;
        float p = AT;
        if (!resting()) {
            float start = AT + PLAYS * GRAB_MS / 1000f, end = AT - PLAYS * (LOOP_MS - GRAB_MS - HELD_MS) / 1000f;
            if (t < GRAB_MS) p = AT + PLAYS * t / 1000f;
            else if (held) p = t < GRAB_MS + 1200 ? lerp(start, TO, span(t, GRAB_MS + 200, GRAB_MS + 1000))
                    : lerp(TO, end, span(t, GRAB_MS + 1300, GRAB_MS + 2100));
            else p = end + PLAYS * (t - GRAB_MS - HELD_MS) / 1000f;
        }
        drawReel(c, 0f, w, cy, p, held, 0f, shown());
        if (!resting()) finger(c, lerp(in, w - in, p), cy + 4f, during(t, GRAB_MS - 200, GRAB_MS + HELD_MS + 200, 200));
    }
}
