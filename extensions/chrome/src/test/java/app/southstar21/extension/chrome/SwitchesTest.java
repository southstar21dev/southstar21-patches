package app.southstar21.extension.chrome;

import static org.junit.Assert.assertArrayEquals;

import org.junit.Test;

public class SwitchesTest {
    private static final String OFF = "--disable-features=AndroidSurfaceControl";

    private static String[] of(String... all) {
        return all;
    }

    @Test
    public void onItsOwn() {
        assertArrayEquals(of("", OFF), Switches.withoutLayers(null));
        assertArrayEquals(of("", OFF), Switches.withoutLayers(of()));
        assertArrayEquals(of("_", OFF), Switches.withoutLayers(of("_")));
    }

    @Test
    public void besideOthers() {
        assertArrayEquals(of("_", OFF, "--one", "--", "file"), Switches.withoutLayers(of("_", "--one", "--", "file")));
    }

    @Test
    public void whatWasOffStaysOff() {
        assertArrayEquals(of("_", "--disable-features=One,AndroidSurfaceControl", "--two"),
                Switches.withoutLayers(of("_", "--disable-features=One", "--two")));
        assertArrayEquals(of("_", OFF), Switches.withoutLayers(of("_", "--disable-features=")));
    }

    @Test
    public void theLastOfTwoCounts() {
        assertArrayEquals(of("_", "--disable-features=One", "--disable-features=Two,AndroidSurfaceControl"),
                Switches.withoutLayers(of("_", "--disable-features=One", "--disable-features=Two")));
    }
}
