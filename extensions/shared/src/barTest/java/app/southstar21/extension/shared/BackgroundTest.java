package app.southstar21.extension.shared;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.After;
import org.junit.Test;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Background work that fails ends by itself: the app isn't closed for it, and it's told where to look. */
public class BackgroundTest {
    private final Thread.UncaughtExceptionHandler before = Thread.getDefaultUncaughtExceptionHandler();

    @After
    public void putBack() {
        Thread.setDefaultUncaughtExceptionHandler(before);
        Errors.to(null);
    }

    @Test
    public void anErrorNeverReachesTheProcess() throws InterruptedException {
        BlockingQueue<Throwable> process = new LinkedBlockingQueue<>();
        BlockingQueue<String> told = new LinkedBlockingQueue<>();
        Thread.setDefaultUncaughtExceptionHandler((thread, t) -> process.add(t));
        Errors.to((what, t) -> told.add(what + ": " + t.getMessage()));
        Background.run(() -> {
            throw new IllegalStateException("who@example.com");
        });
        assertEquals("Background work: java.lang.IllegalStateException", told.poll(5, TimeUnit.SECONDS));
        Background.runLong(() -> {
            throw new OutOfMemoryError("who@example.com");
        });
        assertEquals("Background work: java.lang.OutOfMemoryError", told.poll(5, TimeUnit.SECONDS));
        assertNull(process.poll(300, TimeUnit.MILLISECONDS));
    }
}
