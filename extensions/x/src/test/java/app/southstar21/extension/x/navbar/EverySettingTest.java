package app.southstar21.extension.x.navbar;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.shared.menu.EverySetting;

public class EverySettingTest {
    /** What the menu leaves out in a test, each with its reason. */
    private static final Map<String, String> LEFT = new HashMap<>();

    static {
        LEFT.put(ReplyBox.SHRINKS.key, "only when the patch found X's reply box");
    }

    @Test
    public void searchFindsItAndResetPutsItBack() throws Exception {
        EverySetting.check(XApp.MENU, LEFT);
    }
}
