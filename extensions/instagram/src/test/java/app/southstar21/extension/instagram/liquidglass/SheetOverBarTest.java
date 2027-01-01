package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** How far the bar fades as a sheet comes up over it on an unfolded phone. */
public class SheetOverBarTest {
    @Test
    public void staysWithoutASheet() {
        assertEquals(0f, ReelsBlur.covered(-1, 1700, 1900), 0f);
        assertEquals(0f, ReelsBlur.covered(1972, 1700, 1900), 0f);
    }

    @Test
    public void fadesAsTheSheetComesUp() {
        assertEquals(0.5f, ReelsBlur.covered(1800, 1700, 1900), 0f);
        assertEquals(1f, ReelsBlur.covered(1700, 1700, 1900), 0f);
        assertEquals(1f, ReelsBlur.covered(800, 1700, 1900), 0f);
    }

    @Test
    public void staysBeforeTheBarIsLaidOut() {
        assertEquals(0f, ReelsBlur.covered(800, 0, 0), 0f);
    }
}
