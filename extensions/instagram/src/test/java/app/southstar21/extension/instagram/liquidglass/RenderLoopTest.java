package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;

import org.junit.Before;
import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** Which recordings would draw themselves, and that recording the same views again costs nothing. */
public class RenderLoopTest {
    /** A view in a window. It has no parent: only itself is inside it. */
    private static final class Shown extends View {
        Shown() {
            super(null);
        }

        @Override
        public boolean isAttachedToWindow() {
            return true;
        }

        @Override
        public View getRootView() {
            return ROOT;
        }
    }

    private static final View ROOT = new View(null);

    /** The window counts as watched already: there is no observer to listen to here. */
    @Before
    @SuppressWarnings("unchecked")
    public void setUp() throws Exception {
        Field watched = RenderLoop.class.getDeclaredField("WATCHED");
        watched.setAccessible(true);
        ((Set<View>) watched.get(null)).add(ROOT);
    }

    private static void record(RenderLoop.Recording recording, View... views) {
        recording.begin();
        for (View v : views) RenderLoop.recorded(v);
        recording.end();
    }

    @SuppressWarnings("unchecked")
    private static List<Object> kept(RenderLoop.Recording recording) throws Exception {
        Field views = RenderLoop.Recording.class.getDeclaredField("views");
        views.setAccessible(true);
        return new ArrayList<>((List<Object>) views.get(recording));
    }

    @Test
    public void aRecordingOfItsOwnHostIsALoop() {
        RenderLoop.Recording recording = new RenderLoop.Recording("own host");
        View host = new Shown();
        record(recording, new Shown());
        assertTrue(recording.drawIn(host));
        record(recording, new Shown(), host);
        assertFalse(recording.drawIn(host));
        assertTrue("dropped, so drawn plain", recording.drawIn(host));
    }

    @Test
    public void twoRecordingsOfEachOtherAreALoop() {
        RenderLoop.Recording a = new RenderLoop.Recording("a"), b = new RenderLoop.Recording("b");
        View hostA = new Shown(), hostB = new Shown();
        record(a, hostB);
        assertTrue(a.drawIn(hostA));
        record(b, hostA);
        assertFalse(b.drawIn(hostB));
    }

    /** A page or a bar's place, holding {@code children}. */
    private static final class Group extends ViewGroup {
        private final View[] children;

        Group(View... children) {
            super(null);
            this.children = children;
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
        }

        @Override
        public int getChildCount() {
            return children.length;
        }

        @Override
        public View getChildAt(int index) {
            return children[index];
        }
    }

    /** Another patch's blur on {@code page} of what is before the last of {@code views}. */
    private static RenderLoop.Foreign blur(View page, View... views) {
        View above = views[views.length - 1];
        Group parent = new Group(views);
        return new RenderLoop.Foreign() {
            @Override
            public View host() {
                return page;
            }

            @Override
            public View above() {
                return above;
            }

            @Override
            public ViewGroup parent() {
                return parent;
            }
        };
    }

    /** #244's kind: HushGram's bands on the page record the tab bar, whose glass records the page. */
    @Test
    public void aLoopThroughAnotherPatchsBlurIsCut() {
        RenderLoop.Foreign before = RenderLoop.foreign;
        try {
            View page = new Shown(), bar = new Shown(), top = new Shown();
            RenderLoop.Recording glass = new RenderLoop.Recording("glass");
            record(glass, page);
            RenderLoop.foreign = blur(page, page, top, bar);
            assertTrue("the bar isn't in it", glass.drawIn(bar));
            RenderLoop.foreign = blur(page, page, bar, top);
            assertFalse(glass.drawIn(bar));
            assertTrue("dropped, so drawn plain", glass.drawIn(bar));
        } finally {
            RenderLoop.foreign = before;
        }
    }

    @Test
    public void whatALongerRecordingHeldNoLongerCounts() {
        RenderLoop.Recording recording = new RenderLoop.Recording("shorter");
        View host = new Shown(), other = new Shown();
        record(recording, other, host);
        record(recording, other);
        assertTrue(recording.drawIn(host));
    }

    @Test
    public void theSameViewsKeepTheirReferences() throws Exception {
        RenderLoop.Recording recording = new RenderLoop.Recording("again");
        View one = new Shown(), two = new Shown();
        record(recording, one, two, one);
        List<Object> first = kept(recording);
        assertEquals("each view once", 2, first.size());
        record(recording, one, two);
        List<Object> second = kept(recording);
        for (int i = 0; i < 2; i++) assertSame(first.get(i), second.get(i));
    }
}
