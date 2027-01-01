package app.southstar21.extension.shared;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Test;

/** A caught error is told with where it happened, never with what someone wrote. */
public class ErrorsTest {
    @After
    public void putBack() {
        Errors.to(null);
    }

    @Test
    public void toldWithoutItsWords() {
        Throwable cause = new NumberFormatException("For input string: \"secret\"");
        Throwable plain = Errors.plain(new IllegalStateException("secret", cause));
        assertEquals("java.lang.IllegalStateException", plain.getMessage());
        assertEquals("java.lang.NumberFormatException", plain.getCause().getMessage());
        assertArrayEquals(cause.getStackTrace(), plain.getCause().getStackTrace());
        assertNull(plain.getCause().getCause());
    }

    @Test
    public void aFailingReportIsNoError() {
        Errors.to((what, t) -> {
            throw new IllegalStateException();
        });
        Errors.caught("Something", new RuntimeException());
    }
}
