package app.southstar21.extension.reddit.bar;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.content.res.Resources;
import android.util.DisplayMetrics;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.lang.ref.WeakReference;

/** An error while a frame of Reddit's is followed: our bar stands down, and Reddit goes on. */
public class RedditPageTest {
    private Boolean before;
    private boolean broken;

    @Before
    public void remember() {
        before = BarHooks.on;
    }

    @After
    public void putBack() {
        BarHooks.on = before;
        RedditPage.shown = new WeakReference<>(null);
    }

    @Test
    public void anErrorInAFrameTurnsOurBarOff() {
        Activity activity = new Activity() {
            @Override
            public Resources getResources() {
                if (broken) throw new IllegalStateException();
                return new Resources(null, null, null) {
                    @Override
                    public DisplayMetrics getDisplayMetrics() {
                        return new DisplayMetrics();
                    }
                };
            }
        };
        RedditPage page = new RedditPage(activity);
        RedditPage.shown = new WeakReference<>(page);
        BarHooks.on = true;
        broken = true;
        page.eachFrame();
        assertFalse(BarHooks.isOn());
        // And again with the next one, without an error of its own.
        page.eachFrame();
        assertTrue(RedditPage.shown.get() == page);
    }
}
