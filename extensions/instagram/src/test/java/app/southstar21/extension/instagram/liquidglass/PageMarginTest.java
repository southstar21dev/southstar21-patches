package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** What Instagram set last is what a page gets back, whatever ours were in between. */
public class PageMarginTest {
    private final LiquidGlassController.Margin margin = new LiquidGlassController.Margin();

    @Test
    public void ourOwnChangesAreNotTakenForInstagrams() {
        assertEquals(-24, margin.take(150, -24));
        assertEquals(170, margin.take(-24, 170));
        assertEquals(0, margin.take(170, 0));
        assertEquals(150, margin.theirs);
    }

    @Test
    public void instagramsNewestCounts() {
        margin.take(150, -24);
        margin.take(90, -24);
        assertEquals(90, margin.theirs);
        margin.take(0, -24);
        assertEquals(0, margin.theirs);
    }
}
