package app.southstar21.extension.reddit.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class TopEdgeTest {
    private static final long WHITE = 0xFFFFFFFF00000000L;

    @Test
    public void theColorGoesWithTheBar() {
        assertEquals(WHITE, TopEdge.faded(WHITE, 1f));
        assertEquals(0x80FFFFFF00000000L, TopEdge.faded(WHITE, 0.5f));
        assertEquals(0x00FFFFFF00000000L, TopEdge.faded(WHITE, 0f));
        // Black, and one that is half clear already.
        assertEquals(0x400B141600000000L, TopEdge.faded(0x800B141600000000L, 0.5f));
    }

    @Test
    public void itStaysInItsBounds() {
        assertEquals(WHITE, TopEdge.faded(WHITE, 1.2f));
        assertEquals(0x00FFFFFF00000000L, TopEdge.faded(WHITE, -0.1f));
    }

    @Test
    public void anotherColorSpaceIsLeftAlone() {
        assertEquals(0x3C003C003C00FC07L, TopEdge.faded(0x3C003C003C00FC07L, 0f));
    }

    @Test
    public void onlyASolidColorGoesUnderTheBarBesideThePage() {
        assertEquals(0xFFEEF1F3, TopEdge.argb(0xFFEEF1F300000000L));
        assertEquals(0, TopEdge.argb(0x80EEF1F300000000L));
        assertEquals(0, TopEdge.argb(0x3C003C003C00FC07L));
    }

    @Test
    public void withoutThePatchEverythingIsReddits() {
        assertEquals(60f, TopEdge.underHome(60f), 0f);
        assertEquals(56f, TopEdge.titleHeight(TopEdge.under(56f)), 0f);
    }

    @Test
    public void theBlurComesEarlyAndGoesFirst() {
        assertFalse(TopEdge.blurs(false, 1f, 0.7f));
        assertTrue(TopEdge.blurs(false, 0.7f, 0.4f));
        assertTrue(TopEdge.blurs(true, 0.4f, 0f));
        // Resting anywhere changes nothing.
        assertTrue(TopEdge.blurs(true, 0.3f, 0.3f));
        assertFalse(TopEdge.blurs(false, 0.3f, 0.3f));
        // Back it comes.
        assertTrue(TopEdge.blurs(true, 0f, 0.05f));
        assertFalse(TopEdge.blurs(true, 0.05f, 0.2f));
        // A page gone back to with its bar away.
        assertTrue(TopEdge.blurs(false, 1f, 0f));
    }

    @Test
    public void badgesOutliveTheActivity() {
        Tabs first = new Tabs();
        first.badge("Inbox", 3);
        Tabs second = new Tabs(first);
        assertEquals(3, second.badgeOf(new Tabs.Tab("Inbox", "Inbox", false, null, null, null, null, true)));
    }

    private static long at(float x, float y) {
        return (long) Float.floatToRawIntBits(x) << 32 | Float.floatToRawIntBits(y) & 0xFFFFFFFFL;
    }

    @Test
    public void besideABarThePageStartsFurtherIn() {
        assertTrue(TopEdge.inPlace(at(0f, 0f), 0));
        assertTrue(TopEdge.inPlace(at(243f, 0f), 243));
        assertTrue(TopEdge.inPlace(at(242f, 0f), 243));
        // On its way in from the side, or not at the top.
        assertFalse(TopEdge.inPlace(at(500f, 0f), 243));
        assertFalse(TopEdge.inPlace(at(-300f, 0f), 0));
        assertFalse(TopEdge.inPlace(at(243f, 90f), 243));
    }

    @Test
    public void withoutABarTheScreensModifierIsReddits() {
        Object theirs = new Object();
        assertTrue(theirs == PageSide.modifier(theirs));
    }
}
