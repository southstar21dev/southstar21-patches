package app.southstar21.extension.instagram.reels;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** Which Reels players Stop scrolling and Block Reels player leave alone, by the names Instagram 460 gives them. */
public class ReelsTabTest {
    @Test
    public void theTabIsLeftAlone() {
        assertEquals(Boolean.TRUE, DisableReelsPatch.isTabModule("clips_viewer_clips_tab"));
        assertEquals(Boolean.TRUE, DisableReelsPatch.isTabModule("clips_viewer_homecoming_fyp"));
    }

    @Test
    public void openedReelsAreNot() {
        for (String module : new String[]{"clips_viewer_feed_timeline", "clips_viewer_clips_profile",
                "clips_viewer_direct", "clips_viewer_explore_popular_minor_unit"}) {
            assertEquals(module, Boolean.FALSE, DisableReelsPatch.isTabModule(module));
        }
    }

    @Test
    public void otherPagesSayNothing() {
        assertNull(DisableReelsPatch.isTabModule(null));
        assertNull(DisableReelsPatch.isTabModule("UNKNOWN"));
        assertNull(DisableReelsPatch.isTabModule("feed_timeline"));
    }
}
