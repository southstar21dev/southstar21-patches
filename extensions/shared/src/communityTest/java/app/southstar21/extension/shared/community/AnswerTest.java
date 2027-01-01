package app.southstar21.extension.shared.community;

import static org.junit.Assert.assertEquals;

import org.junit.After;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.Errors;

/** What shows an answer of Community's fails: the app goes on, and it's told once. */
public class AnswerTest {
    private final List<String> told = new ArrayList<>();

    @After
    public void putBack() {
        Errors.to(null);
    }

    @Test
    public void anErrorInItStaysThere() {
        Errors.to((what, t) -> told.add(what + ": " + t.getMessage()));
        Api.answer((value, error) -> Integer.parseInt((String) value), "not a number", null);
        assertEquals(1, told.size());
        assertEquals("Showing Community's answer: java.lang.NumberFormatException", told.get(0));
        String[] got = new String[1];
        Api.answer((value, error) -> got[0] = error, null, "No network");
        assertEquals("No network", got[0]);
    }
}
