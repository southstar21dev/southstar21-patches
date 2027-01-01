package app.southstar21.extension.instagram.tabs;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class TabsHookTest {
    private enum Tab { FEED, CLIPS, DIRECT, SEARCH, PROFILE }

    private static List<Object> last(Object... tabs) {
        List<Object> list = new ArrayList<>(Arrays.asList(tabs));
        TabsHook.moveLast(list, "SEARCH");
        return list;
    }

    @Test
    public void searchComesAfterProfile() {
        assertEquals(Arrays.<Object>asList(Tab.FEED, Tab.CLIPS, Tab.DIRECT, Tab.PROFILE, Tab.SEARCH),
                last(Tab.FEED, Tab.CLIPS, Tab.DIRECT, Tab.SEARCH, Tab.PROFILE));
    }

    @Test
    public void nothingMovesWithoutIt() {
        assertEquals(Arrays.<Object>asList(Tab.FEED, Tab.PROFILE), last(Tab.FEED, Tab.PROFILE));
        assertEquals(Arrays.<Object>asList(Tab.FEED, Tab.SEARCH), last(Tab.FEED, Tab.SEARCH));
        assertEquals(Arrays.<Object>asList("SEARCH", Tab.FEED), last("SEARCH", Tab.FEED));
    }
}
