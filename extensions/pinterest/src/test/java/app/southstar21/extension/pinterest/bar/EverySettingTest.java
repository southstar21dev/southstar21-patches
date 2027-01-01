package app.southstar21.extension.pinterest.bar;

import org.junit.Test;

import java.util.Collections;

import app.southstar21.extension.shared.menu.EverySetting;

public class EverySettingTest {
    @Test
    public void searchFindsItAndResetPutsItBack() throws Exception {
        EverySetting.check(PinterestApp.MENU, Collections.emptyMap());
    }
}
