package app.southstar21.extension.shared.community;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** What an error's message says once it may leave the phone. */
public class SafeMessageTest {
    private static void kept(String message) {
        assertEquals(message, SafeMessage.of(message));
    }

    private static void becomes(String expected, String message) {
        assertEquals(expected, SafeMessage.of(message));
    }

    @Test
    public void androidsAndJavasOwnWordsStay() {
        kept("Attempt to invoke virtual method 'int android.view.View.getWidth()' on a null object reference");
        kept("Attempt to read from field 'int X.0aB.A00' on a null object reference");
        kept("java.lang.String cannot be cast to java.lang.Integer");
        kept("X.0aB cannot be cast to com.instagram.common.session.UserSession");
        kept("Index 5 out of bounds for length 3");
        kept("length=10; index=-1");
        kept("No field mFoo in class Landroid/view/View;");
        kept("android.view.View.getThing [int, class java.lang.String]");
        kept("The specified child already has a parent. You must call removeView() on the child's parent first.");
        kept("Software rendering doesn't support hardware bitmaps");
        kept("Resource ID #0x7f0a1234");
        kept("Broken pipe");
        kept("bar > header buttons > bar; row_feed_view holds EdgeBlurView");
        becomes("Canvas: trying to use a recycled bitmap android.graphics.Bitmap",
                "Canvas: trying to use a recycled bitmap android.graphics.Bitmap@1a2b3c");
        becomes("No virtual method foo(I)V in class LX/0aB; or its super classes...",
                "No virtual method foo(I)V in class LX/0aB; or its super classes (declaration of 'X.0aB' appears in /data/app/x/base.apk)");
        becomes("Unable to start activity ...: java.lang.IllegalStateException: Not an image",
                "Unable to start activity ComponentInfo{com.instagram.android/x.Y}: java.lang.IllegalStateException: Not an image");
        becomes("Unable to start activity ...: java.lang.IllegalStateException",
                "Unable to start activity ComponentInfo{com.instagram.android/x.Y}: java.lang.IllegalStateException: anna smith");
        becomes("...: open failed: ENOENT",
                "/storage/emulated/0/Anna Smith/x.jpg: open failed: ENOENT (No such file or directory)");
    }

    @Test
    public void whatVariesGoes() {
        becomes("No value for ...", "No value for anna.smith");
        becomes("Value ... of type java.lang.String cannot be converted to JSONObject",
                "Value anna smith of type java.lang.String cannot be converted to JSONObject");
        becomes("Value ... at ... of type java.lang.String cannot be converted to int",
                "Value see you at 8 at text of type java.lang.String cannot be converted to int");
        becomes("Unterminated string at character 12 of ...", "Unterminated string at character 12 of {name:anna,text:call me}");
        becomes("For input string: ...", "For input string: \"my secret caption\"");
        becomes("Can't open ...", "Can't open content://media/picker/0/anna.jpg");
        becomes("Unable to resolve host ...", "Unable to resolve host \"scontent-anna.cdninstagram.com\": No address associated with hostname");
        becomes("data parcel size # bytes", "data parcel size 31612345678 bytes");
    }

    @Test
    public void whatIsNotKnownDoesNotGo() {
        for (String message : new String[]{"anna smith", "anna.smith", "Unknown user anna.smith", "Unknown user 'anna.smith'",
                "Unknown tab 'holiday pics'", "Bad token IGQVJabcDEFghiJKLmno", "Bearer abcd-efgh-ijkl", "Bad place 52.3702, 4.8952",
                "Call +31 6 1234 5678", "Bad mail anna@example.com", "first", "No user 17841400000000000", "Не найдено",
                "caption \uD83D\uDE00", "   ", "", "word word word", "mField", "anna.smith cannot be cast to java.lang.String",
                "Attempt to invoke virtual method 'anna.smith()' on a null object reference",
                "anna > smith", "bar > anna", "Index anna out of bounds for length 3",
                "java.lang.String cannot be cast to java.lang.Integer, says anna"}) {
            assertNull(message, SafeMessage.of(message));
        }
        assertNull(SafeMessage.of(null));
        becomes("Broken pipe", "Broken pipe\nanna smith");
    }

    /** Whatever is put where a known message varies, no part of it comes out. */
    @Test
    public void nothingHostileComesOutOfAnyShape() throws Exception {
        java.lang.reflect.Field f = SafeMessage.class.getDeclaredField("SHAPES");
        f.setAccessible(true);
        String[] hostile = {"anna", "annasmith", "anna smith", "anna.smith", "@anna", "anna'", "\"anna\"", "https://x.com/?t=anna", "/sdcard/anna/x",
                "52.3702, 4.8952 anna", "anna: anna", "java.lang.Error: anna", "anna@1a2b"};
        for (String shape : (String[]) f.get(null)) {
            if (!shape.contains("{")) {
                String out = SafeMessage.of(shape);
                assertTrue(shape + ": " + out, out != null && (out.equals(shape) || out.endsWith("...")));
                continue;
            }
            for (String h : hostile) {
                String out = SafeMessage.of(shape.replaceAll("\\{[A-Za-z*>]*\\}", Matcher.quoteReplacement(h)));
                assertFalse(shape + " with " + h + " gave " + out, out != null && out.contains("anna"));
            }
        }
    }

    private static final Pattern THROWN = Pattern.compile("new [\\w.]*(?:Exception|Error)\\((\"(?:[^\"\\\\]|\\\\.)*\"[^;]*?)\\)\\)*;");
    private static final Pattern LITERAL = Pattern.compile("\"((?:[^\"\\\\]|\\\\.)*)\"");

    /**
     * Every message our own code throws with has its shape here, or a report wouldn't say what it was. With a number
     * where it varies, and with text, which must not come out.
     */
    @Test
    public void ourOwnMessagesHaveAShape() throws IOException {
        int found = 0;
        for (String dir : new String[]{"src/main/java", "../shared/src/main/java"}) {
            List<Path> files;
            try (Stream<Path> all = Files.walk(Paths.get(dir))) {
                files = all.filter(p -> p.toString().endsWith(".java")).collect(Collectors.toList());
            }
            for (Path file : files) {
                // Only Instagram's part sends messages, and its own classes are the ones to know.
                if (dir.startsWith("src") && !Files.exists(Paths.get("src/main/java/app/southstar21/extension/instagram"))) continue;
                Matcher m = THROWN.matcher(new String(Files.readAllBytes(file), StandardCharsets.UTF_8));
                while (m.find()) {
                    found++;
                    String number = filled(m.group(1), "7"), text = filled(m.group(1), "anna smith");
                    assertNotNull(file + ": \"" + number + "\" has no shape in SafeMessage", SafeMessage.of(number));
                    String out = SafeMessage.of(text);
                    assertTrue(file + ": " + out, out == null || !out.contains("anna"));
                }
            }
        }
        assertTrue("found " + found, found > 0);
    }

    /** {@code "Cut off at " + total + " of " + length} with {@code value} in place of each part that isn't text. */
    private static String filled(String expression, String value) {
        StringBuilder out = new StringBuilder();
        Matcher m = LITERAL.matcher(expression);
        int at = 0;
        while (m.find()) {
            if (expression.substring(at, m.start()).matches("(?s).*\\w.*")) out.append(value);
            out.append(m.group(1));
            at = m.end();
        }
        if (expression.substring(at).matches("(?s).*\\w.*")) out.append(value);
        return out.toString();
    }
}
