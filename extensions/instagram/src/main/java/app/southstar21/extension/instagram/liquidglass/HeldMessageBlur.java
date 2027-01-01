package app.southstar21.extension.instagram.liquidglass;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.graphics.RenderEffect;
import android.graphics.RenderNode;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

import app.southstar21.extension.instagram.Health;
import app.southstar21.extension.instagram.IgIds;
import app.southstar21.extension.shared.liquidglass.Siblings;

/**
 * Holding a message in a chat blurs the rest of the chat behind it, like on iOS.
 * <p>
 * Instagram shows the reactions and the actions of a held message as a screen of their own, in a
 * frame over the chat. While it's there this is that frame's background: the chat again, blurred
 * and a little darker, and on it the held message as it is. Instagram's own views get no effects;
 * only the held message's row is hidden underneath, or its blurred self would show around it.
 */
@SuppressLint("NewApi")
final class HeldMessageBlur extends Drawable implements View.OnAttachStateChangeListener, ViewTreeObserver.OnPreDrawListener {
    private static final Health.Feature HELD = Health.feature("Liquid Glass", "Blur behind a held message");
    static final float BLUR_DP = 16;
    private static final long FADE_MS = 180;
    /** How much darker the chat gets, out of 255: less on a light one, whose text would turn to mud. */
    static final int DIM_DARK = 0x4D, DIM_LIGHT = 0x1A;

    private static HeldMessageBlur current;
    /** Times it went wrong since Instagram started: it stays off after a few. */
    private static int errors;
    private static final int MAX_ERRORS = 2;

