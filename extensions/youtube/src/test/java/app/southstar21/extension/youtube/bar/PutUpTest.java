package app.southstar21.extension.youtube.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.res.Resources;

import org.junit.After;
import org.junit.Test;

/** Our bar can't be put up: YouTube's stays, and nothing waits for another try. */
public class PutUpTest {
    @After
    public void again() {
        NavigationBarPatch.stopped = false;
    }

    @Test
    public void anErrorLeavesYouTubesBar() {
        Activity activity = new Activity() {
            @Override
            public Resources getResources() {
                throw new IllegalStateException();
            }
        };
        // True takes the listener off that waits for YouTube's bar.
        assertTrue(YouTubeNavBar.tryPutUp(activity));
        assertTrue(NavigationBarPatch.stopped);
        assertFalse(YouTubeNavBar.isUp());
        // From the start and from the layout listener alike.
        YouTubeNavBar.putUp(activity);
    }
}
