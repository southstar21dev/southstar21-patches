package app.southstar21.extension.shared.community;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** The policy says what is so: sentences that turned out wrong stay out, and who agreed before is told what changed. */
public class PrivacyTest {
    private static String all() {
        StringBuilder out = new StringBuilder(Privacy.INTRO + Privacy.LEAVE_HOW);
        for (Privacy.Section section : Privacy.SECTIONS) {
            for (Privacy.Item item : section.items) out.append('\n').append(item.title).append(": ").append(item.body);
        }
        return out.toString();
    }

    @Test
    public void everyVersionSaysWhatChanged() {
        assertEquals(Privacy.VERSION - 1, Privacy.CHANGES.length);
        assertEquals(Privacy.CHANGES[Privacy.VERSION - 2].length, Privacy.changesSince(Privacy.VERSION - 1).size());
    }

    @Test
    public void whatWasWrongIsPutRight() {
        String text = all();
        assertFalse(text.contains("up to a minute"));
        assertFalse(text.contains("Delete everything at once"));
        for (String said : new String[]{"up to an hour", "Cloudflare, which stands in front", "One id for all of it",
                "Google Play services", "sent without signing in", "edit history", "taken out on this phone"}) {
            assertTrue(said, text.contains(said));
        }
    }
}
