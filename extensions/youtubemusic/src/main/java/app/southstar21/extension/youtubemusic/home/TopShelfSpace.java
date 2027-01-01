package app.southstar21.extension.youtubemusic.home;

import android.app.Activity;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.WeakHashMap;

import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.youtubemusic.Pages;
import app.southstar21.extension.youtubemusic.Res;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;

/**
 * The space above Home's first shelf, when that shelf is hidden.
 * <p>
 * YouTube Music's first shelf brings the space under the chips itself. Hidden, it's an item without a height:
 * the next shelf sits right under the chips, and the list, which doesn't count such an item as one on screen,
 * takes itself for scrolled, so YouTube Music shows the line under the top bar. Here the list gets the space as
 * its own padding (its views are used for other items all the time, so they can't keep it), and the line goes
 * while nothing but hidden shelves is above.
 */
final class TopShelfSpace {
    /** The space YouTube Music's first shelf has above its title. */
    private static final float SPACE_DP = 16f;

    private static int listId = -1, barId, lineId;
    /** The list's own computeVerticalScrollOffset, which View keeps protected. */
    private static Method offsetMethod;

    /** Home's list, and what was done to each list so far: the app keeps its pages. */
    private static WeakReference<ViewGroup> lastList = new WeakReference<>(null);
    private static final Map<ViewGroup, State> states = new WeakHashMap<>();

    /** Nothing was decided, as the list is changing: to be asked again with the next frame. */
    static boolean unsettled;

    private static final class State {
        final WeakReference<View> line;
        /** How many hidden shelves the list starts with. */
        int above;
        /** The list's top padding with the space in it, or -1 without. */
        int paddedTop = -1;
        /** The space is new: the list stays where it was, so it's still to be pulled down to it. */
        boolean pull;
        boolean lineHidden;

        State(View line) {
            this.line = new WeakReference<>(line);
        }
    }

    private TopShelfSpace() {
    }

    /** Before a frame that follows a layout. @return whether the list has to be laid out again first. */
    static boolean afterLayout(Activity activity) {
        if (listId == -1) {
            barId = Res.id(activity, "app_bar");
            lineId = Res.id(activity, "toolbar_divider");
            listId = Res.id(activity, "section_list_content");
        }
        if (listId == 0 || !Pages.HOME.equals(Pages.top(activity))) return false;
        ViewGroup list = lastList.get();
        if (list == null || !list.isShown()) {
            // Only in Home's own page: others, and panels over them, have a list with the same id.
            View page = Pages.topPage(activity);
            list = shownList(page);
            if (list == null) return false;
            lastList = new WeakReference<>(list);
            if (!states.containsKey(list)) {
                View bar = barId == 0 ? null : page.findViewById(barId);
                states.put(list, new State(bar == null || lineId == 0 ? null : bar.findViewById(lineId)));
            }
        }
        return apply(list);
    }

    /** Before a frame that follows a scroll. @return whether the list has to be laid out again first. */
    static boolean afterScroll() {
        ViewGroup list = lastList.get();
        return list != null && list.isShown() && apply(list);
    }

    private static boolean apply(ViewGroup list) {
        State state = states.get(list);
        if (state == null) return false;
        unsettled = !settled(list);
        if (unsettled) return false;
        try {
            int count = list.getChildCount(), empty = 0;
            while (empty < count && list.getChildAt(empty).getHeight() == 0) empty++;
            if (empty == count) return false;
            View first = list.getChildAt(empty);
            int space = Dims.dp(list.getContext(), SPACE_DP);
            if (state.pull) {
                state.pull = false;
                list.scrollBy(0, -space);
                return true;
            }
            int before = before(list, first, empty);
            // Not laid out yet.
            if (before < 0) return false;
            boolean start = first.getTop() == list.getPaddingTop();
            if (start && before == 0) state.above = 0;
            else if (start && empty > 0 && before == empty) state.above = empty;

            boolean padded = state.paddedTop >= 0 && list.getPaddingTop() == state.paddedTop;
            if (state.above > 0 != padded) {
                int top = list.getPaddingTop() + (padded ? -space : space);
                state.paddedTop = padded ? -1 : top;
                state.pull = !padded;
                list.setClipToPadding(false);
                list.setPadding(list.getPaddingLeft(), top, list.getPaddingRight(), list.getPaddingBottom());
                return true;
            }
            return line(state, start && state.above > 0 && before == state.above);
        } catch (Throwable t) {
            // Once: it would come back with every frame.
            states.put(list, null);
            Log.e(YouTubeMusicHooks.TAG, "Home's first shelf", t);
            return false;
        }
    }

    /** Hides the line at the top of the list, or gives it back. */
    private static boolean line(State state, boolean hide) {
        View line = state.line.get();
        if (line == null) return false;
        if (hide) {
            state.lineHidden = true;
            if (line.getVisibility() != View.VISIBLE) return false;
            line.setVisibility(View.GONE);
            return true;
        }
        if (!state.lineHidden) return false;
        state.lineHidden = false;
        // Without hidden shelves above, YouTube Music is right about it.
        if (state.above == 0 || line.getVisibility() == View.VISIBLE) return false;
        line.setVisibility(View.VISIBLE);
        return true;
    }

    /** How many items are above the first one with a height, as the list itself counts. */
    private static int before(ViewGroup list, View first, int index) throws ReflectiveOperationException {
        // What's only behind the floating bar isn't on screen to the list.
        int end = list.getChildCount() - 1, bottom = list.getHeight() - list.getPaddingBottom();
        while (end > index && list.getChildAt(end).getTop() >= bottom) end--;
        return itemsBefore(offset(list) + first.getTop() - list.getPaddingTop(),
                list.getChildAt(end).getBottom() - first.getTop(), end - index + 1);
    }

    /**
     * Whether the list holds one set of shelves, from top to bottom. After a refresh or a filter, those that
     * fade out are still in it with the new ones.
     */
    private static boolean settled(ViewGroup list) {
        int last = Integer.MIN_VALUE;
        for (int i = 0, count = list.getChildCount(); i < count; i++) {
            View child = list.getChildAt(i);
            if (child.getHeight() == 0) continue;
            if (child.getTop() <= last) return false;
            last = child.getTop();
        }
        return true;
    }

    /**
     * A list guesses how far it's scrolled: the items before the first on screen, each as high as those on
     * screen are on average. This gives their number back.
     *
     * @param offset what the list says, without how far the first item itself is scrolled out
     * @param height from the first item on screen to the end of the last
     * @param shown  the items on screen
     */
    static int itemsBefore(int offset, int height, int shown) {
        return height <= 0 || shown <= 0 ? -1 : Math.round(offset * (float) shown / height);
    }

    private static int offset(ViewGroup list) throws ReflectiveOperationException {
        Method method = offsetMethod;
        if (method == null || !method.getDeclaringClass().isInstance(list)) {
            method = list.getClass().getMethod("computeVerticalScrollOffset");
            offsetMethod = method;
        }
        return (Integer) method.invoke(list);
    }

    /** The list on screen: pages kept behind have one of their own with the same id. */
    private static ViewGroup shownList(View view) {
        if (!(view instanceof ViewGroup) || view.getVisibility() != View.VISIBLE) return null;
        ViewGroup group = (ViewGroup) view;
        if (group.getId() == listId) return group.isShown() ? group : null;
        for (int i = group.getChildCount() - 1; i >= 0; i--) {
            ViewGroup found = shownList(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }
}
