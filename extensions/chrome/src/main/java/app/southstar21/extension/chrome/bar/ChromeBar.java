package app.southstar21.extension.chrome.bar;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.Rect;
import android.net.Uri;
import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.lang.ref.WeakReference;
import java.util.Map;
import java.util.WeakHashMap;

import app.southstar21.extension.chrome.BottomLayer;
import app.southstar21.extension.chrome.Bridge;
import app.southstar21.extension.chrome.ChromeHooks;
import app.southstar21.extension.chrome.Res;
import app.southstar21.extension.chrome.SafeArea;
import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarKit;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.bar.FloatingBar;
import app.southstar21.extension.shared.liquidglass.Spring;
import app.southstar21.extension.shared.menu.PatchesMenu;

/**
 * The floating bar in one browser window. It stands over the page and the address bar and under Chrome's
 * messages, sheets and tab switcher. Pages run on behind it, and {@link PageFit} sees to it that nothing of
 * them stays there.
 */
@TargetApi(32) // What this Chrome needs itself.
public final class ChromeBar implements FloatingBar.Listener, PageCopy.Source {
    private static final Map<Activity, ChromeBar> BARS = new WeakHashMap<>();
    private static final Map<Activity, WeakReference<Object>> STACKERS = new WeakHashMap<>();
    /** Read once: a change takes a restart. */
    private static Boolean on;

    /** The open page's color at the bottom, or 0 while it isn't known. */
    private static int pageColor;

    static int pageColor() {
        return pageColor;
    }

    /** Whether the bar is on in this run of the app. */
    public static boolean on(Context context) {
        BarKit.init(context, ChromeApp.INSTANCE);
        if (on == null) on = BarSettings.ON.get();
        return on;
    }

    /** The same, for code without a context: false until it was asked with one. */
    public static boolean isOn() {
        return Boolean.TRUE.equals(on);
    }

    /** The main browser window comes to the front. */
    public static void onResume(Activity activity) {
        boolean wanted = on(activity);
        PatchesMenu.afterRestart(activity, ChromeApp.MENU);
        if (!wanted || BARS.containsKey(activity)) return;
        BARS.put(activity, new ChromeBar(activity));
    }

    /** Called often, and first before there is a bar. Null for a window that isn't an activity's. */
    public static void onStacker(Object stacker, Activity activity) {
        if (activity == null) return;
        WeakReference<Object> known = STACKERS.get(activity);
        if (known != null && known.get() == stacker) return;
        STACKERS.put(activity, new WeakReference<>(stacker));
        ChromeBar bar = BARS.get(activity);
        if (bar != null) bar.joined = false;
    }

    /** Whether the strip Chrome has under pages for the gesture handle goes, so they reach the screen's edge. */
    public static boolean noStrip(Object stacker) {
        for (Map.Entry<Activity, WeakReference<Object>> window : STACKERS.entrySet()) {
            if (window.getValue().get() != stacker) continue;
            ChromeBar bar = BARS.get(window.getKey());
            return bar != null && bar.floating != null && !bar.stopped && !bar.layer.isShown();
        }
        return false;
    }

    public static void onPageTouch(View holder, MotionEvent event) {
        ChromeBar bar = BARS.get(Res.activity(holder.getContext()));
        if (bar == null || bar.floating == null || bar.stopped) return;
        bar.copy.touched();
        bar.guarded(() -> bar.touched(event));
    }

    /** How far each web page is scrolled, as last heard. */
    private static final Map<Object, PageScroll> SCROLLS = new WeakHashMap<>();

    public static void onScroll(Object listener, PageScroll page) {
        Object web = Bridge.webOf(listener);
        if (web == null) return;
        SCROLLS.put(web, page);
        for (ChromeBar bar : BARS.values()) {
            if (bar.web.get() != web) continue;
            Bridge.watchScroll(listener);
            // Looked at with the window's next frame, which a page alone doesn't make.
            bar.host.postInvalidateOnAnimation();
        }
    }

    public static void onScroll(Object listener, float y) {
        Object web = Bridge.webOf(listener);
        PageScroll page = web == null ? null : SCROLLS.get(web);
        if (page != null) onScroll(listener, page.at(y));
    }

