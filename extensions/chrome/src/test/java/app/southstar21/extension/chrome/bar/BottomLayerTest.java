package app.southstar21.extension.chrome.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.chrome.BottomLayer;

public class BottomLayerTest {
    private final BottomLayer layer = new BottomLayer();

    @Test
    public void takesNoRoomUntilItHasAHeight() {
        assertEquals(1, layer.layerVisibility());
        layer.set(0, true);
        assertEquals(1, layer.layerVisibility());
        layer.set(200, true);
        assertEquals(0, layer.layerVisibility());
        assertEquals(200, layer.layerHeight());
        layer.set(200, false);
        assertEquals(1, layer.layerVisibility());
        assertFalse(layer.isShown());
    }

    @Test
    public void itsRoomLeavesWithTheAddressBar() {
        layer.set(200, true);
        assertEquals(0, layer.layerScroll());
    }

    @Test
    public void saysWhenSomethingChanged() {
        assertTrue(layer.set(200, true));
        assertFalse(layer.set(200, true));
        assertTrue(layer.set(210, true));
        assertTrue(layer.set(210, false));
    }
}
