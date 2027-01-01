package app.southstar21.extension.reddit.bar;

import android.util.Log;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

import app.southstar21.extension.reddit.Bridge;
import app.southstar21.extension.reddit.RedditHooks;
import kotlin.jvm.functions.Function1;

/**
 * The pages that Reddit ends above its bar, and so with a hard line above ours: the inbox and the profile.
 * Here they go on to the screen's bottom like the feeds do, and their lists keep the bar's room at their end.
 * <p>
 * Only known pages do. What scrolls in them is one of Compose's lazy lists or something it scrolls as a whole, and
 * both are given that room by where they end on the screen; anything else would stay under the bar.
 * <p>
 * Mostly called while Compose builds a page: nothing in here may throw.
 */
@SuppressWarnings("unused")
public final class PageEnd {
    /** A profile anybody can open. The others have buttons to sign in at their bottom, and no list, as long as nobody is. */
    private static final String ANYBODYS = "com.reddit.profile.ui.screens.detail.ProfileDetailsScreen";
    private static final Set<String> PAGES = new HashSet<>(Arrays.asList(
            "com.reddit.unifiedinbox.impl.home.UnifiedInboxScreen",
            "com.reddit.notification.impl.ui.pager.InboxTabPagerScreen",
            "com.reddit.profile.ui.screens.detail.ProfileDetailsNavTabScreen",
            ANYBODYS));
    private static boolean broken;
    /** The page Reddit is placing. */
    private static WeakReference<Object> placed = new WeakReference<>(null);
    /** What was decided for a page, which holds as long as it's there: its lists go by it. */
    private static final Map<Object, Boolean> decided = new WeakHashMap<>();
    /** Every list seen by its state, {@link #NONE} for one that isn't on such a page. */
    private static final Map<Object, List> lists = new WeakHashMap<>();
    private static final List NONE = new List(null);
    /** The one being composed. */
    private static List list = NONE;
    /** The height of Android's navigation bar in dp. */
    private static float navigationBar;

    private PageEnd() {
    }

    /** One list that goes on behind the bar. */
    private static final class List implements Function1<Object, Object> {
        /** How far its end reaches into Android's navigation bar, in dp: a Compose state of a Float, below 0 above it. */
        final Object reaches;
        private Object modifier, ownModifier, padding;
        private Padding ownPadding;

        List(Object reaches) {
            this.reaches = reaches;
        }

        /** Told its place whenever that changes. */
        @Override
        public Object invoke(Object at) {
            try {
                RedditPage page = RedditPage.shown();
                if (page == null || !Bridge.isAttached(at)) return null;
                navigationBar = page.navigationBarDp();
                float below = page.belowDp(StockBar.bottom(Bridge.toRoot(at, 0L), Bridge.size(at)));
                float now = navigationBar - below;
                if ((Float) Bridge.readState(reaches) != now) Bridge.writeState(reaches, now);
            } catch (Throwable t) {
                stop("The end of a list is unknown", t); // i18n: skip
            }
            return null;
        }
    }

    /** What a list keeps free around its rows: the same as before, and the bar's room below. Compose's interface is added when patching. */
    public static final class Padding {
        public final Object theirs;
        private final List of;

        Padding(Object theirs, List of) {
            this.theirs = theirs;
            this.of = of;
        }

        public float bottom(float original) {
            try {
                return original + room((Float) Bridge.readState(of.reaches), StockBar.isAway() ? StockBar.heightDp() : 0f, navigationBar);
            } catch (Throwable t) {
                stop("The room under a list is unknown", t); // i18n: skip
                return original;
            }
        }
    }

    // region From Reddit

    /** A page is about to be placed over or above the bar. */
    public static void page(Object screen) {
        placed = new WeakReference<>(screen);
    }

    /** Whether that page ends above the bar. */
    public static boolean above(boolean original) {
        Object page = placed.get();
        try {
            return original && !(page != null && !broken && BarHooks.isOn() && StockBar.isAway() && goesOn(page));
        } catch (Throwable t) {
            stop("A page can't go on behind the bar", t); // i18n: skip
            return original;
        }
    }

    /** A list is about to be composed. Which page it's on is only looked up the first time. */
    public static void list(Object state, Object padding, boolean reversed, boolean vertical) {
        list = NONE;
        if (broken || state == null || !vertical || reversed || !BarHooks.isOn()) return;
        try {
            List known = lists.get(state);
            if (known == null) {
                RedditPage page = RedditPage.shown();
                known = page != null && page.front() != null && goesOn(page.front()) ? new List(Bridge.newState(navigationBar)) : NONE;
                lists.put(state, known);
            }
            list = known;
        } catch (Throwable t) {
            stop("A list can't be looked at", t); // i18n: skip
        }
    }

    /** Its modifier. The same for the same one, or Compose would lay the list out anew each time. */
    public static Object listModifier(Object modifier) {
        List of = list;
        // A list composed anew by itself brings along what it was given here before.
        if (of == NONE || modifier == of.ownModifier) return modifier;
        try {
            if (of.ownModifier == null || of.modifier != modifier) {
                of.ownModifier = Bridge.positioned(modifier, of);
                of.modifier = modifier;
            }
            return of.ownModifier;
        } catch (Throwable t) {
            stop("A list can't be followed", t); // i18n: skip
            return modifier;
        }
    }

    public static Object listPadding(Object padding) {
        List of = list;
        if (of == NONE || padding == null) return padding;
        if (padding instanceof Padding) padding = ((Padding) padding).theirs;
        if (of.ownPadding == null || of.padding != padding) {
            of.ownPadding = new Padding(padding, of);
            of.padding = padding;
        }
        return of.ownPadding;
    }

    /** Something is about to be made scrollable as a whole. The modifier up to there. */
    public static Object scroll(Object modifier, Object state, boolean vertical) {
        list(state, null, false, vertical);
        return listModifier(modifier);
    }

    /** The modifier with that, to go on with inside of it. */
    public static Object scrolled(Object modifier) {
        List of = list;
        list = NONE;
        if (of == NONE) return modifier;
        try {
            if (of.ownPadding == null) of.ownPadding = new Padding(Bridge.noPadding(), of);
            return Bridge.padded(modifier, of.ownPadding);
        } catch (Throwable t) {
            stop("There's no room under a page", t); // i18n: skip
            return modifier;
        }
    }

    // endregion

    private static boolean goesOn(Object screen) {
        Boolean known = decided.get(screen);
        if (known == null) decided.put(screen, known = goesOn(screen.getClass().getName(), Avatar.signedIn()));
        return known;
    }

    static boolean goesOn(String page, boolean signedIn) {
        return PAGES.contains(page) && (signedIn || page.equals(ANYBODYS));
    }

    /**
     * The room a list needs at its end, in dp.
     *
     * @param reaches how far it reaches into Android's navigation bar, below 0 for one that ends above that
     */
    static float room(float reaches, float bar, float navigationBar) {
        return Math.max(0f, Math.min(reaches, navigationBar) + bar);
    }

    private static void stop(String why, Throwable t) {
        Log.e(RedditHooks.TAG, why, t);
        broken = true;
    }
}
