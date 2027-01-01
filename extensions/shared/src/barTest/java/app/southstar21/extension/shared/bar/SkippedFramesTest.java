package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class SkippedFramesTest {
    @Test
    public void onlyTheStaleOnesAreSkipped() {
        SkippedFrames frames = new SkippedFrames();
        assertFalse(frames.skip(false));
        assertTrue(frames.skip(true));
        assertFalse(frames.skip(false));
        assertTrue(frames.skip(true));
        assertTrue(frames.skip(true));
    }

    @Test
    public void aFrameIsDrawnEvenIfEveryOneIsStale() {
        SkippedFrames frames = new SkippedFrames();
        for (int round = 0; round < 5; round++) {
            assertTrue(frames.skip(true));
            assertTrue(frames.skip(true));
            assertFalse(frames.skip(true));
        }
    }
}
