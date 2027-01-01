package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import app.southstar21.extension.shared.liquidglass.Selection;
import org.junit.Test;

/** The selected tab's capsule stays in the middle of its tab, on the first and the last one too. */
public class SelectionTest {
    private static final float HIGH = 66f;

    @Test
    public void theCapsuleIsInTheMiddleOfEveryTabWhateverTheLook() {
        for (float wide : new float[]{190f, 300f, 411f}) {
            for (int tabs = 3; tabs <= 5; tabs++) {
                for (float end = 0f; end <= 40f; end += 5f) {
                    for (float more = 0f; more <= 30f; more += 5f) {
                        for (float inset = 0f; inset <= 14f; inset += 7f) check(wide, tabs, end, more, inset);
                    }
                }
            }
        }
    }

    private static void check(float wide, int tabs, float end, float more, float inset) {
        float tab = (wide - 2f * end) / tabs, h = HIGH - 2f * inset;
        for (int i = 0; i < tabs; i++) {
            float on = end + (i + 0.5f) * tab;
            String look = wide + " " + tabs + " " + end + " " + more + " " + inset + " " + i;
            float w = tab + more, held = Selection.narrowed(w, Selection.pushed(on, w, inset, wide - inset), h);
            assertTrue(look, held <= w);
            // Round at the least: only such a small one may still be moved to stay in the bar.
            if (held > h) assertEquals(look, 0f, Selection.pushed(on, held, inset, wide - inset), 0.001f);

            float r = Math.min(w, h) / 2f * 0.55f;
            held = Selection.narrowed(w, GlassLens.inBar(on, w, h, r, 0f, wide, HIGH, HIGH / 2f * 0.55f, 0f) - on, h);
            assertTrue(look, held <= w);
            if (held > h) assertEquals(look, on, GlassLens.inBar(on, held, h, r, 0f, wide, HIGH, HIGH / 2f * 0.55f, 0f), 0.001f);
        }
    }

    @Test
    public void nothingChangesWhereItHasRoom() {
        // The default look: Tab inset 10, Selection width 10, Selection inset 4.
        float tab = (411f - 20f) / 5f, w = tab + 10f;
        for (int i = 0; i < 5; i++) {
            float on = 10f + (i + 0.5f) * tab;
            assertEquals(w, Selection.narrowed(w, Selection.pushed(on, w, 4f, 407f), 58f), 0f);
        }
    }

    @Test
    public void itNeverGetsNarrowerThanRound() {
        assertEquals(58f, Selection.narrowed(80f, 30f, 58f), 0f);
        assertEquals(40f, Selection.narrowed(40f, -30f, 58f), 0f);
    }
}
