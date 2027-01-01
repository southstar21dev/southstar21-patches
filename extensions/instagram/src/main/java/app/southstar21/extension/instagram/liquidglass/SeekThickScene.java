package app.southstar21.extension.instagram.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;

/**
 * The bottom of a reel, close up, with the real glass seek bar: a finger lands a little above it and
 * drags. The thicker one is taken hold of from there; the thin one only once the finger is on it.
 */
@SuppressLint("ViewConstructor")
final class SeekThickScene extends SeekScene {
    private static final long OFF_MS = 7000, ON_MS = 4400;
    /** Where the reel is as a finger comes, how far the finger takes it, and what plays in a second. */
    private static final float AT = 0.28f, TO = 0.72f, PLAYS = 0.012f;

    SeekThickScene(Activity activity) {
        super(activity, LiquidGlassNavBarPatch.REELS_SEEK_THICK);
    }

    @Override
    protected void paintScene(Canvas c) {
        float left = 22f, right = w - 22f, cy = h - 50f, above = cy - 36f;
        boolean on = on(LiquidGlassNavBarPatch.REELS_SEEK_THICK);
        long period = on ? ON_MS : OFF_MS, t = act(period);
        // Off, a first try from above gets nothing, and a second one is right on the bar.
        long grab = on ? 600 : 3200;
        boolean held = !resting() && t >= grab && t < grab + 2800;

        float p = AT;
        if (!resting()) {
            float start = AT + PLAYS * grab / 1000f, end = AT - PLAYS * (period - grab - 2800) / 1000f;
            if (t < grab) p = AT + PLAYS * t / 1000f;
            else if (held) p = t < grab + 1500 ? lerp(start, TO, span(t, grab + 300, grab + 1300)) : lerp(TO, end, span(t, grab + 1600, grab + 2600));
            else p = end + PLAYS * (t - grab - 2800) / 1000f;
        }

        drawReel(c, left, right, cy, p, held, shown(), 0f);

        if (resting()) return;
        float x = lerp(left, right, p);
        finger(c, x, on ? above : cy + 4f, during(t, grab - 200, grab + 3000, 200));
        if (!on) finger(c, lerp(lerp(left, right, AT), lerp(left, right, 0.55f), span(t, 900, 1700)), above, during(t, 400, 2200, 200));
    }
}
