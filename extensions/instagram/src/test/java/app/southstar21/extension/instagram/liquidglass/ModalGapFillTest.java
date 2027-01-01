package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ModalGapFillTest {
    @Test
    public void onlyTheNavigationBarsStripIsFilled() {
        // #191: a 2756 px window whose profile ends 66 px above the bottom.
        assertEquals(2690, ModalGapFill.stripTop(2690, 2756, 192));
        assertEquals("a page to the bottom", 2756, ModalGapFill.stripTop(2756, 2756, 192));
        assertEquals("a page past the bottom", 2756, ModalGapFill.stripTop(2800, 2756, 192));
        assertEquals("above the keyboard", 2756, ModalGapFill.stripTop(1700, 2756, 192));
    }
}
