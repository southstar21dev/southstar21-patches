package app.southstar21.extension.shared.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class PatchSetsTest {
    private static final List<String> APPS = Arrays.asList("x", "reddit", "youtube", "music", "instagram", "pinterest");

    @Test
    public void everySetIsListedOnceWithWhatItsPageSays() {
        for (String app : APPS) {
            Set<String> names = new HashSet<>();
            assertFalse(app, PatchSets.of(app).isEmpty());
            for (PatchSet one : PatchSets.of(app)) {
                assertTrue(app + " " + one.name, names.add(one.name));
                assertTrue(one.name, one.repo.matches("[\\w.-]+/[\\w.-]+"));
                assertTrue(one.name, one.count > 0);
                assertTrue(one.name, one.patches.length == 0 || one.patches.length == one.count);
                if (one.builtOn != null) assertNotNull(one.name, PatchSets.of(app, one.builtOn));
            }
        }
    }

    /** A version stands on a page as checked only where all of theirs and of these went in together. */
    @Test
    public void aSetWithNoCommonVersionSaysSoInsteadOfOneItWasCheckedWith() {
        for (String app : APPS) {
            for (PatchSet one : PatchSets.of(app)) {
                if (one.apart == null) continue;
                assertTrue(app + " " + one.name, one.versions == null);
                assertTrue(app + " " + one.name, one.tells());
            }
        }
        assertEquals("458", PatchSets.of("instagram", "RLX Patches").apart);
        assertNotNull(PatchSets.of("instagram", "Wagg13Patch").apart);
        assertEquals("21.35.448", PatchSets.of("youtube", "anddea").madeFor);
    }

    @Test
    public void everyMakerCheckedHasAPage() {
        for (String name : new String[]{"RLX Patches", "M3-Redesign", "Wagg13Patch"}) {
            assertNotNull(name, PatchSets.of("instagram", name));
        }
        assertNotNull(PatchSets.of("youtube", "needfish"));
        assertNotNull(PatchSets.of("youtube", "anddea"));
        assertNotNull(PatchSets.of("music", "anddea"));
    }

    @Test
    public void noneIsInstalledHere() {
        for (String app : APPS) for (PatchSet one : PatchSets.of(app)) assertFalse(one.name, one.installed());
        assertTrue(new PatchSet("One", "One", "one/one", 0).told("java.lang.String").installed());
        assertFalse(new PatchSet("One", "One", "one/one", 0).tells());
    }

    @Test
    public void unknownAppsHaveNone() {
        assertEquals(0, PatchSets.of("").size());
        assertFalse(PatchSets.installed("x", "Not there"));
    }
}
