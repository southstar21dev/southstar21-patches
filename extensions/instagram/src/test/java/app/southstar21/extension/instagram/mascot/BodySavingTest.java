package app.southstar21.extension.instagram.mascot;

import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** While power saving is on, an idle mascot asks for a frame only when it has something to do. */
public class BodySavingTest {
    /** Blinks and glances come at random: one stretch can have twice as many as the next, so it's the sum of many. */
    private static final int STRETCHES = 60;

    private static int[] idles(boolean saving) {
        int[] sum = new int[2];
        for (int i = 0; i < STRETCHES; i++) {
            int[] one = idle(saving);
            sum[0] += one[0];
            sum[1] += one[1];
        }
        return sum;
    }

    /** Steps asked for and blinks started in 20 s of standing idle. The test's clock stands at 0, so time is passed in. */
    private static int[] idle(boolean saving) {
        Body body = new Body();
        body.setSavingPower(saving);
        int steps = 0, blinks = 0;
        boolean shut = false;
        long now = 1;
        for (; now < 20_000; steps++) {
            assertTrue("asks for another frame at " + now, body.step(now));
            if (body.pose.blink > 0 && !shut) blinks++;
            shut = body.pose.blink > 0;
            now += Math.max(16, body.nextFrameDelayMs(now));
        }
        return new int[]{steps, blinks};
    }

    @Test
    public void savingDrawsFarLessAndStillBlinks() {
        int[] breathing = idles(false), saving = idles(true);
        assertTrue("breathing " + breathing[0], breathing[0] >= 150 * STRETCHES);
        assertTrue("saving " + saving[0] + " of " + breathing[0], saving[0] < breathing[0] / 2);
        assertTrue("blinked", saving[1] > 0);
    }
}
