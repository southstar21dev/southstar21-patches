package app.southstar21.extension.shared.menu;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import app.southstar21.extension.shared.settings.CompatModel;

public class OverlapTest {
    private static Overlap one(String where) {
        return new Overlap("Theirs", "What").where(where).state(Overlap.State.SETTLED, "On");
    }

    @Test
    public void whereItIsSaysWhoseItIs() {
        assertEquals("Morphe", MenuCompat.partnerOf(one("Morphe > App > Navigation")));
        assertEquals("Piko", MenuCompat.partnerOf(one("Piko Settings > Appearance")));
        assertEquals("bin0culars", MenuCompat.partnerOf(one("bin0culars mods > Navigation bar")));
        assertEquals("Wagg13Patch", MenuCompat.partnerOf(one("Wagg13Patch")));
        assertEquals("Other patches", MenuCompat.partnerOf(new Overlap("Theirs", "What")));
        assertEquals("Piko", MenuCompat.partnerOf(new Overlap("Theirs", "What").from("Piko")));
    }

    @Test
    public void thoseNamedComeFirstAndAreListedWithoutOverlaps() {
        List<CompatModel.Partner> partners = MenuCompat.partners(
                "", Collections.singletonList(Partner.of(Partner.MORPHE)),
                Arrays.asList(one("Wagg13Patch"), new Overlap("Other", "What")));
        assertEquals(3, partners.size());
        assertEquals("Morphe", partners.get(0).name());
        assertEquals("Wagg13Patch", partners.get(1).name());
        assertEquals("Other patches", partners.get(2).name());
    }

    @Test
    public void noCompatibilityPagesWithoutOverlaps() {
        assertEquals(0, MenuCompat.partners("x", Collections.singletonList(Partner.of(Partner.PIKO)), null).size());
    }
}
