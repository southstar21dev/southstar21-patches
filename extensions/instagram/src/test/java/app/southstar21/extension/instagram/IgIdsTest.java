package app.southstar21.extension.instagram;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class IgIdsTest {
    /** Those that ask for both names, or don't look anything up by it. */
    private static final List<String> KNOWN = Arrays.asList("BypassSignatureCheckPatch.java", "ChatGlass.java",
            "ExpressiveSheet.java", "IgIds.java", "MascotPatch.java", "MascotSignals.java", "ShareSheetGlass.java",
            "TabIcons.java", "TopBarIcons.java");

    /** In a copy of Instagram under another name its resources are under that name: only IgIds knows which. */
    @Test
    public void nobodyElseLooksThingsUpUnderInstagramsOwnName() throws IOException {
        try (Stream<Path> files = Files.walk(Paths.get("src/main/java"))) {
            TreeSet<String> found = files.filter(f -> f.toString().endsWith(".java")).filter(f -> {
                try {
                    return new String(Files.readAllBytes(f), StandardCharsets.UTF_8).contains("\"com.instagram.android\"");
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).map(f -> f.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
            assertEquals(new TreeSet<>(KNOWN), found);
        }
    }
}
