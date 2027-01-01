package app.southstar21.extension.instagram.liquidglass;

/**
 * Notices a value the app keeps putting back right after we set it, for {@link
 * HeaderBlurController.TopShift}. Each time counts {@link #COST}, each look that finds our value
 * still there takes one off, so the odd reset never adds up and a constant fight is given up
 * after about fifteen frames, for good.
 */
final class HostFight {
    static final int COST = 4;
    static final int LIMIT = 60;

    private int score;
    private boolean lost;

    /** @param putBack whether the app undid our last change since the last look */
    void look(boolean putBack) {
        if (lost) return;
        score = putBack ? score + COST : Math.max(0, score - 1);
        lost = score >= LIMIT;
    }

    /** Whether to leave the value to the app from now on. */
    boolean lost() {
        return lost;
    }

    /**
     * Whether {@code now} is the app's own {@code base} again instead of the {@code applied} value
     * we set. A third value is the app moving on (Explore's topic pills move the list as it
     * scrolls), not a fight.
     */
    static boolean putBack(int now, int applied, int base) {
        return applied != Integer.MIN_VALUE && applied != base && now == base;
    }
}
