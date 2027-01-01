package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class StylePictureTest {
    @Test
    public void withTooLittleMemoryThereIsNoPicture() {
        assertNull(StylePicture.made(() -> {
            throw new OutOfMemoryError();
        }));
        assertEquals("picture", StylePicture.made(() -> "picture"));
    }
}
