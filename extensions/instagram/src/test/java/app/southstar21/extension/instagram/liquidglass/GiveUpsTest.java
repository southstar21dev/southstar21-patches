package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** One chat the glass can't settle in must not keep it off the next ones (#223). */
public class GiveUpsTest {
    private final Object one = new Object(), two = new Object();

    @Test
    public void anotherChatStartsFresh() {
        GiveUps gaveUp = new GiveUps();
        assertTrue(gaveUp.mayTry(one, 0));
        gaveUp.add(one, 0);
        assertFalse(gaveUp.mayTry(one, 100));
        assertTrue(gaveUp.mayTry(two, 100));
    }

    @Test
    public void theSameChatIsTriedAgainLaterButNotForEver() {
        GiveUps gaveUp = new GiveUps();
        gaveUp.add(one, 0);
        assertTrue(gaveUp.mayTry(one, 1500));
        gaveUp.add(one, 2000);
        assertFalse(gaveUp.mayTry(one, 7000));
        assertTrue(gaveUp.mayTry(one, 8000));
        gaveUp.add(one, 8000);
        assertFalse(gaveUp.mayTry(one, 10_000_000));
    }

    @Test
    public void leavingTheChatStartsFresh() {
        GiveUps gaveUp = new GiveUps();
        for (int i = 0; i < GiveUps.MAX_TRIES; i++) gaveUp.add(one, 0);
        assertFalse(gaveUp.mayTry(one, 10_000_000));
        gaveUp.none();
        assertTrue(gaveUp.mayTry(one, 0));
    }
}
