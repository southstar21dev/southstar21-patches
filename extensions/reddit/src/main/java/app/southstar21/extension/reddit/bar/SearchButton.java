package app.southstar21.extension.reddit.bar;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import app.southstar21.extension.reddit.RedditHooks;
import app.southstar21.extension.reddit.Res;
import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.BarSide;
import app.southstar21.extension.shared.bar.BooleanSetting;
import app.southstar21.extension.shared.bar.FloatingBar;
import app.southstar21.extension.shared.settings.Tr;
import kotlin.jvm.functions.Function0;

/**
 * Search as a round button beside the bar. The bar draws it; what a tap runs is the very function behind the search
 * icon at the top of Reddit's Home.
 */
@SuppressWarnings("unused")
public final class SearchButton {
    static final BooleanSetting ON = new BooleanSetting("reddit_search_button",
            "Search on its own", "Search gets a round button of its own beside the bar.", false, false)
            .help("It opens Reddit's search, like the search icon at the top of Home. The docked bar and one with too little room have no button beside them.")
            .preview(SearchDemo::new)
            .appliesWhen(BarSettings::floats);

    /** Home takes this long at most to be there. A search that opens later than that surprises. */
    private static final long LONGEST_WAIT_MS = 3000;

    private static BarSide shown;
    /** When a tap went to Home for its search, or 0. */
    private static long waitsSince;

    private final FloatingBar bar;
    private final FrameLayout host;
    private final RectF at = new RectF();
    private boolean asked;
    /** Takes the taps on what the bar draws, and speaks for it. */
    private View touch;

    SearchButton(FloatingBar bar, FrameLayout host) {
        this.bar = bar;
        this.host = host;
    }

    /** Returns true once the patch has found Reddit's own search. */
    public static boolean isIncluded() {
        return false;
    }

    /** Home has made what its search icon runs. */
    public static void made(Object function) {
        if (!(function instanceof Function0)) return;
        BarHooks.tabs.search = (Function0<?>) function;
        if (waitsSince == 0) return;
        boolean late = SystemClock.uptimeMillis() - waitsSince > LONGEST_WAIT_MS;
        waitsSince = 0;
        // Compose is still building Home.
        if (!late) new Handler(Looper.getMainLooper()).post(SearchButton::open);
    }

    /** What the bar shows for it, or null without the icon. */
    static BarSide side(Context context) {
        if (shown == null) {
            Drawable plain = Res.drawable(context, "icon_search_24");
            if (plain != null) shown = new BarSide(BarIcon.of(plain, null));
        }
        return shown;
    }

    /** Each frame: the button as it's set, and the taps on it where it is. */
    void follow() {
        boolean on = isIncluded() && ON.get() && BarHooks.tabs.canSearch();
        if (on != asked) {
            asked = on;
            bar.setSide(on ? side(host.getContext()) : null);
        }
        boolean there = on && bar.side(at);
        if (touch == null) {
            if (!there) return;
            touch = touch(host.getContext());
        }
        int visibility = there ? View.VISIBLE : View.GONE;
        if (touch.getVisibility() != visibility) touch.setVisibility(visibility);
        if (!there) return;
        int width = Math.round(at.width()), height = Math.round(at.height());
        ViewGroup.LayoutParams size = touch.getLayoutParams();
        if (size.width != width || size.height != height) {
            size.width = width;
            size.height = height;
            touch.requestLayout();
        }
        float x = at.left - touch.getLeft(), y = at.top - touch.getTop();
        if (touch.getTranslationX() != x) touch.setTranslationX(x);
        if (touch.getTranslationY() != y) touch.setTranslationY(y);
    }

    void remove() {
        if (touch != null) host.removeView(touch);
    }

    @SuppressLint("RtlHardcoded")
    private View touch(Context context) {
        View view = new View(context);
        view.setContentDescription(Tr.t("Search"));
        view.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override
            public void onInitializeAccessibilityNodeInfo(View of, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(of, info);
                info.setClassName("android.widget.Button");
            }
        });
        view.setOnClickListener(v -> open());
        host.addView(view, new FrameLayout.LayoutParams(0, 0, android.view.Gravity.TOP | android.view.Gravity.LEFT));
        return view;
    }

    private static void open() {
        Function0<?> search = BarHooks.tabs.search;
        try {
            if (search != null) {
                search.invoke();
                return;
            }
            // A link opened a page of its own, without Home behind it yet.
            Tabs.Tab home = BarHooks.tabs.find(Tabs.HOME);
            if (home == null || home.click == null) return;
            waitsSince = SystemClock.uptimeMillis();
            home.click.invoke();
        } catch (Throwable t) {
            Log.e(RedditHooks.TAG, "Search can't be opened", t);
        }
    }
}
