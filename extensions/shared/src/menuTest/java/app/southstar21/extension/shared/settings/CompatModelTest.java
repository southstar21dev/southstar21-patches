package app.southstar21.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class CompatModelTest {
    /** What the runnables did, in order. */
    private final List<String> did = new ArrayList<>();
    private final Set<String> kept = new HashSet<>();

    @Before
    public void fresh() {
        CompatModel.forget();
    }

    private CompatModel.Entry entry(boolean clashing) {
        return new CompatModel.Entry("glass", "Glass bar", "Navigation bar", "What").clashing(clashing);
    }

    private CompatModel.Entry switchable(boolean clashing) {
        return entry(clashing).theirs(() -> did.add("off"), () -> did.add("on"), true);
    }

    private static CompatModel.Partner partner(CompatModel.Entry... entries) {
        return new CompatModel.Partner("Morphe", 0, Arrays.asList(entries));
    }

    private String words(CompatModel.Partner partner) {
        return CompatModel.status(partner, kept).words;
    }

    @Test
    public void notInTheApp() {
        CompatModel.Partner partner = partner(switchable(true)).installed(false);
        assertEquals("Not installed", words(partner));
        assertTrue(CompatModel.overlaps(partner).isEmpty());
    }

    @Test
    public void nothingOn() {
        CompatModel.Partner partner = partner(switchable(false));
        assertEquals("Nothing overlaps", words(partner));
        assertEquals(CompatModel.Tone.FINE, CompatModel.status(partner, kept).tone);
    }

    @Test
    public void oneToPick() {
        CompatModel.Partner partner = partner(switchable(true), entry(false));
        assertEquals("1 overlap to pick", words(partner));
        assertEquals(1, CompatModel.status(partner, kept).left);
        assertEquals(CompatModel.Tone.WAITING, CompatModel.status(partner, kept).tone);
    }

    @Test
    public void keepingOursTurnsTheirsOffAndStaysListed() {
        CompatModel.Entry on = switchable(true);
        CompatModel.Partner partner = partner(on);
        CompatModel.Result result = CompatModel.keep(partner, on, CompatModel.Side.OURS, kept);
        assertTrue(result.done && result.restartNeeded);
        assertEquals(Arrays.asList("off"), did);
        // At once, on the page it was picked on.
        assertEquals(CompatModel.Side.OURS, CompatModel.side(partner, on, kept));
        assertEquals("All picked", words(partner));
        // The page built again: theirs is off now.
        CompatModel.Partner after = partner(switchable(false));
        assertEquals("All picked", words(after));
        assertEquals(CompatModel.Side.OURS, CompatModel.side(after, CompatModel.overlaps(after).get(0), kept));
    }

    @Test
    public void theirsAfterOursIsPutBack() {
        CompatModel.Entry on = switchable(true);
        CompatModel.keep(partner(on), on, CompatModel.Side.OURS, kept);
        CompatModel.Partner after = partner(switchable(false));
        CompatModel.Result result = CompatModel.keep(after, CompatModel.overlaps(after).get(0),
                CompatModel.Side.THEIRS, kept);
        assertTrue(result.done && result.restartDropped);
        assertEquals(Arrays.asList("off", "on"), did);
        assertEquals(1, kept.size());
    }

    @Test
    public void theirsTurnedOnAgainIsToPickAgain() {
        CompatModel.Entry on = switchable(true);
        CompatModel.keep(partner(on), on, CompatModel.Side.OURS, kept);
        assertEquals("1 overlap to pick", words(partner(switchable(true))));
    }

    @Test
    public void keptTheirsIsRememberedAndChangesNothing() {
        CompatModel.Entry on = switchable(true);
        assertTrue(CompatModel.keep(partner(on), on, CompatModel.Side.THEIRS, kept).done);
        assertTrue(did.isEmpty());
        CompatModel.forget();
        assertEquals("All picked", words(partner(switchable(true))));
        // And turned off since, in their own settings: nothing left to list.
        assertEquals("Nothing overlaps", words(partner(switchable(false))));
    }

    @Test
    public void keepingTheirsTurnsOursOffWhereItDoesNotStandDownItself() {
        CompatModel.Entry on = switchable(true).ours(() -> did.add("ours off"), () -> did.add("ours on"), "Off now");
        CompatModel.keep(partner(on), on, CompatModel.Side.THEIRS, kept);
        CompatModel.keep(partner(on), on, CompatModel.Side.OURS, kept);
        assertEquals(Arrays.asList("ours off", "ours on", "off"), did);
    }

    @Test
    public void whatCannotBeSwitchedFromHereStaysToPick() {
        CompatModel.Entry on = entry(true);
        CompatModel.Partner partner = partner(on);
        assertFalse(CompatModel.keep(partner, on, CompatModel.Side.OURS, kept).done);
        assertEquals("1 overlap to pick", words(partner));
    }

    @Test
    public void oursTurnedOnAgainIsToPickAgain() {
        CompatModel.Entry fades = switchable(true).ours(() -> did.add("ours off"), () -> did.add("ours on"), "Off now");
        CompatModel.Partner partner = partner(fades);
        CompatModel.keep(partner, fades, CompatModel.Side.THEIRS, kept);
        assertEquals(CompatModel.Side.THEIRS, CompatModel.side(partner, fades, kept));
        // Ours is on again, first with the app still running, then after a restart.
        fades.clashing(true);
        assertEquals(CompatModel.Side.NONE, CompatModel.side(partner, fades, kept));
        CompatModel.forget();
        assertEquals(CompatModel.Side.NONE, CompatModel.side(partner, fades, kept));
        did.clear();
        assertTrue(CompatModel.keep(partner, fades, CompatModel.Side.THEIRS, kept).done);
        assertEquals(Arrays.asList("ours off"), did);
    }

    @Test
    public void bothStayingOnIsPickedForGood() {
        CompatModel.Entry glass = switchable(true).both("Both stay on");
        CompatModel.Partner partner = partner(glass);
        CompatModel.keep(partner, glass, CompatModel.Side.THEIRS, kept);
        CompatModel.forget();
        assertEquals(CompatModel.Side.THEIRS, CompatModel.side(partner, glass, kept));
    }
}
