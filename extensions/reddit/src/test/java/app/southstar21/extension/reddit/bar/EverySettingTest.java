package app.southstar21.extension.reddit.bar;

import org.junit.Test;

import java.util.HashMap;
import java.util.Map;

import app.southstar21.extension.shared.menu.EverySetting;

public class EverySettingTest {
    /** What the menu leaves out in a test, each with its reason. */
    private static final Map<String, String> LEFT = new HashMap<>();

    static {
        LEFT.put(SearchButton.ON.key, "only when the patch found Reddit's search");
        LEFT.put(PageSide.ON.key, "only when the patch found the screen around the page");
    }

    @Test
    public void searchFindsItAndResetPutsItBack() throws Exception {
        EverySetting.check(RedditApp.MENU, LEFT);
    }
}
