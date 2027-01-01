package app.southstar21.extension.chrome.signin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import android.accounts.AuthenticatorException;

import app.southstar21.extension.chrome.signin.MicroGCheck.State;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

public class MicroGSignInTest {
    @Test
    public void googlesAccountsAreMicroGs() {
        assertEquals("app.morphe", AccountTypes.forMicroG("com.google"));
        assertEquals("com.google", AccountTypes.forChrome("app.morphe"));
    }

    @Test
    public void otherAccountsStayAsTheyAre() {
        for (String type : new String[]{"com.google.work", "cn.google", "com.example", "app.morphe.work", ""}) {
            assertEquals(type, AccountTypes.forMicroG(type));
            assertEquals(type, AccountTypes.forChrome(type));
        }
        assertNull(AccountTypes.forMicroG(null));
        assertNull(AccountTypes.forChrome(null));
    }

    @Test
    public void noAccountIsAnErrorChromeKnows() {
        MicroGSignIn.Refused refused = new MicroGSignIn.Refused();
        assertTrue(refused.isDone());
        assertFalse(refused.isCancelled());
        assertThrows(AuthenticatorException.class, refused::getResult);
    }

    @Test
    public void everyRefusalSaysWhyInTwoLines() {
        Set<String> said = new HashSet<>();
        for (State state : State.values()) {
            if (state == State.OURS) continue;
            String message = MicroGSignIn.message(state);
            assertTrue(message, message.length() <= 80);
            assertTrue(said.add(message));
        }
    }

    @Test
    public void whatCannotBeCheckedIsNotAccepted() {
        assertEquals(State.ANOTHER, MicroGSignIn.state(null));
        // The patch puts Chrome's own error here. Without it the call still doesn't go on.
        assertFalse(MicroGSignIn.saidWhy());
    }
}
