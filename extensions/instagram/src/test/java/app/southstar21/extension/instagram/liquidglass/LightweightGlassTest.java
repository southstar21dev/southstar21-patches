package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Collections;

import app.southstar21.extension.instagram.menu.Performance;
import app.southstar21.extension.instagram.settings.TestPreferences;

public class LightweightGlassTest {
    @Before
    public void setUp() throws Exception {
        TestPreferences.install();
    }

    @After
    public void tearDown() throws Exception {
        TestPreferences.uninstall();
    }

    private static NavbarStyle with(boolean solid) {
        return NavbarStyle.withOverrides(Collections.singletonMap(LiquidGlassNavBarPatch.SOLID.key, solid ? 1 : 0));
    }

    @Test
    public void onlyTheGlassBarIsLightweight() {
        assertFalse(with(false).lightweight);
        Performance.LIGHTWEIGHT_GLASS.set(true);
        assertTrue(with(false).lightweight);
        assertFalse(with(true).lightweight);
        LiquidGlassNavBarPatch.SOLID.set(false);
        assertTrue(Performance.LIGHTWEIGHT_GLASS.appliesWhen.getAsBoolean());
        LiquidGlassNavBarPatch.SOLID.set(true);
        assertFalse(Performance.LIGHTWEIGHT_GLASS.appliesWhen.getAsBoolean());
        assertTrue(Performance.LIGHTWEIGHT_GLASS.cautionWhen.getAsBoolean());
    }

    /** Presets, builds and themes leave it as it is. */
    @Test
    public void itIsNoPartOfALook() {
        assertFalse(NavbarStyle.lookSettings().contains(Performance.LIGHTWEIGHT_GLASS));
        assertTrue(LiquidGlassNavBarPatch.SETTINGS.allSettings().contains(Performance.LIGHTWEIGHT_GLASS));
    }

    @Test
    public void theTopIsTintedMoreWithoutItsBlur() {
        // The light header's tint and the one at the screen's edge.
        assertEquals(191, EdgeBlurView.plainTint(0x60));
        assertEquals(217, EdgeBlurView.plainTint(0xA0));
        assertEquals(255, EdgeBlurView.plainTint(255));
    }
}
