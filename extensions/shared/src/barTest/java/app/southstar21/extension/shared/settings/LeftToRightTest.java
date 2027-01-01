package app.southstar21.extension.shared.settings;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.text.Bidi;

/** A picture's size among Arabic words. */
public class LeftToRightTest {
    private static final String UP_TO = "\u062D\u062A\u0649 ";

    private static int runsOf(String line, String part) {
        Bidi bidi = new Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT);
        int from = line.indexOf(part), runs = 0;
        for (int i = 0; i < bidi.getRunCount(); i++) {
            if (bidi.getRunLimit(i) > from && bidi.getRunStart(i) < from + part.length()) runs++;
        }
        return runs;
    }

    /** In one piece, left to right: in more, each goes before the last. */
    @Test
    public void aSizeStaysInOnePiece() {
        String size = "1280 x 720";
        for (String before : new String[]{"", UP_TO}) {
            String line = before + Dims.leftToRight(size);
            assertEquals(1, runsOf(line, size));
            Bidi bidi = new Bidi(line, Bidi.DIRECTION_RIGHT_TO_LEFT);
            assertEquals(2, bidi.getLevelAt(line.indexOf(size)));
        }
    }

    @Test
    public void withoutItFallsApart() {
        assertEquals(3, runsOf(UP_TO + "1280 x 720", "1280 x 720"));
    }
}