    private final Activity activity;
    private final View root;
    private final BottomLayer layer = new BottomLayer();
    private FrameLayout host;
    private ViewGroup pages;
    /** What Chrome shows its messages in. */
    private View messages;
    private final NativePage nativePage = new NativePage();
    private FloatingBar floating;
    private PageCopy copy;
    /** Whether the layer is in the window's stack. */
    private boolean joined;
    /** More than Chrome takes to move its address bar. */
    private static final long MOVE_MS = 1000;
    private final Runnable tellLater = () -> guarded(this::tell);
    private long movesSince;
    private boolean stopped, hidden, scrolledAway, roomless, tellQueued;
    /** Whether the page ends above the bar: see {@link #page}. */
    private boolean room;
    /** The address bar is at the bottom. */
    private boolean low;
    /** The bar's height as last told, without what the system has at the bottom. */
    private int height;

    private ImageView tabsView;
    private BarIcon tabsIcon;
    private String tabsSaid;
    private int state = -1;
    private Boolean dark;

    private WeakReference<Object> web = new WeakReference<>(null);
    private String address, site;
    private final PageFit fit = new PageFit();
    private final StillBottom still = new StillBottom();
    /** How far the bar has slid away from what it would cover for good. */
    private final Spring away = new Spring(420f, 0.9f, 0.002f);
    private long awayAt;

