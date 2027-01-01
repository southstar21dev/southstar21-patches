package app.southstar21.extension.instagram.download;

import java.util.ArrayList;
import java.util.List;

/**
 * The springs of one moving thing, stepped together once per frame. All are numbers without a unit;
 * the ones that are places are in dp.
 */
final class Springs {
    /** Longer than a frame ever should be: after a hitch it goes on from where it was, without a jump. */
    private static final float LONGEST_FRAME = 0.034f;
    private static final float STEP = 0.004f;

    /** One number on its way to where it should be. */
    static final class Spring {
        float x, v, to;
        private float stiffness = 150f, damping = 0.82f, late;

        void to(float target, float stiffness, float damping, float late) {
            this.stiffness = stiffness;
            this.damping = damping;
            this.late = late;
            to = target;
        }

        void to(float target, float stiffness, float damping) {
            to(target, stiffness, damping, 0f);
        }

        /** Follows a target that moves by itself, keeping how it moves there. */
        void follow(float target) {
            to = target;
        }

        void snap(float value) {
            x = to = value;
            v = late = 0f;
        }

        /** Between 0 and 1, for what can't be more than there or less than gone. */
        float part() {
            return Math.max(0f, Math.min(1f, x));
        }

        boolean resting() {
            return x == to && v == 0f;
        }

        /** @return whether it still moves */
        private boolean step(float dt) {
            if (resting()) return false;
            if (late > 0f) {
                late -= dt;
                return true;
            }
            int steps = Math.max(1, (int) Math.ceil(dt / STEP));
            float h = dt / steps, friction = 2f * damping * (float) Math.sqrt(stiffness);
            for (int i = 0; i < steps; i++) {
                v += (-stiffness * (x - to) - friction * v) * h;
                x += v * h;
            }
            float close = 0.0008f * Math.max(1f, Math.abs(to));
            if (Math.abs(v) < close * 8f && Math.abs(x - to) < close) {
                x = to;
                v = 0f;
                return false;
            }
            return true;
        }
    }

    private final List<Spring> all = new ArrayList<>();
    /** Without animations everything is at once where it should be. */
    private final boolean still;

    Springs(boolean still) {
        this.still = still;
    }

    Spring add(float value) {
        Spring s = new Spring();
        s.snap(value);
        all.add(s);
        return s;
    }

    /** Moves all of them on by {@code seconds}. @return whether any still moves */
    boolean step(float seconds) {
        float dt = Math.min(LONGEST_FRAME, seconds);
        boolean moving = false;
        for (int i = 0; i < all.size(); i++) {
            Spring s = all.get(i);
            if (still) s.snap(s.to);
            else moving |= s.step(dt);
        }
        return moving;
    }
}
