package app.southstar21.extension.shared.bar;

import android.view.View;

import app.southstar21.extension.shared.liquidglass.Spring;

/**
 * How a button gives under a finger in a bar that has buttons only: its icon dips on a soft round light, and
 * springs back once the finger is gone. Steps as it is drawn.
 */
final class ButtonGive {
    /** The light's radius at rest on the button, and the most it swells to with the spring. */
    private static final float RADIUS_DP = 21f, MOST_DP = 23.5f;
    /** Free room between the light and the bar's edge. */
    private static final float EDGE_DP = 3f;
    private static final float DIP = 0.14f;
    /** A quick tap still dips this far before it springs back. */
    private static final float SEEN = 0.85f;
    /** Not drawn for this long, a release has nothing left to show. */
    private static final long GONE_NS = 250_000_000L;

    private final View icon;
    private final Spring press = new Spring(620f, 0.52f, 0.004f);
    private boolean lifted = true;
    private long last;
    /** How high the bar is where the button is, in the icon's own px. */
    private float room;

    ButtonGive(View icon) {
        this.icon = icon;
    }

    void press(boolean down, float room) {
        if (down) {
            this.room = room;
            lifted = false;
            press.target = 1f;
        } else if (!lifted) {
            lifted = true;
            if (press.value >= SEEN) press.target = 0f;
        } else {
            return;
        }
        last = 0;
        icon.postInvalidateOnAnimation();
    }

    void step(long now, boolean animates) {
        if (press.isAtRest() && press.target == press.value && !(lifted && press.target > 0f)) return;
        if (last != 0 && lifted && now - last > GONE_NS) {
            press.snap(0f);
            return;
        }
        if (animates) press.step(last == 0 ? 1f / 120f : Math.min((now - last) / 1e9f, 1f / 30f));
        else press.snap(lifted ? 0f : 1f);
        last = now;
        if (lifted && press.value >= SEEN) press.target = 0f;
        if (!press.isAtRest() || lifted && press.target > 0f) icon.postInvalidateOnAnimation();
    }

    /** 0 to 1. */
    float light() {
        return Math.max(0f, Math.min(1f, press.value));
    }

    /** In px, 0 for none. Never past the bar's edge or the icon's view. */
    float lightRadius(float density) {
        if (press.value <= 0.01f) return 0f;
        float swell = 0.7f + 0.3f * press.value;
        return Math.min(Math.min(RADIUS_DP * swell, MOST_DP) * density, room / 2f - EDGE_DP * density);
    }

    float iconScale() {
        return 1f - DIP * press.value;
    }
}
