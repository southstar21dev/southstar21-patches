package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class PlayerFadeTest {
    @Test
    public void aFadeInWaitsAtItsStartForTheSession() {
        assertEquals(0f, PlayerFade.levelWithoutSession(true, true, 0f), 0f);
        assertEquals(0.5f, PlayerFade.levelWithoutSession(true, true, 0.5f), 0f);
    }

    @Test
    public void withoutAFadeInOrAfterTheWaitTheSongPlaysAtFullVolume() {
        assertEquals(1f, PlayerFade.levelWithoutSession(true, false, 0f), 0f);
        assertEquals(1f, PlayerFade.levelWithoutSession(false, true, 0f), 0f);
    }

    @Test
    public void theWaitEnds() {
        assertFalse(PlayerFade.isWaiting(0, 500));
        assertTrue(PlayerFade.isWaiting(1000, 1000));
        assertTrue(PlayerFade.isWaiting(1000, 1000 + PlayerFade.SESSION_WAIT_MS - 1));
        assertFalse(PlayerFade.isWaiting(1000, 1000 + PlayerFade.SESSION_WAIT_MS));
    }
}
