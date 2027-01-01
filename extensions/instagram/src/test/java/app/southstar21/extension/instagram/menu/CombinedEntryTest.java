package app.southstar21.extension.instagram.menu;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import app.southstar21.extension.instagram.compat.Compatibility;
import app.southstar21.extension.instagram.settings.TestPreferences;

/** The one row for every patch set's settings. */
public class CombinedEntryTest {
    @Before
    public void setUp() throws Exception {
        TestPreferences.install();
    }

    @After
    public void tearDown() throws Exception {
        TestPreferences.uninstall();
    }

    @Test
    public void namesEveryPatchSetWithOursLast() {
        assertEquals("HushGram + southstar21\u00A0Patches",
                CombinedEntry.names(Collections.singletonList(Compatibility.Source.HUSHGRAM)));
        assertEquals("HushGram + Piko + southstar21\u00A0Patches",
                CombinedEntry.names(Arrays.asList(Compatibility.Source.HUSHGRAM, Compatibility.Source.PIKO)));
    }

    /** HushGram's class is among the tests' stand-ins, so it counts as patched in. */
    @Test
    public void standsForHushGramOnlyOnceSwitchedOn() {
        assertFalse(CombinedEntry.ONE.getDefault());
        assertTrue(CombinedEntry.others().isEmpty());
        assertFalse("HushGram keeps its own row", CombinedEntry.replacesHushGramRow());
        CombinedEntry.ONE.set(true);
        assertTrue(CombinedEntry.others().contains(Compatibility.Source.HUSHGRAM));
        assertTrue(CombinedEntry.replacesHushGramRow());
    }

    @Test
    public void theProfileButtonStaysUntilTheRowWasSeen() {
        CombinedEntry.NO_BUTTON.set(true);
        assertFalse(CombinedEntry.hidesProfileButton());
    }
}
