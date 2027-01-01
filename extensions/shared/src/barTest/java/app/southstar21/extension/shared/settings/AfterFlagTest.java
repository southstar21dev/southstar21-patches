package app.southstar21.extension.shared.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.text.Bidi;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The Language row's words, put in order the way Android's text layout does it. */
public class AfterFlagTest {
    private static final String FLAG = "\uD83C\uDDE9\uD83C\uDDEA";
    private static final String ARABIC = "\u0627\u0644\u0639\u0631\u0628\u064A\u0629", PERSIAN = "\u0641\u0627\u0631\u0633\u06CC";
    private static final String SYSTEM_AR = "\u0644\u063A\u0629 \u0627\u0644\u0646\u0638\u0627\u0645 (%s)";
    private static final String SYSTEM_FA = "\u0632\u0628\u0627\u0646 \u0633\u06CC\u0633\u062A\u0645 (%s)";

    @Test
    public void rightToLeftTheWordsStayInOrder() {
        for (String label : new String[]{String.format(SYSTEM_AR, "Arabic, " + ARABIC), String.format(SYSTEM_FA, "Persian, " + PERSIAN),
                String.format(SYSTEM_AR, "German, Deutsch"), String.format(SYSTEM_FA, "English"),
                "Arabic, " + ARABIC, "German, Deutsch", "\u0645\u062B\u0644 X (Arabic, " + ARABIC + ")"}) {
            String line = Dims.afterFlag(FLAG, label, true);
            List<Integer> starts = starts(line);
            assertEquals(label, starts, drawn(line));
        }
    }

    /** What went wrong: in an isolate the same words come out as 3, 1, 2. */
    @Test
    public void inAnIsolateTheyDoNot() {
        String line = Dims.afterFlag(FLAG, String.format(SYSTEM_AR, "Arabic, " + ARABIC), false);
        List<Integer> s = starts(line);
        assertEquals(Arrays.asList(s.get(0), s.get(1), s.get(4), s.get(2), s.get(3), s.get(5)), drawn(line));
    }

    @Test
    public void leftToRightIsAsItWas() {
        assertEquals(FLAG + "  \u2068German\u2069", Dims.afterFlag(FLAG, "German", false));
        assertEquals("Filipino", Dims.afterFlag("", "Filipino", true));
    }

    /** Where each run of one direction starts, as written. */
    private static List<Integer> starts(String line) {
        List<Integer> starts = new ArrayList<>();
        Bidi bidi = new Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT);
        for (int i = 0; i < bidi.getRunCount(); i++) starts.add(bidi.getRunStart(i));
        return starts;
    }

    /** The same from the right, as AndroidBidi.directions orders them: after a run it leaves alone it skips one. */
    private static List<Integer> drawn(String line) {
        Bidi bidi = new Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT);
        List<Integer> order = starts(line);
        int most = 0;
        for (int i = 0; i < line.length(); i++) most = Math.max(most, bidi.getLevelAt(i));
        for (int level = most - 1; level >= 2; level--) {
            for (int i = 0; i < order.size(); i++) {
                if (bidi.getLevelAt(order.get(i)) < level) continue;
                int end = i + 1;
                while (end < order.size() && bidi.getLevelAt(order.get(end)) >= level) end++;
                java.util.Collections.reverse(order.subList(i, end));
                i = end + 1;
            }
        }
        return order;
    }
}
