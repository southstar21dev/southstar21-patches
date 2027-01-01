package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.shared.settings.ColorMath;

/** At rest the southstar21 selection stays inside the bar, at its first and last tab too. */
public class InBarTest {
    /** Height 66, Roundness 55, Tab inset 0, Selection width 15, Selection inset 14, Side margin 0, on a 411 dp screen. */
    private static final float WIDE = 411f, HIGH = 66f, ROUND = 0.55f, TAB = WIDE / 5f, W = TAB + 15f, H = HIGH - 2 * 14f;

    private static float at(float cx, float w, float h, float round, float press) {
        return LiquidGlassLens.inBar(cx, w, h, Math.min(w, h) / 2f * round, 0f, WIDE, HIGH, HIGH / 2f * round, press);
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
                assertEquals(x, LiquidGlassLens.dropAt(x, Math.min(x, last), w, h, h / 2f, 0f, WIDE, HIGH, HIGH / 2f, press), 0f);
            }
        }
        // By the size it's stretched to it would be: why the size at rest is asked for.
        assertTrue(at(last, w * 1.2f, h, 1f, 0.3f) < last);
    }

    @Test
    public void theLimitMovesOnlyASelectionThatSticksOut() {
        // Row 10's look: at rest on the last tab inside, a swing past it goes as far as it always did.
        float last = WIDE - TAB / 2f, r = H / 2f * ROUND;
        float rest = LiquidGlassLens.dropAt(last, last, W, H, r, 0f, WIDE, HIGH, HIGH / 2f * ROUND, 0f);
        float past = LiquidGlassLens.dropAt(last + 4f, last, W, H, r, 0f, WIDE, HIGH, HIGH / 2f * ROUND, 0f);
        assertEquals(WIDE, rest + W / 2f, 0.001f);
        assertEquals(4f, past - rest, 0.001f);
    }

    @Test
    public void theWayToSearchOnItsOwnIsFree() {
        // As drawDrop() works it out: the limit and the selection's size go along from the bar to Search.
        for (boolean onLeft : new boolean[]{false, true}) {
            // While the bar closes, a selection it would leave behind is held in, as the iOS one always was.
            for (float shut : new float[]{0f, 1f}) {
                SplitBar split = new SplitBar();
                split.set(0f, 0f, WIDE, HIGH, 8f, shut, shut, 0.8f, onLeft);
                float high = split.bottom - split.top, round = high - 8f;
                float tab = split.tab(onLeft ? 0 : 3, 4, 10f), to = split.searchMiddle();
                for (float go = 0f; go <= 1f; go += 0.05f) {
                    float x = ColorMath.lerp(tab, to, go), way = split.toSearch(x, 4, 10f);
                    float w = ColorMath.lerp(ColorMath.lerp(split.slot(4, 10f) + 10f, round, shut), round, way);
                    float held = LiquidGlassLens.dropAt(x, x, w, round, Math.min(w, round) / 2f,
                            ColorMath.lerp(split.left, split.searchLeft, way), ColorMath.lerp(split.right, split.searchRight, way),
                            high, high / 2f, 0f);
                    assertEquals(shut + " " + go, x, held, 0.01f);
                }
            }
        }
    }

    /** In the bar's top left corner. */
    private static boolean inside(double x, double y, double radius) {
        if (x < -0.001 || y < -0.001) return false;
        return x >= radius || y >= radius || Math.hypot(radius - x, radius - y) <= radius + 0.001;
    }

    @Test
    public void aClosingBarLetsItGoWithItsTab() {
        // At rest it's held as before, and a press counts as it did.
        assertEquals(0f, LiquidGlassLens.whileShutting(0f, 0f), 0f);
        assertEquals(0.5f, LiquidGlassLens.whileShutting(0.5f, 0f), 0f);
        // The tab still sticks out of the bar that is a third shut: the selection stays on it.
        float press = LiquidGlassLens.whileShutting(0f, 0.33f), tab = WIDE - 10f;
        assertEquals(tab, at(tab, W, H, ROUND, press), 0f);
    }
}
