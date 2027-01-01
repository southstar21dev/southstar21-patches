package app.southstar21.extension.youtubemusic.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import org.junit.After;
import org.junit.Test;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.HashMap;
import java.util.Map;

/** A value stored as another type reads as the default, and everything else still loads. */
public class WrongTypeTest {
    @After
    public void unload() {
        TestPreferences.unload();
    }

    @Test
    public void everyKeyAsAnotherType() throws Exception {
        Map<String, Object> stored = new HashMap<>();
        for (Map.Entry<String, Class<?>> type : Settings.types().entrySet()) {
            stored.put(type.getKey(), type.getValue() == String.class ? (Object) 1 : "x");
        }
        for (String key : new String[]{"player_hide_cover", "welcome_shown", "menu_language", "player_song_speeds",
                "library_chip", "library_chip_label"}) {
            stored.put(key, 1.5f);
        }
        TestPreferences.load(stored);
        assertNotNull(Settings.preferences());
        for (Method method : Settings.class.getDeclaredMethods()) {
            Class<?> result = method.getReturnType();
            if (!Modifier.isStatic(method.getModifiers()) || method.getParameterCount() != 0
                    || result != boolean.class && result != int.class && result != String.class) {
                continue;
            }
            method.setAccessible(true);
            method.invoke(null);
        }
        assertEquals(-1, Settings.libraryChip());
        assertEquals(0, Settings.storedSet("told").size());
        assertEquals(true, Settings.lightweightGlass());
    }
}
