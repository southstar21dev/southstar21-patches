package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** At rest the southstar21 selection stays inside the bar, at its first and last tab too. */
public class InBarTest {
    /** Height 66, Roundness 55, Tab inset 0, Selection width 15, Selection inset 14, Side margin 0, on a 411 dp screen. */
    private static final float WIDE = 411f, HIGH = 66f, ROUND = 0.55f, TAB = WIDE / 5f, W = TAB + 15f, H = HIGH - 2 * 14f;

    private static float at(float cx, float w, float h, float round, float press) {
        return GlassLens.inBar(cx, w, h, Math.min(w, h) / 2f * round, 0f, WIDE, HIGH, HIGH / 2f * round, press);
    }

    @Test
    public void theOuterTabsKeepItInsideAtBothEnds() {
        // Right to left the first tab is the one on the right: the same two places.
        float left = TAB / 2f, right = WIDE - TAB / 2f;
        assertTrue(left - W / 2f < -7f);
        assertEquals(0f, at(left, W, H, ROUND, 0f) - W / 2f, 0.001f);
        assertEquals(WIDE, at(right, W, H, ROUND, 0f) + W / 2f, 0.001f);
        assertEquals(WIDE - at(left, W, H, ROUND, 0f), at(right, W, H, ROUND, 0f), 0.001f);
        // The tabs between them, and a press, change nothing.
        assertEquals(TAB * 1.5f, at(TAB * 1.5f, W, H, ROUND, 0f), 0f);
        assertEquals(left, at(left, W, H, ROUND, 1f), 0f);
    }

    @Test
    public void noCornerSticksOutWhateverItsShape() {
        for (float round : new float[]{0.1f, 0.55f, 1f}) {
            for (float w : new float[]{20f, 38f, W}) {
                for (float h : new float[]{38f, 58f, 66f}) {
                    float r = Math.min(w, h) / 2f * round, cx = at(0f, w, h, round, 0f);
                    for (int i = 0; i <= 90; i++) {
                        double a = Math.toRadians(i);
                        double px = cx - w / 2f + r - r * Math.cos(a), py = HIGH / 2f - h / 2f + r - r * Math.sin(a);
                        assertTrue(round + " " + w + " " + h, inside(px, py, HIGH / 2f * round));
                    }
                }
            }
        }
    }

    @Test
    public void aPressLetsItOutWithoutAJump() {
        float last = at(TAB / 2f, W, H, ROUND, -0.05f);
        for (float press = 0f; press < 1.1f; press += 0.01f) {
            float now = at(TAB / 2f, W, H, ROUND, press);
            assertTrue(now <= last && last - now < 0.1f);
            last = now;
        }
        assertEquals(TAB / 2f, last, 0f);
    }

    @Test
    public void theBuiltInLooksNeverTouchTheLimit() {
        // Tab inset 10 in all of them, Selection width 10, 16 in Bold; its height and the margins don't matter to that.
        for (float wider : new float[]{10f, 16f}) {
            float tab = (WIDE - 20f) / 5f, cx = 10f + tab / 2f;
            assertEquals(cx, at(cx, tab + wider, HIGH - 8f, 1f, 0f), 0f);
        }
    }

    @Test
    public void aFastGlideIsNeverHeldBackInTheDefaultLook() {
        float tab = (WIDE - 20f) / 5f, w = tab + 10f, h = HIGH - 8f, last = WIDE - 10f - tab / 2f;
        // On its way there, on it, and past it as far as the spring swings (about 13 dp, over all five tabs).
        for (float x : new float[]{last - 30f, last, last + 4f, last + 13f}) {
            for (float press = 0f; press <= 1f; press += 0.05f) {
                assertEquals(x, GlassLens.dropAt(x, Math.min(x, last), w, h, h / 2f, 0f, WIDE, HIGH, HIGH / 2f, press), 0f);
            }
        }
        // By the size it's stretched to it would be: why the size at rest is asked for.
        assertTrue(at(last, w * 1.2f, h, 1f, 0.3f) < last);
    }

    @Test
    public void theLimitMovesOnlyASelectionThatSticksOut() {
        // Row 10's look: at rest on the last tab inside, a swing past it goes as far as it always did.
        float last = WIDE - TAB / 2f, r = H / 2f * ROUND;
        float rest = GlassLens.dropAt(last, last, W, H, r, 0f, WIDE, HIGH, HIGH / 2f * ROUND, 0f);
        float past = GlassLens.dropAt(last + 4f, last, W, H, r, 0f, WIDE, HIGH, HIGH / 2f * ROUND, 0f);
        assertEquals(WIDE, rest + W / 2f, 0.001f);
        assertEquals(4f, past - rest, 0.001f);
    }

    /** In the bar's top left corner. */
    private static boolean inside(double x, double y, double radius) {
        if (x < -0.001 || y < -0.001) return false;
        return x >= radius || y >= radius || Math.hypot(radius - x, radius - y) <= radius + 0.001;
    }
}