    /** Instagram made the screen with a held message's actions; {@code actions} is its view. Never throws. */
    static void shown(Object screen, View actions) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || actions == null || errors >= MAX_ERRORS) return;
        try {
            Rect held = heldRect(screen);
            if (held == null) return;
            // Its place and size come with the first layout.
            actions.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
                @Override
                public boolean onPreDraw() {
                    actions.getViewTreeObserver().removeOnPreDrawListener(this);
                    try {
                        begin(actions, held);
                    } catch (Throwable t) {
                        failed(t);
                    }
                    return true;
                }
            });
        } catch (Throwable t) {
            failed(t);
        }
    }

    private static void failed(Throwable t) {
        errors++;
        Health.report(HELD, t);
        if (current == null) return;
        try {
            current.clear();
        } catch (Throwable ignored) {
            // The first one is reported.
        }
    }

    private static void begin(View actions, Rect held) {
        if (!actions.isAttachedToWindow() || !(actions.getParent() instanceof ViewGroup)) return;
        ViewGroup frame = (ViewGroup) actions.getParent();
        if (!(frame.getParent() instanceof ViewGroup) || !frame.isHardwareAccelerated()) return;
        if (current != null) current.clear();
        ViewGroup page = (ViewGroup) frame.getParent();
        View list = find(page, "message_list");
        View row = list instanceof ViewGroup ? rowAt((ViewGroup) list, held) : null;
        // Instagram's newer chats have their messages in one Compose view: that one, cut to the message.
        if (row == null) list = find(page, "direct_thread_lazy_column_host");
        if (list == null || !under(list, page, frame)) return;
        // The message has to be where its row or the list is: anything else isn't the layout this knows.
        int[] at = new int[2];
        View of = row != null ? row : list;
        of.getLocationOnScreen(at);
        if (shared(at[0], at[1], at[0] + of.getWidth(), at[1] + of.getHeight(),
                held.left, held.top, held.right, held.bottom) == 0) return;
        current = new HeldMessageBlur(actions, frame, page, list, row, held);
        current.start();
    }

    /** Whether {@code list} is in a part of {@code page} that is drawn before {@code frame}. */
    private static boolean under(View list, ViewGroup page, ViewGroup frame) {
        View part = list;
        while (part != null && part.getParent() != page) {
            part = part.getParent() instanceof View ? (View) part.getParent() : null;
        }
        return part != null && part != frame && page.indexOfChild(part) < page.indexOfChild(frame);
    }

    /** The shown view named {@code name} on the page that {@code page} is a part of, or null. */
    private static View find(View page, String name) {
        int id = page.getResources().getIdentifier(name, "id", IgIds.packageOf(page.getResources()));
        if (id == 0) id = page.getResources().getIdentifier(name, "id", page.getContext().getPackageName());
        if (id == 0) return null;
        View found = page.findViewById(id);
        return found != null && found.isShown() ? found : null;
    }

    /** The row of {@code list} with most of {@code held} (on screen) in it, or null. */
    private static View rowAt(ViewGroup list, Rect held) {
        View best = null;
        long most = 0;
        int[] at = new int[2];
        for (int i = 0; i < list.getChildCount(); i++) {
            View child = list.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.getLocationOnScreen(at);
            long shared = shared(at[0], at[1], at[0] + child.getWidth(), at[1] + child.getHeight(),
                    held.left, held.top, held.right, held.bottom);
            if (shared > most) {
                most = shared;
                best = child;
            }
        }
        return best;
    }

    /** The area two rectangles have in common. */
    static long shared(int l, int t, int r, int b, int l2, int t2, int r2, int b2) {
        long w = Math.min(r, r2) - Math.max(l, l2), h = Math.min(b, b2) - Math.max(t, t2);
        return w <= 0 || h <= 0 ? 0 : w * h;
    }

    /** How far a fade that began at {@code from} is on its way to {@code to} after {@code ms}. */
    static float faded(float from, float to, long ms) {
        float t = Math.max(0f, Math.min(1f, ms / (float) FADE_MS));
        return from + (to - from) * (1f - (1f - t) * (1f - t));
    }

    /** Where the held message is on screen: the one rectangle in what the screen was made with. */
    @SuppressWarnings("deprecation")
    private static Rect heldRect(Object screen) throws ReflectiveOperationException {
        Object arguments = screen == null ? null : screen.getClass().getMethod("getArguments").invoke(screen);
        if (!(arguments instanceof Bundle)) return null;
        Object model = ((Bundle) arguments).get("MESSAGE_ACTIONS_VIEW_MODEL_KEY");
        if (model == null) return null;
        for (Field field : model.getClass().getDeclaredFields()) {
            if (field.getType() != Rect.class || Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            Rect rect = (Rect) field.get(model);
            if (rect != null && rect.width() > 0 && rect.height() > 0) return new Rect(rect);
        }
        return null;
    }

    private final View actions, list, row;
    private final ViewGroup frame, page;
    /** The held message in {@link #list}'s own coordinates, for a list without rows. */
    private final Rect held;
    private final Drawable before;
    private float rowAlpha = 1f;
    private final boolean dark;
    private final RenderNode chat = new RenderNode("HeldMessageChat"), message = new RenderNode("HeldMessage");
    private final RenderLoop.Recording loop = new RenderLoop.Recording("held message"); // i18n: skip
    private final int[] at = new int[2], origin = new int[2];
    private int drawnX, drawnY;
    /** {@link Siblings#surfaceChanges} at the last recording: a new video would be in it. */
    private int drawnSurfaces;
    private float from, to;
    private long since;
    private boolean cleared;

    private HeldMessageBlur(View actions, ViewGroup frame, ViewGroup page, View list, View row, Rect onScreen) {
        this.actions = actions;
        this.frame = frame;
        this.page = page;
        this.list = list;
        this.row = row;
        list.getLocationOnScreen(at);
        held = new Rect(onScreen);
        held.offset(-at[0], -at[1]);
        before = frame.getBackground();
        dark = (frame.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
        float blur = BLUR_DP * frame.getResources().getDisplayMetrics().density;
        chat.setRenderEffect(RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP));
        loop.nodes(chat, message);
    }

    private void start() {
        if (row != null) {
            rowAlpha = row.getTransitionAlpha();
            row.setTransitionAlpha(0f);
        }
        frame.setBackground(this);
        actions.addOnAttachStateChangeListener(this);
        frame.addOnAttachStateChangeListener(this);
        frame.getViewTreeObserver().addOnPreDrawListener(this);
        fade(1f);
    }

    private void fade(float target) {
        from = now();
        to = target;
        since = ValueAnimator.areAnimatorsEnabled() ? SystemClock.uptimeMillis() : 0;
        frame.invalidate();
    }

    private float now() {
        return faded(from, to, SystemClock.uptimeMillis() - since);
    }

    @Override
    public void onViewAttachedToWindow(View v) {
    }

    @Override
    public void onViewDetachedFromWindow(View v) {
        // The actions went: out it fades. With the whole chat gone there's nothing to fade on.
        if (v == actions && frame.isAttachedToWindow()) fade(0f);
        else clear();
    }

    @Override
    public boolean onPreDraw() {
        try {
            if (cleared) return true;
            View of = row != null ? row : list;
            if (to == 0f && now() <= 0.004f || !of.isAttachedToWindow() || frame.getBackground() != this) {
                clear();
                return true;
            }
            // Instagram may move the chat up to make room for its menu: the message goes with it.
            of.getLocationInWindow(at);
            if (at[0] != drawnX || at[1] != drawnY || now() != to
                    || Siblings.surfaceChanges(frame) != drawnSurfaces) frame.invalidate();
        } catch (Throwable t) {
            failed(t);
        }
        return true;
    }

    /** Everything as Instagram has it. */
    private void clear() {
        if (cleared) return;
        cleared = true;
        if (current == this) current = null;
        actions.removeOnAttachStateChangeListener(this);
        frame.removeOnAttachStateChangeListener(this);
        frame.getViewTreeObserver().removeOnPreDrawListener(this);
        if (row != null && row.getTransitionAlpha() == 0f) row.setTransitionAlpha(rowAlpha);
        if (frame.getBackground() == this) frame.setBackground(before);
        chat.discardDisplayList();
        message.discardDisplayList();
        loop.clear();
        loop.dropHost(frame);
    }

    @Override
    public void draw(Canvas canvas) {
        if (cleared) return;
        if (before != null) {
            before.setBounds(getBounds());
            before.draw(canvas);
        }
        int w = frame.getWidth(), h = frame.getHeight();
        if (w <= 0 || h <= 0 || !canvas.isHardwareAccelerated()) return;
        try {
            frame.getLocationInWindow(origin);
            loop.begin();
            try {
                recordChat(w, h);
                recordMessage(w, h);
            } finally {
                loop.end();
            }
            if (!loop.drawIn(frame)) {
                giveUp();
                return;
            }
        } catch (Throwable t) {
            errors++;
            Health.report(HELD, t);
            giveUp();
            return;
        }
        chat.setAlpha(now());
        canvas.drawRenderNode(chat);
        canvas.drawRenderNode(message);
    }

    /** Everything goes back, once this frame is drawn: a view can't change its background while drawing it. */
    private void giveUp() {
        frame.post(this::clear);
    }

    /** All of the page under the frame. */
    private void recordChat(int w, int h) {
        chat.setPosition(0, 0, w, h);
        RecordingCanvas rc = chat.beginRecording(w, h);
        try {
            rc.drawColor(dark ? Color.BLACK : Color.WHITE);
            rc.translate(-frame.getLeft() - frame.getTranslationX(), -frame.getTop() - frame.getTranslationY());
            Drawable behind = page.getBackground();
            if (behind != null) behind.draw(rc);
            for (int i = 0, end = page.indexOfChild(frame); i < end; i++) {
                View child = page.getChildAt(i);
                if (child.getVisibility() != View.VISIBLE || child.getAlpha() == 0f) continue;
                RenderLoop.recorded(child);
                // Without its videos' own views, which would move their surfaces (see Siblings).
                Siblings.draw(rc, child, true);
            }
            rc.drawColor(Color.argb(dark ? DIM_DARK : DIM_LIGHT, 0, 0, 0));
        } finally {
            chat.endRecording();
        }
    }

    /** The held message where it is on the page, and no further than its list reaches. */
    private void recordMessage(int w, int h) {
        message.setPosition(0, 0, w, h);
        RecordingCanvas rc = message.beginRecording(w, h);
        try {
            list.getLocationInWindow(at);
            int x = at[0] - origin[0], y = at[1] - origin[1];
            rc.clipRect(x, y, x + list.getWidth(), y + list.getHeight());
            View of = row != null ? row : list;
            of.getLocationInWindow(at);
            drawnX = at[0];
            drawnY = at[1];
            drawnSurfaces = Siblings.surfaceChanges(frame);
            rc.translate(at[0] - origin[0], at[1] - origin[1]);
            if (row == null) rc.clipRect(held);
            RenderLoop.recorded(of);
            // A video in it would be moved by every recording it is in (see Siblings).
            Siblings.drawHere(rc, of, false);
        } finally {
            message.endRecording();
        }
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(ColorFilter filter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
