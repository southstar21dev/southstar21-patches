package app.southstar21.extension.instagram.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import app.southstar21.extension.instagram.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.instagram.settings.TestPreferences;

public class PerformanceTest {
    @Before
    public void setUp() throws Exception {
        TestPreferences.install();
    }

    @After
    public void tearDown() throws Exception {
        TestPreferences.uninstall();
    }

    /** The key is on people's phones, and the same in every app: it may never change. */
    @Test
    public void lightweightGlassStartsOffAndGoesBackWithTheRest() {
        assertEquals("liquid_glass_lightweight", Performance.LIGHTWEIGHT_GLASS.key);
        assertFalse(Performance.LIGHTWEIGHT_GLASS.get());
        assertFalse(Performance.LIGHTWEIGHT_GLASS.requiresRestart);
        Performance.LIGHTWEIGHT_GLASS.set(true);
        assertTrue(Performance.LIGHTWEIGHT_GLASS.get());
        LiquidGlassNavBarPatch.SETTINGS.reset();
        assertFalse(Performance.LIGHTWEIGHT_GLASS.get());
    }
}
