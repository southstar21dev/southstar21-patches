package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;

import android.view.View;
import android.view.ViewGroup;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

/** Until a sheet opens the window isn't searched on every frame, and the sheet is found at once. */
public class SheetSearchTest {
    private static final int CONTAINER = 1, PARENT = 2, PANEL = 3;

    /** How often a part of the window was searched. */
    private int looks;
    private final Group parent = new Group(PARENT), root = new Group(0, parent);
    private final SheetSearch search = new Search(PARENT);

    @Test
    public void aSheetIsFoundTheMomentItsContainerIsAdded() {
        Group panel = new Group(PANEL);
        assertNull(search.find(PANEL));
        looks = 0;
        for (int i = 0; i < 100; i++) assertNull(search.find(PANEL));
        assertEquals(0, looks);
        parent.add(new Group(CONTAINER, panel));
        assertSame(panel, search.find(PANEL));
    }

    @Test
    public void ofTwoContainersTheFirstThatHasItWins() {
        Group panel = new Group(PANEL);
        assertNull(search.find(PANEL));
        parent.add(new Group(CONTAINER));
        parent.add(new Group(CONTAINER, panel));
        parent.add(new Group(CONTAINER, new Group(PANEL)));
        parent.add(new Group(CONTAINER));
        assertSame(panel, search.find(PANEL));
    }

    @Test
    public void aSheetElsewhereIsFoundEveryTimeUntilItGoes() {
        Group panel = new Group(PANEL);
        root.add(panel);
        assertSame(panel, search.find(PANEL));
        assertSame(panel, search.find(PANEL));
        panel.attached = false;
        assertNull(search.find(PANEL));
    }

    @Test
    public void withoutTheParentTheWindowIsSearchedAsBefore() {
        Group panel = new Group(PANEL);
        root.add(panel);
        SheetSearch whole = new Search(0);
        assertSame(panel, whole.find(PANEL));
        assertSame(panel, whole.find(PANEL));
    }

    private final class Search extends SheetSearch {
        Search(int parentId) {
            super(root, CONTAINER, parentId);
        }

        @Override
        View in(View view, int id) {
            looks++;
            return first((Group) view, id);
        }

        private View first(Group group, int id) {
            if (group.id == id) return group;
            for (Group child : group.children) {
                View found = child.attached ? first(child, id) : null;
                if (found != null) return found;
            }
            return null;
        }
    }

    private final class Group extends ViewGroup {
        final int id;
        final List<Group> children = new ArrayList<>();
        boolean attached = true;

        Group(int id, Group... children) {
            super(null);
            this.id = id;
            for (Group child : children) add(child);
        }

        void add(Group child) {
            children.add(child);
        }

        @Override
        public boolean isAttachedToWindow() {
            return attached;
        }

        @Override
        public View getRootView() {
            return root;
        }

        @Override
        public int getChildCount() {
            return children.size();
        }

        @Override
        public View getChildAt(int i) {
            return children.get(i);
        }

        @Override
        public int getId() {
            return id;
        }

        @Override
        protected void onLayout(boolean changed, int l, int t, int r, int b) {
        }
    }
}
