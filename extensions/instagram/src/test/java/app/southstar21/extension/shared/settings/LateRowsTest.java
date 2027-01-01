package app.southstar21.extension.shared.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public class LateRowsTest {
    private final ArrayDeque<Runnable> frames = new ArrayDeque<>();
    private final List<Integer> built = new ArrayList<>();
    private long now;
    private final LateRows rows = new LateRows(frames::add, () -> now);

    /** Steps that take 2 ms each and write down their number. */
    private List<Runnable> steps(int from, int count) {
        List<Runnable> steps = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int n = from + i;
            steps.add(() -> {
                built.add(n);
                now += 2;
            });
        }
        return steps;
    }

    private static List<Integer> numbers(int from, int count) {
        List<Integer> n = new ArrayList<>();
        for (int i = 0; i < count; i++) n.add(from + i);
        return n;
    }

    @Test
    public void aShortListIsBuiltAtOnce() {
        rows.build(steps(0, LateRows.FIRST), false);
        assertEquals(numbers(0, LateRows.FIRST), built);
        assertEquals(0, frames.size());
    }

    @Test
    public void theRestOfALongListComesInOrderAFewAFrame() {
        rows.build(steps(0, LateRows.FIRST + 5), false);
        assertEquals(LateRows.FIRST, built.size());
        frames.remove().run();
        assertEquals(LateRows.FIRST + 2, built.size());
        while (!frames.isEmpty()) frames.remove().run();
        assertEquals(numbers(0, LateRows.FIRST + 5), built);
    }

    @Test
    public void theNextListStopsTheOneBeingBuilt() {
        rows.build(steps(0, 100), false);
        built.clear();
        rows.build(steps(500, 3), false);
        while (!frames.isEmpty()) frames.remove().run();
        assertEquals(numbers(500, 3), built);
    }

    @Test
    public void allAtOnceWhenAsked() {
        rows.build(steps(0, 100), true);
        assertEquals(numbers(0, 100), built);
        assertEquals(0, frames.size());
    }

    @Test
    public void aRowThatFailsLaterStopsTheListOnly() {
        List<Runnable> steps = steps(0, LateRows.FIRST);
        steps.add(() -> {
            throw new IllegalStateException();
        });
        steps.addAll(steps(900, 5));
        rows.build(steps, false);
        while (!frames.isEmpty()) frames.remove().run();
        assertEquals(numbers(0, LateRows.FIRST), built);
    }
}
