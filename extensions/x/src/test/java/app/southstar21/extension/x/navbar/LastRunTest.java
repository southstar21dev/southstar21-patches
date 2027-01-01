package app.southstar21.extension.x.navbar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.ActivityManager.RunningAppProcessInfo;
import android.app.ApplicationExitInfo;

import org.junit.Test;

public class LastRunTest {
    private static final int SEEN = RunningAppProcessInfo.IMPORTANCE_FOREGROUND, CACHED = RunningAppProcessInfo.IMPORTANCE_CACHED;

    @Test
    public void crashesCount() {
        for (int reason : new int[]{ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE,
                ApplicationExitInfo.REASON_ANR, ApplicationExitInfo.REASON_EXIT_SELF}) {
            assertTrue("reason " + reason, LastRun.isCrash(reason, SEEN, 10, false));
            assertTrue("reason " + reason, LastRun.isCrash(reason, CACHED, 10, false));
        }
    }

    @Test
    public void beingClosedDoesnt() {
        for (int reason : new int[]{ApplicationExitInfo.REASON_LOW_MEMORY, ApplicationExitInfo.REASON_USER_REQUESTED,
                ApplicationExitInfo.REASON_USER_STOPPED, ApplicationExitInfo.REASON_OTHER, 14, 15, 16}) {
            assertFalse("reason " + reason, LastRun.isCrash(reason, SEEN, 10, false));
        }
    }

    /** Killed from outside: by Android, or by the phone's maker with "close all apps". */
    @Test
    public void aKillCountsOnlyInSightAndRightAfterTheBarWentUp() {
        for (int signal : new int[]{9, 15}) {
            assertTrue(LastRun.isCrash(ApplicationExitInfo.REASON_SIGNALED, SEEN, signal, true));
            assertFalse(LastRun.isCrash(ApplicationExitInfo.REASON_SIGNALED, CACHED, signal, true));
            assertFalse(LastRun.isCrash(ApplicationExitInfo.REASON_SIGNALED, SEEN, signal, false));
        }
    }

    @Test
    public void nativeCodeThatBrokeAlwaysCounts() {
        assertTrue(LastRun.isCrash(ApplicationExitInfo.REASON_SIGNALED, SEEN, 11, false));
        assertTrue(LastRun.isCrash(ApplicationExitInfo.REASON_SIGNALED, CACHED, 6, false));
    }

    /** After the phone restarted there's no record of how the app ended. */
    @Test
    public void noWordFromAndroidIsNoCrashOfABarThatWasUp() {
        assertFalse(LastRun.isCrash(ApplicationExitInfo.REASON_UNKNOWN, 0, 0, false));
        assertTrue(LastRun.isCrash(ApplicationExitInfo.REASON_UNKNOWN, 0, 0, true));
    }

    @Test
    public void ourOwnRestartDoesnt() {
        assertFalse(LastRun.isCrash(ApplicationExitInfo.REASON_EXIT_SELF, SEEN, 0, false));
    }

    /** On the JVM the Android version is 0, so this is what a phone before Android 11 gets. */
    @Test
    public void whereAndroidDoesntTellTheCallerDecides() {
        assertFalse(LastRun.crashed(null, 1234, false));
        assertTrue(LastRun.crashed(null, 1234, true));
    }

    @Test
    public void oneCrashCostsOneStartAndTwoStay() {
        assertTrue(LastRun.allows(0, false));
        assertFalse(LastRun.allows(1, true));
        assertTrue(LastRun.allows(1, false));
        assertFalse(LastRun.allows(2, true));
        assertFalse(LastRun.allows(2, false));
    }
}
