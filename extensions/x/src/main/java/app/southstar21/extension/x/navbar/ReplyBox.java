package app.southstar21.extension.x.navbar;

import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.WindowInsets;

import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.bar.BooleanSetting;
import app.southstar21.extension.shared.bar.FloatingBar;
import app.southstar21.extension.x.Safe;
import kotlin.jvm.functions.Function1;

/**
 * X's box for a reply on an open post, which gets smaller together with our bar below it. It's still X's box: only
 * the layer it is drawn in is smaller and further down, and Compose hands out touches by that layer too.
 */
final class ReplyBox {
    static final BooleanSetting SHRINKS = new BooleanSetting("x_shrink_reply_box",
            "Shrink the reply box", "The box for a reply on an open post gets smaller together with the bar.",
            false, false)
            .help("It gets as small as the bar does. While you type, with a text or a picture in it, and with TalkBack on, it stays whole.")
            .preview(ReplyDemo::new);

    static {
        SHRINKS.shownWhen(BarSettings.SHRINK_ON_SCROLL).appliesWhen(BarSettings::getsSmaller);
    }

    /** How long the box takes back to whole when a finger goes into it while it's small. */
    private static final float GROW_MS = 160;
    private static final long MOST_MS = 32;

    /** How the boxes are drawn: their size, 1 whole, and how much lower the bar's top is than that of a whole bar. */
    static final class Size {
        final float scale, down;

        Size(float scale, float down) {
            this.scale = scale;
            this.down = down;
        }

        boolean same(Size other) {
            return other != null && scale == other.scale && down == other.down;
        }
    }

    /** A Compose state: whether the boxes get smaller at all. Read as X composes them, so they're composed again for it. */
    private static Object wanted;
    /** Another, with the {@link Size} now, or null for whole. Read as they're drawn. */
    private static Object size;
    /** The box X is composing: what's in it is read right after. */
    private static ReplyBox composing;
    private static boolean on;

    /** How much of the bar's shrinking the box takes on, 0 to 1. Below 0 while the bar is whole. */
    private static float share = -1f;
    private static long last;

    /** One more Compose state: the height of this box in px, 0 before it's laid out. */
    private final Object height = Bridge.newState(0);
    private boolean filled;

    private ReplyBox() {
    }

    static void start() {
        size = Bridge.newState(null);
        wanted = Bridge.newState(false);
        readSettings();
    }

    static void readSettings() {
        if (wanted == null) return;
        on = SHRINKS.get() && BarSettings.getsSmaller();
        if (on != Boolean.TRUE.equals(Bridge.readState(wanted))) Bridge.writeState(wanted, on);
        if (!on) whole();
    }

    // region What X composes

    /** @param here whether there's a bar of ours the box can follow */
    static Object composes(boolean here, Object modifier) {
        composing = null;
        if (!here || wanted == null || !Boolean.TRUE.equals(Bridge.readState(wanted))) return modifier;
        ReplyBox box = new ReplyBox();
        composing = box;
        return Bridge.onSized(Bridge.ownLayer(modifier, box.layer), Bridge.sizeListener(box.sized));
    }

    static void has(Object content) {
        ReplyBox box = composing;
        composing = null;
        if (box != null) box.filled = Bridge.replyFilled(content);
    }

    private final Function1<Object, Object> sized = px -> {
        try {
            if (!px.equals(Bridge.readState(height))) Bridge.writeState(height, px);
        } catch (Throwable t) {
            NavBar.stopped("Measuring the reply box", t);
        }
        return Safe.nothing();
    };

    /** Runs as Compose draws. The layer gets smaller around its middle. */
    private final Function1<Object, Object> layer = layer -> {
        try {
            Size now = filled ? null : (Size) Bridge.readState(size);
            if (now != null) {
                Bridge.layer(layer, now.scale, 1f);
                Bridge.lower(layer, lowered(now, (Integer) Bridge.readState(height)));
            }
        } catch (Throwable t) {
            NavBar.stopped("Drawing the reply box", t);
        }
        return Safe.nothing();
    };

    /** How far down a box {@code height} px high goes, for its lower end to keep its distance from the bar's top. */
    static float lowered(Size now, int height) {
        return height * (1f - now.scale) / 2f + now.down;
    }

    // endregion
    // region The bar

    static void whole() {
        share = -1f;
        if (size != null && Bridge.readState(size) != null) Bridge.writeState(size, null);
    }

    /** Before a frame of the window the bar is in. */
    static void follow(BarPlace place, FloatingBar bar) {
        if (!on) return;
        float scale = bar.size();
        if (scale >= 1f) {
            whole();
            return;
        }
        long now = SystemClock.uptimeMillis();
        float goal = inUse(place) ? 0f : 1f;
        // While the bar rests small there are no frames: the first one after that isn't a long one.
        share = step(share, goal, Math.min(MOST_MS, now - last));
        last = now;
        if (share != goal) place.postInvalidateOnAnimation();
        Size next = share == 0f ? null : size(scale, share, bar.wholeHeight());
        Size told = (Size) Bridge.readState(size);
        if (next == null ? told != null : !next.same(told)) Bridge.writeState(size, next);
    }

    /** The first time the bar shrinks there's nothing to go on from: right to {@code goal}. */
    static float step(float share, float goal, long ms) {
        if (share < 0f) return goal;
        float most = ms / GROW_MS;
        return goal > share ? Math.min(goal, share + most) : Math.max(goal, share - most);
    }

    static Size size(float bar, float share, float barHeight) {
        float scale = 1f - (1f - bar) * share;
        return new Size(scale, barHeight * (1f - scale));
    }

    /** The user is typing, or TalkBack finds things by where they are. */
    private static boolean inUse(View place) {
        if (XApp.staysWhole(place.getContext())) return true;
        // Compose answers for the text field in it that has the focus, with or without a keyboard on the screen.
        View focus = place.getRootView().findFocus();
        if (focus != null && focus.onCheckIsTextEditor()) return true;
        WindowInsets insets = place.getRootWindowInsets();
        return insets != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && insets.isVisible(WindowInsets.Type.ime());
    }

    // endregion
}
