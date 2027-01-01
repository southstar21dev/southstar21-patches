package app.southstar21.extension.chrome.bar;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class CopyPaceTest {
    private final CopyPace pace = new CopyPace();

    @Test
    public void firstCopyIsAtOnce() {
        assertEquals(0, pace.untilNext(1000));
    }

    @Test
    public void restingPageIsCopiedNowAndThen() {
        pace.copied(1000, false);
        assertEquals(CopyPace.REST_MS, pace.untilNext(1000));
        assertEquals(CopyPace.REST_MS - 200, pace.untilNext(1200));
        assertEquals(0, pace.untilNext(1000 + CopyPace.REST_MS));
    }

    @Test
    public void movingPageIsCopiedEveryFrame() {
        pace.copied(1000, true);
        assertEquals(0, pace.untilNext(1016));
        pace.copied(1016, false);
        assertEquals(0, pace.untilNext(1000 + CopyPace.AWAKE_MS - 1));
        assertEquals(1016 + CopyPace.REST_MS - 1000 - CopyPace.AWAKE_MS, pace.untilNext(1000 + CopyPace.AWAKE_MS));
    }

    @Test
    public void touchWakesIt() {
        pace.copied(1000, false);
        pace.wake(1100);
        assertEquals(0, pace.untilNext(1100));
    }
}
