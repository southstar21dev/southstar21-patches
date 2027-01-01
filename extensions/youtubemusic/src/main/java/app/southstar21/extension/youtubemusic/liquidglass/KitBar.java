package app.southstar21.extension.youtubemusic.liquidglass;

import android.content.Context;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarIcon;
import app.southstar21.extension.shared.bar.BarKit;
import app.southstar21.extension.shared.bar.BarLook;
import app.southstar21.extension.shared.bar.BarMenu;
import app.southstar21.extension.shared.bar.BarTab;
import app.southstar21.extension.shared.bar.FloatingBar;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * The solid and the Expressive navigation bars: the shared kit's, over YouTube Music's tab bar, which
 * keeps its room and is as high as they are, out of sight. A tap here is one on its tab, and what it marks
 * as open is open here.
 */
final class KitBar implements FloatingBar.Listener {
    /** Between the docked bar's side, which is the screen's, and what stands next to its tabs. */
    private static final int DOCKED_SIDE_DP = 12;

    /** The kit's bar stopped working: the glass one is back until YouTube Music restarts. */
    private static boolean failed;

    /** The look of the solid or Expressive bar if one of them is the style, else null. */
    static BarLook look() {
        Context context = Settings.context();
        if (failed || context == null || Settings.preferences() == null || !LiquidGlassNavBarPatch.isIncluded()) return null;
        try {
            GlassGarage.init(context);
            // YouTube Music is always dark.
            return BarMenu.style() == BarMenu.GLASS ? null : BarLook.now(context, true);
        } catch (Throwable t) {
            fail(t);
            return null;
        }
    }

    static void fail(Throwable t) {
        failed = true;
        Log.e(LiquidGlassNavBarPatch.TAG, "Back to the glass bar", t);
    }

    private final ViewGroup bar;
    private final StripTabs tabs;
    private final float density;
    private final FrameLayout host;
    private final FloatingBar floating;

    private final List<View> shown = new ArrayList<>();
    private final List<ImageView> icons = new ArrayList<>();
    private final List<BarIcon> live = new ArrayList<>();
    private final List<String> words = new ArrayList<>();
    private View selected;

