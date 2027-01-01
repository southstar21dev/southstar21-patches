package app.southstar21.extension.youtube;

import org.junit.Test;

import java.util.Collections;

import app.southstar21.extension.shared.menu.EverySetting;

public class EverySettingTest {
    @Test
    public void searchFindsItAndResetPutsItBack() throws Exception {
        EverySetting.check(YouTubeApp.MENU, Collections.emptyMap());
    }
}
