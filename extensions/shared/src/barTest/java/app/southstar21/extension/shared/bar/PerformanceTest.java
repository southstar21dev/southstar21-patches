package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

public class PerformanceTest {
    private TestPreferences prefs;

    @Before
    public void install() {
        prefs = TestPreferences.install();
    }

    @After
    public void uninstall() {
        TestPreferences.uninstall();
    }

    @Test
    public void offToBeginWithAndEachWithAPictureOfItsOwn() {
        for (Setting setting : Performance.settings()) {
            assertFalse(setting.key, ((BooleanSetting) setting).get());
            assertFalse(setting.key, setting.requiresRestart);
            assertNotNull(setting.key, setting.preview);
        }
        assertFalse(BarStyle.get().lightweight);
    }

    /** These keys are on people's phones, and the same in every app: they may never change. */
    @Test
    public void whatIsStoredSurvivesAnUpdate() {
        prefs.putRaw("lighter_menu", true);
        prefs.putRaw("liquid_glass_lightweight", true);
        BarStyle.stale();
        assertTrue(Performance.LIGHTER_MENU.get());
        assertTrue(Performance.LIGHTWEIGHT_GLASS.get());
        assertTrue(BarStyle.get().lightweight);
    }

    @Test
    public void somethingElseStoredCountsAsOff() {
        for (Object other : new Object[]{1, "true", 0.5f}) {
            prefs.putRaw("lighter_menu", other);
            prefs.putRaw("liquid_glass_lightweight", other);
            BarStyle.stale();
            assertFalse(Performance.LIGHTER_MENU.get());
            assertFalse(BarStyle.get().lightweight);
        }
    }

    @Test
    public void onlyTheGlassBarIsLightweight() {
        Performance.LIGHTWEIGHT_GLASS.set(true);
        assertTrue(BarStyle.get().lightweight);
        assertFalse(Performance.LIGHTWEIGHT_GLASS.cautionWhen.getAsBoolean());
        BarSettings.pickStyle(true, false);
        assertFalse(BarStyle.get().lightweight);
        assertTrue(Performance.LIGHTWEIGHT_GLASS.cautionWhen.getAsBoolean());
        BarSettings.pickStyle(true, true);
        assertFalse(BarStyle.get().lightweight);
        BarSettings.pickStyle(false, false);
        assertTrue(BarStyle.get().lightweight);
    }

    @Test
    public void itIsNoPartOfALook() {
        for (Setting setting : Performance.settings()) {
            assertFalse(setting.key, BarSettings.all().contains(setting));
            assertEquals(setting.key, Boolean.class, Performance.types().get(setting.key));
        }
        assertTrue(Performance.types().keySet().containsAll(BarSettings.types().keySet()));
    }

    /** The preview shows glass of both kinds, whatever the bar is. */
    @Test
    public void thePreviewIsAlwaysGlass() {
        BarSettings.pickStyle(true, true);
        assertFalse(LightweightDemo.glass(false).solid);
        assertFalse(LightweightDemo.glass(false).lightweight);
        assertTrue(LightweightDemo.glass(true).lightweight);
        assertEquals(LightweightDemo.scrolled(0, 100, 50), LightweightDemo.scrolled(100, 100, 50), 0.001f);
    }
}
