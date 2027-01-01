package app.southstar21.extension.youtubemusic.player;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.youtubemusic.compat.Compatibility;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: a dark ground behind each button under the song, so its white icon and words read
 * over any album's color. YouTube Music draws the buttons itself (Litho) and leaves the views they're
 * in without a background, which is where the ground goes. It reuses those views as the row scrolls,
 * so they're looked at before each frame: a handful of views.
 */
final class ButtonGround {
    /** Black lets a little of the player through; the gray is a color of its own. */
    private static final int[] COLORS = {0, 0xD9000000, 0xF22C2C2E};
    /** Morphe Patches puts glass behind the same buttons: that one shows, then. */
    private static final String MORPHE_KEY = "morphe_music_glass_action_buttons";
    private static final long LOOK_MS = 2000;

    private static final List<View> buttons = new ArrayList<>(), grounded = new ArrayList<>();
    private static WeakReference<View> of = new WeakReference<>(null);
    private static long nextLook;
    private static boolean morphe;

    private ButtonGround() {
    }

    static boolean morpheOn() {
        return Compatibility.morpheOn(MORPHE_KEY);
    }

    private static int color() {
        int choice = Settings.buttonGround();
        return choice >= 0 && choice < COLORS.length ? COLORS[choice] : 0;
    }

    /** Before each frame is drawn, with the player open or not. */
    static void apply(View bar, boolean open) {
        int color = color();
        if (color == 0 && grounded.isEmpty()) return;
        if (of.get() != bar) {
            // Another screen than before: the old one's buttons are gone with it.
            of = new WeakReference<>(bar);
            grounded.clear();
        }
        long now = SystemClock.uptimeMillis();
        if (now >= nextLook) {
            nextLook = now + LOOK_MS;
            morphe = morpheOn();
        }
        buttons.clear();
        if (color != 0 && !morphe && bar instanceof ViewGroup) {
            if (!open) return;
            find((ViewGroup) bar, 0);
        }
        for (int i = grounded.size() - 1; i >= 0; i--) {
            View view = grounded.get(i);
            if (buttons.contains(view)) continue;
            grounded.remove(i);
            if (view.getBackground() instanceof Ground) view.setBackground(((Ground) view.getBackground()).own);
        }
        for (View view : buttons) {
            Drawable background = view.getBackground();
            if (background instanceof Ground) ((Ground) background).color(color);
            else view.setBackground(new Ground(background, color));
            if (!grounded.contains(view)) grounded.add(view);
        }
        buttons.clear();
    }

    /** The buttons: component hosts inside others, 30 to 48dp tall and at least about as wide. */
    private static void find(ViewGroup group, int depth) {
        if (depth > 8) return;
        for (int i = 0; i < group.getChildCount(); i++) {
            View child = group.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE || !(child instanceof ViewGroup)) continue;
            float height = child.getHeight() / AlbumArt.density;
            if (height >= 30 && height <= 48 && child.getWidth() >= child.getHeight() * 0.9f
                    && isHost(child) && isHost(group)) {
                buttons.add(child);
            } else {
                find((ViewGroup) child, depth + 1);
            }
        }
    }

    private static boolean isHost(View view) {
        // Not the simple name: that one is put together anew each time.
        return view.getClass().getName().endsWith(".ComponentHost");
    }

    private static final class Ground extends Drawable {
        /** What was there before, drawn over it. */
        final Drawable own;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Ground(Drawable own, int color) {
            this.own = own;
            paint.setColor(color);
        }

        void color(int color) {
            if (paint.getColor() == color) return;
            paint.setColor(color);
            invalidateSelf();
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            if (own != null) own.setBounds(bounds);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            float round = b.height() / 2f;
            canvas.drawRoundRect(b.left, b.top, b.right, b.bottom, round, round, paint);
            if (own != null) own.draw(canvas);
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
}
