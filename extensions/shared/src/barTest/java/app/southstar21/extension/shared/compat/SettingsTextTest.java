package app.southstar21.extension.shared.compat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** The settings as the text Morphe Patches export: the same back, and nothing that isn't a setting. */
public class SettingsTextTest {
    private static final Map<String, Class<?>> KNOWN = new HashMap<>();

    static {
        KNOWN.put("glass", Boolean.class);
        KNOWN.put("size", Integer.class);
        KNOWN.put("big", Integer.class);
        for (String key : new String[]{"name", "empty", "digits"}) KNOWN.put(key, String.class);
    }

    @Test
    public void comesBackAsItWas() throws Exception {
        Map<String, Object> stored = new HashMap<>();
        stored.put("glass", false);
        stored.put("size", -3);
        stored.put("name", "Mi música & 100% = \n'true' 🎵");
        stored.put("empty", "");
        stored.put("digits", "12");
        assertEquals(stored, SettingsText.read(SettingsText.write(stored, KNOWN), KNOWN));
    }

    @Test
    public void leavesOutWhatIsNotASetting() throws Exception {
        Map<String, Object> stored = new HashMap<>();
        stored.put("welcome_shown", true);
        stored.put("told", Collections.singleton("clash"));
        stored.put("size", 2);
        assertEquals("v1&size=2", SettingsText.write(stored, KNOWN));
        assertEquals(Collections.singletonMap("size", 2), SettingsText.read("v1&welcome_shown=true&size=2", KNOWN));
    }

    /** YouTube Music keeps Community's in the same file. People paste their exports in chats. */
    @Test
    public void neverCarriesTheSignInOrTheAgreement() throws Exception {
        Map<String, Object> stored = new HashMap<>();
        stored.put("community_token", "secret");
        stored.put("community_install", "id");
        stored.put("community_agreed_version", 6);
        stored.put("size", 2);
        assertEquals("v1&size=2", SettingsText.write(stored, KNOWN));
        assertEquals(Collections.singletonMap("size", 2),
                SettingsText.read("v1&community_token='secret&community_agreed_version=6&size=2", KNOWN));
    }

    /** Stored as another type, Android would throw each time it's read. */
    @Test
    public void skipsAnotherType() throws Exception {
        assertEquals(Collections.singletonMap("size", 2), SettingsText.read("v1&glass=1&name=true&size=2", KNOWN));
        assertEquals("v1", SettingsText.write(Collections.singletonMap("glass", 1), KNOWN));
    }

    @Test
    public void tellsNoneChangedFromNoText() throws Exception {
        assertEquals("v1", SettingsText.write(Collections.emptyMap(), KNOWN));
        assertEquals(Collections.emptyMap(), SettingsText.read("v1", KNOWN));
        assertNull(SettingsText.read("", KNOWN));
        assertNull(SettingsText.read(null, KNOWN));
        assertNull(SettingsText.read("v2&size=2", KNOWN));
    }

    @Test
    public void skipsWhatCannotBeRead() {
        assertEquals(Collections.singletonMap("size", 2),
                SettingsText.read("v1&&=1&glass&big=99999999999&name='%zz&size=2", KNOWN));
    }
}
