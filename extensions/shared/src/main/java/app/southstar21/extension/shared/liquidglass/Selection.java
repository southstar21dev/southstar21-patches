package app.southstar21.extension.shared.liquidglass;

/** The selected tab's capsule next to the end of the bar. */
public final class Selection {
    private Selection() {
    }

    /**
     * How wide a capsule {@code width} wide is where the end of the bar would push it {@code pushed} off its tab:
     * it loses that much on both sides, and stays in the middle of the tab. Never narrower than {@code least}.
     */
    public static float narrowed(float width, float pushed, float least) {
        return pushed == 0f ? width : Math.max(Math.min(width, least), width - 2f * Math.abs(pushed));
    }

    /** How far a capsule {@code width} wide in the middle of {@code at} has to move to lie between two ends. */
    public static float pushed(float at, float width, float left, float right) {
        return Math.max(left + width / 2f, Math.min(right - width / 2f, at)) - at;
    }
}