    /** Over {@code bar}, YouTube Music's, among its own siblings. */
    KitBar(ViewGroup bar, StripTabs tabs, float density) {
        this.bar = bar;
        this.tabs = tabs;
        this.density = density;
        ViewGroup parent = (ViewGroup) bar.getParent();
        host = new FrameLayout(bar.getContext());
        host.setClipChildren(false);
        ViewGroup.LayoutParams fill = parent instanceof FrameLayout
                ? new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP)
                : new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        // Above the player's page and the blur, below the song bar.
        host.setElevation(0.15f);
        parent.addView(host, fill);
        try {
            floating = FloatingBar.attach(host, this);
            // What it does is ours to say: the blur along the bottom is the glass bar's own, and it never shrinks.
            floating.setEdgeBlur(false);
            floating.setFollowsFinger(false);
            floating.setShrink(0f);
            floating.setDark(true);
        } catch (Throwable t) {
            parent.removeView(host);
            throw t;
        }
        read(bar, false);
    }

    void detach() {
        floating.detach();
        if (host.getParent() instanceof ViewGroup) ((ViewGroup) host.getParent()).removeView(host);
        read(bar, true);
    }

    /** YouTube Music's own bar, read out or not: it's still there, out of sight (see LiquidGlassController). */
    private static void read(ViewGroup bar, boolean read) {
        for (int i = 0; i < bar.getChildCount(); i++) {
            View strip = bar.getChildAt(i);
            int reads = read ? View.IMPORTANT_FOR_ACCESSIBILITY_AUTO : View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;
            if (strip.getImportantForAccessibility() != reads) strip.setImportantForAccessibility(reads);
        }
    }

    /**
     * Before each frame.
     *
     * @param open the tab that is open, or null while that can't be told
     * @param room what the docked player and its gap take on the right, px
     */
    void update(View open, int room, boolean docked) {
        if (host.getVisibility() != bar.getVisibility()) host.setVisibility(bar.getVisibility());
        if (host.getTranslationY() != bar.getTranslationY()) host.setTranslationY(bar.getTranslationY());
        if (host.getAlpha() != bar.getAlpha()) host.setAlpha(bar.getAlpha());
        if (bar.getVisibility() != View.VISIBLE) return;
        // TabLayout can put a new strip in.
        read(bar, false);
        readTabs();
        if (open != selected && open != null) {
            selected = open;
            int index = shown.indexOf(open);
            if (index >= 0) floating.select(id(index));
        }
        floating.setRoom(room);
        boolean fit = Settings.barFit();
        if (fit != fitted) {
            fitted = fit;
            floating.setFit(fit);
            tabsVersion++;
        }
        cutOut(docked);
    }

    /** The bar is only as wide as its tabs need. */
    private boolean fitted;
    private int side, sideRoom, sideWidth, sideTabs = -1;
    private BarLook sideLook;
    /** Goes up with every change of the tabs. */
    private int tabsVersion;

    /** From each side of the row to the bar with the docked player in it, px: its place at rest. */
    int side(int room, boolean docked) {
        if (docked) return Math.round(DOCKED_SIDE_DP * density);
        int width = floating.view().getWidth();
        BarLook look = NavbarStyle.flat();
        if (room != sideRoom || width != sideWidth || look != sideLook || tabsVersion != sideTabs) {
            sideRoom = room;
            sideWidth = width;
            sideLook = look;
            sideTabs = tabsVersion;
            side = floating.margin(room);
        }
        return side;
    }

    private final int[] location = new int[2];
    private final RectF cover = new RectF();

    /** The docked bar lies over the player's page: open where its album art is. */
    private void cutOut(boolean docked) {
        if (!docked || !Dock.capsuleShown) {
            floating.setHole(0f, 0f, 0f);
            return;
        }
        cover.set(Dock.cover);
        host.getLocationOnScreen(location);
        cover.offset(-location[0], -location[1]);
        // The ring's wave swings a little past it.
        floating.setHole(cover.centerX(), cover.centerY(),
                Math.max(cover.width(), cover.height()) / 2f + density);
    }

    /** Hands over the tabs as YouTube Music has them now, if anything about them changed. */
    private void readTabs() {
        List<View> now = tabs.views();
        boolean same = now.size() == shown.size();
        for (int i = 0; same && i < now.size(); i++) {
            View tab = now.get(i);
            same = tab == shown.get(i) && icon(tab, icons.get(i)) == icons.get(i) && TextUtils.equals(name(tab), words.get(i));
        }
        if (same) return;
        List<ImageView> before = new ArrayList<>(icons);
        List<BarIcon> beforeLive = new ArrayList<>(live);
        shown.clear();
        icons.clear();
        live.clear();
        words.clear();
        selected = null;
        List<BarTab> made = new ArrayList<>();
        for (int i = 0; i < now.size(); i++) {
            View tab = now.get(i);
            ImageView icon = icon(tab, null);
            int known = icon == null ? -1 : before.indexOf(icon);
            BarIcon drawn = icon == null ? null : known >= 0 ? beforeLive.get(known) : BarIcon.live(icon, false);
            String name = name(tab).toString();
            shown.add(tab);
            icons.add(icon);
            live.add(drawn);
            words.add(name);
            if (tab.getVisibility() == View.GONE) continue;
            CharSequence spoken = tab.getContentDescription();
            made.add(new BarTab(id(i), name, drawn).spoken(TextUtils.isEmpty(spoken) ? name : spoken));
        }
        if (made.size() >= 2) floating.setTabs(made);
        tabsVersion++;
    }

    private static String id(int index) {
        return "t" + index;
    }

    /** {@code known} while it's still in the tab: finding it walks the tab's views. */
    private static ImageView icon(View tab, ImageView known) {
        if (known != null) {
            for (View v = known; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null) {
                if (v == tab) return known;
            }
        }
        return LensLayout.iconOf(tab);
    }

    /** Its name as it shows, or "" for a tab of only an icon. Not copied: this is asked before each frame. */
    private static CharSequence name(View view) {
        if (view instanceof TextView) {
            return view.getVisibility() == View.VISIBLE ? ((TextView) view).getText() : "";
        }
        if (!(view instanceof ViewGroup)) return "";
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            CharSequence name = name(group.getChildAt(i));
            if (name.length() > 0) return name;
        }
        return "";
    }

    private View tab(BarTab tab) {
        int index = Integer.parseInt(tab.id.substring(1));
        return index < shown.size() ? shown.get(index) : null;
    }

    @Override
    public void onTab(BarTab tab) {
        View own = tab(tab);
        if (own != null) own.performClick();
    }

    @Override
    public boolean onHold(BarTab tab) {
        View own = tab(tab);
        return own != null && own.isLongClickable() && own.performLongClick();
    }

    @Override
    public void onStopped() {
        fail(null);
        // After this frame: the bar is being taken apart right now.
        bar.post(LiquidGlassNavBarPatch::styleChanged);
    }
}