    private ChromeBar(Activity activity) {
        this.activity = activity;
        root = activity.getWindow().getDecorView();
        ViewTreeObserver.OnPreDrawListener frame = () -> {
            guarded(this::frame);
            return true;
        };
        root.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(frame);
                v.getViewTreeObserver().addOnPreDrawListener(frame);
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                v.getViewTreeObserver().removeOnPreDrawListener(frame);
            }
        });
        root.getViewTreeObserver().addOnPreDrawListener(frame);
    }

    /** Before each frame of the window. */
    private void frame() {
        if (stopped || floating == null && !putUp()) return;
        Object tab = Bridge.tab(activity);
        boolean typing = shows("omnibox_suggestions_container"), finding = shows("find_toolbar"),
                full = !statusBarShown();
        boolean covered = typing || finding || full || shows("tab_switcher_view_holder");
        if (covered != hidden) {
            hidden = covered;
            floating.setHidden(covered);
        }
        boolean scrolled = !covered && !addressBar();
        follow(scrolled);
        roomless = finding || full || keyboardShown();
        boolean secret = tab != null && Bridge.isIncognito(tab);
        page(tab, scrolled, secret, full);
        tell();
        Boolean nowDark = secret ? Boolean.TRUE : null;
        if (nowDark != dark) {
            dark = nowDark;
            floating.setDark(nowDark);
        }
        buttons(tab);
        nativePage.follow(nativePage() ? pages : null, layer.isShown() ? 0 : height);
        if (nativePage() && pages.isDirty()) copy.changed();
        if (wanted()) copy.run();
        else copy.forget();
        int color = nativePage.color() != 0 ? nativePage.color() : copy.color();
        if (color != pageColor && activity.hasWindowFocus()) {
            pageColor = color;
            floating.refresh();
        }
    }

    /**
     * Shrinks or hides the bar while the address bar is scrolled away. Chrome's compositor takes a finger on a
     * page over from the window, so the bar can't follow it there as it does over views.
     */
    private void follow(boolean gone) {
        if (gone == scrolledAway) return;
        scrolledAway = gone;
        floating.onScroll(gone ? 1 : -1);
    }

    // region What of a page would stay behind the bar

    /** Gives the page room for the bar if something of it can't be had otherwise, or takes the bar out of its way. */
    private void page(Object tab, boolean scrolled, boolean secret, boolean full) {
        Object open = tab == null || Bridge.isNativePage(tab) ? null : Bridge.web(tab);
        if (open != web.get()) {
            web = new WeakReference<>(open);
            address = site = null;
            anotherPage();
        }
        String now = open == null ? null : Bridge.address(tab);
        if (now != null && !now.equals(address)) {
            address = now;
            String host = Uri.parse(now).getHost();
            // A site keeps its bar from one page to the next, and what it does on all of them is known.
            if (host == null || !host.equals(site)) anotherPage();
            site = host;
        }
        PageScroll page = open == null ? null : SCROLLS.get(open);
        if (page != null && !hidden && !keyboardShown()) {
            fit.look(page, height / (density() * page.scale), layer.isShown(), !scrolled && whole(), SystemClock.uptimeMillis());
            if (fit.waits()) host.postInvalidateOnAnimation();
        }
        boolean exploring = exploring();
        room = low || exploring || open != null && fit.needsRoom() || othersBelow();
        leave(page != null && !hidden && !exploring && fit.barLeaves(scrolled, room, secret || !mayCopy()));
        if (open != null) SafeArea.set(open, room || full || stopped ? 0 : (int) Math.ceil(height / density()));
    }

    private void anotherPage() {
        fit.forget();
        still.forget();
    }

    private void leave(boolean leaves) {
        away.target = leaves ? 1f : 0f;
        long now = System.nanoTime();
        if (!away.isAtRest()) {
            away.step(awayAt == 0 ? 1f / 120f : Math.min((now - awayAt) / 1e9f, 1f / 30f));
            host.postInvalidateOnAnimation();
        }
        awayAt = away.isAtRest() ? 0 : now;
        liftMessages(leaves || hidden || layer.isShown() ? 0 : height);
        floating.setAway(away.value);
        floating.setEdgeAmount(1f - away.value);
    }

    /** Chrome's short messages stand at the bottom of the page: over the bar, where there is no room for it. */
    private void liftMessages(int px) {
        if (messages.getPaddingBottom() != px) messages.setPadding(0, 0, 0, px);
    }

    /** Whether the address bar is there, and where it is: at the bottom it needs its place above the bar. */
    private boolean addressBar() {
        View view = Res.find(root, "control_container");
        if (view == null || !view.isShown()) return false;
        view.getLocationInWindow(at);
        low = at[1] + view.getHeight() / 2 > root.getHeight() / 2;
        return true;
    }

    /** Whether the address bar is there in full: on its way the page has sizes in between. */
    private boolean whole() {
        View view = Res.find(root, "control_container");
        if (view == null) return false;
        view.getLocationInWindow(at);
        return at[1] >= 0;
    }

    /** The places in Chrome's stack over the bar's: a row of tab groups, a player, the address bar. */
    private static final int[] OTHERS = {0, 2, 3, 4, 6};

    private boolean othersBelow() {
        WeakReference<Object> known = STACKERS.get(activity);
        Object stacker = known == null ? null : known.get();
        if (stacker == null) return false;
        for (int type : OTHERS) if (Bridge.layerVisible(stacker, type)) return true;
        return false;
    }

    /** With TalkBack the bar stays where it is, so the page has to make room. */
    private boolean exploring() {
        AccessibilityManager a11y = activity.getSystemService(AccessibilityManager.class);
        return a11y != null && a11y.isEnabled() && a11y.isTouchExplorationEnabled();
    }

    private float density() {
        return activity.getResources().getDisplayMetrics().density;
    }

    private final int[] at = new int[2];
    /** Where a finger came down on the page, and how far that was scrolled. */
    private float downX, downY;
    private PageScroll downAt;

    /** A page that doesn't move with the finger can't be scrolled out from behind the bar. */
    private void touched(MotionEvent event) {
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = event.getX();
            downY = event.getY();
            downAt = SCROLLS.get(web.get());
        } else if (action == MotionEvent.ACTION_POINTER_DOWN) {
            downAt = null;
        } else if (action == MotionEvent.ACTION_UP && downAt != null && !scrolledAway) {
            float up = downY - event.getY();
            if (up < 6 * ViewConfiguration.get(activity).getScaledTouchSlop() || up < 2 * Math.abs(event.getX() - downX)) return;
            PageScroll before = downAt;
            Object page = web.get();
            root.postDelayed(() -> guarded(() -> {
                PageScroll after = SCROLLS.get(page);
                if (page == null || page != web.get() || after == null || after.y != before.y || scrolledAway || hidden) return;
                fit.pushed(after);
                host.postInvalidateOnAnimation();
            }), PUSHED_MS);
        }
    }

    private static final long PUSHED_MS = 400;

    @Override
    public void copied(int[] pixels, int width, Rect place) {
        PageScroll page = SCROLLS.get(web.get());
        if (page == null || hidden || layer.isShown() && !scrolledAway) return;
        int from = (host.getHeight() - floating.height() - place.top) / PageCopy.DOWNSCALE;
        if (still.look(pixels, width, from, page.y, SystemClock.uptimeMillis())) {
            fit.fixed();
            host.postInvalidateOnAnimation();
        }
    }

    // endregion

    /** False while Chrome has no page to put it over yet. */
    private boolean putUp() {
        View first = Res.find(root, "coordinator");
        if (!(first instanceof ViewGroup)) return false;
        ViewGroup window = (ViewGroup) first;
        View holder = Res.find(window, "compositor_view_holder"), above = Res.find(window, "bottom_container");
        if (!(holder instanceof ViewGroup) || above == null || above.getParent() != window) return false;
        pages = (ViewGroup) holder;
        messages = above;
        host = new FrameLayout(activity);
        host.setClipChildren(false);
        window.addView(host, window.indexOfChild(above),
                new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        FloatingBar bar = FloatingBar.attach(host, this);
        // It can fail right there, and has said so by now.
        if (stopped) return false;
        floating = bar;
        copy = new PageCopy(host, pages, this);
        floating.setBackdrop(copy);
        return true;
    }

    private void buttons(Object tab) {
        View view = Res.find(root, "tab_switcher_button");
        if (view != tabsView && view instanceof ImageView) {
            tabsView = (ImageView) view;
            tabsIcon = BarIcon.live(tabsView, false);
            tabsSaid = null;
            state = -1;
        }
        // The number in the icon changes without a word; what the button is called says it as well.
        CharSequence says = tabsView == null ? null : tabsView.getContentDescription();
        if (says != null && !says.toString().equals(tabsSaid)) {
            tabsSaid = says.toString();
            tabsIcon.changed();
        }
        boolean back = tab != null && Bridge.canGoBack(tab), forward = tab != null && Bridge.canGoForward(tab);
        int now = (back ? 1 : 0) + (forward ? 2 : 0);
        if (now == state) return;
        state = now;
        floating.setTabs(Buttons.of(back, forward, tabsIcon));
    }

    // region The room Chrome keeps for it, where a page needs it

    @Override
    public void onReserve(int px, boolean floats) {
        // 0 while it's hidden: the page keeps its size then.
        if (px > 0) height = Math.max(0, px - below());
        guarded(this::tell);
    }

    /** Tells Chrome how high the bar is, once that changed. Not in the middle of a frame. */
    private void tell() {
        if (chromeMoves()) return;
        boolean changed = layer.set(height, room && !stopped && !roomless);
        if (!changed && joined || tellQueued) return;
        tellQueued = true;
        root.post(() -> guarded(() -> {
            tellQueued = false;
            WeakReference<Object> known = STACKERS.get(activity);
            Object stacker = known == null ? null : known.get();
            if (stacker == null) return;
            if (!joined) Bridge.addLayer(stacker, layer);
            joined = true;
            Bridge.updateLayers(stacker, false);
        }));
    }

    /**
     * While Chrome moves its address bar down, a change of ours makes it miss the end of that, and the address
     * bar then no longer scrolls away. So the change waits, though not for ever.
     */
    private boolean chromeMoves() {
        WeakReference<Object> known = STACKERS.get(activity);
        Object stacker = known == null ? null : known.get();
        if (stacker == null || !Bridge.layersMove(stacker)) {
            movesSince = 0;
            return false;
        }
        long now = SystemClock.uptimeMillis();
        if (movesSince == 0) movesSince = now;
        if (now - movesSince > MOVE_MS) return false;
        root.removeCallbacks(tellLater);
        root.postDelayed(tellLater, 50);
        return true;
    }

    /** What the system has under the bar, for which Chrome has a layer of its own. */
    private int below() {
        WindowInsets insets = root.getRootWindowInsets();
        if (insets == null) return 0;
        Insets system = insets.getInsets(WindowInsets.Type.navigationBars());
        int[] at = new int[2];
        host.getLocationInWindow(at);
        return Math.max(0, at[1] + host.getHeight() - (root.getHeight() - system.bottom));
    }

    // endregion

    // region What shows through the glass

    @Override
    public boolean wanted() {
        if (stopped || hidden || floating == null || !host.isShown() || !floating.showsBackdrop()) return false;
        // Nothing of a private page is copied, or of one Android doesn't let anyone take a picture of.
        if (!mayCopy()) return false;
        Object tab = Bridge.tab(activity);
        return tab != null && !Bridge.isIncognito(tab);
    }

    private boolean mayCopy() {
        return (activity.getWindow().getAttributes().flags & WindowManager.LayoutParams.FLAG_SECURE) == 0 && floating.showsBackdrop();
    }

    @Override
    public boolean nativePage() {
        Object tab = Bridge.tab(activity);
        return tab != null && Bridge.isNativePage(tab);
    }

    @Override
    public int strip() {
        return floating.height() + Math.max(floating.spill(), floating.edgeBlur());
    }

    // endregion

    private boolean shows(String name) {
        View view = Res.find(root, name);
        return view != null && view.isShown();
    }

    private boolean statusBarShown() {
        WindowInsets insets = root.getRootWindowInsets();
        return insets == null || insets.isVisible(WindowInsets.Type.statusBars());
    }

    private boolean keyboardShown() {
        WindowInsets insets = root.getRootWindowInsets();
        return insets != null && insets.isVisible(WindowInsets.Type.ime());
    }

    // region Touches

    @Override
    public void onTab(BarTab tab) {
        guarded(() -> open(tab.id));
    }

    private void open(String id) {
        switch (id) {
            case Buttons.BACK:
                command("back_menu_id");
                break;
            case Buttons.FORWARD:
                command("forward_menu_id");
                break;
            case Buttons.NEW:
                Object tab = Bridge.tab(activity);
                command(tab != null && Bridge.isIncognito(tab) ? "new_incognito_tab_menu_id" : "new_tab_menu_id");
                break;
            case Buttons.TABS:
                click("tab_switcher_button");
                break;
            default:
                openMenu();
                break;
        }
    }

    private void command(String name) {
        int id = Res.id(activity, name, "id");
        if (id != 0) Bridge.command(activity, id);
    }

    /** Its button listens to touches rather than clicks, except to those of accessibility services. */
    private void openMenu() {
        View view = Res.find(root, "menu_button");
        if (view != null) view.performAccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, null);
    }

    private void click(String name) {
        View view = Res.find(root, name);
        if (view != null) view.performClick();
    }

    @Override
    public boolean onHold(BarTab tab) {
        boolean[] did = new boolean[1];
        guarded(() -> {
            if (tab.id.equals(Buttons.MENU)) {
                did[0] = true;
                PatchesMenu.open(activity, ChromeApp.MENU, floating.view());
            } else if (tab.id.equals(Buttons.TABS)) {
                View view = Res.find(root, "tab_switcher_button");
                did[0] = view != null && view.performLongClick();
            }
        });
        return did[0];
    }

    // endregion

    /** The bar failed and is gone: Chrome gets its room back. */
    @Override
    public void onStopped() {
        stopped = true;
        if (copy != null) copy.forget();
        nativePage.letGo();
        if (messages != null) liftMessages(0);
        if (web.get() != null) SafeArea.set(web.get(), 0);
        if (host != null && host.getParent() instanceof ViewGroup) ((ViewGroup) host.getParent()).removeView(host);
        guarded(this::tell);
    }

    private void guarded(Runnable work) {
        try {
            work.run();
        } catch (Throwable t) {
            Log.e(ChromeHooks.TAG, "Navigation bar failed", t);
            if (stopped) return;
            stopped = true;
            root.post(() -> {
                try {
                    if (floating != null) floating.detach();
                    onStopped();
                } catch (Throwable again) {
                    Log.e(ChromeHooks.TAG, "Navigation bar could not leave", again);
                }
            });
        }
    }
}
