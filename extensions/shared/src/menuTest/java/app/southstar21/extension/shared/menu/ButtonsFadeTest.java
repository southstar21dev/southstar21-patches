package app.southstar21.extension.shared.menu;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class ButtonsFadeTest {
    @Test
    public void threeButtonsGetTheFade() {
        assertEquals(126, PatchesMenu.buttonsHeight(126, 2.625f));
        assertEquals(168, PatchesMenu.buttonsHeight(168, 3.5f));
    }

    @Test
    public void gesturesAndNoBarGetNone() {
        assertEquals(0, PatchesMenu.buttonsHeight(63, 2.625f));
        // Some phones keep 32 dp for the line.
        assertEquals(0, PatchesMenu.buttonsHeight(84, 2.625f));
        assertEquals(0, PatchesMenu.buttonsHeight(0, 2.625f));
    }
}
