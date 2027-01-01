package app.southstar21.extension.youtubemusic.liquidglass;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;

import app.southstar21.extension.shared.bar.BarLook;

/**
 * The song's album art at the song bar's left end, round and ringed by the song's progress, for those who
 * would rather have it there than next to the tabs (see {@link Dock#artInBar}). A picture of its own:
 * YouTube Music's art grows into the full player from here, and shows once this one goes.
 */
final class SongBarArt extends FrameLayout {
    /** From the art's edge to the slot's: the ring with its gap, and a little of the bar around it. */
    private static final float ROOM_DP = MiniPlayerGlass.RING_GAP_DP + MiniPlayerGlass.RING_WIDTH_DP + 3f;

    private final ImageView picture;
    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF ring = new RectF();
    private float progress = -1f;
    private boolean playing;

    SongBarArt(Context context, float density) {
        super(context);
        this.density = density;
        setWillNotDraw(false);
        picture = new ImageView(context);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setOval(0, 0, view.getWidth(), view.getHeight());
            }
        });
        picture.setClipToOutline(true);
        int room = Math.round(ROOM_DP * density);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        lp.setMargins(room, room, room, room);
        addView(picture, lp);
    }

    /** What the player shows now, before each frame. */
    void show(Drawable cover, float rotation, float progress, boolean playing) {
        if (cover != null && cover.getConstantState() != shown(picture.getDrawable())) {
            // Its own copy: the player sizes the one it shows.
            Drawable.ConstantState state = cover.getConstantState();
            if (state != null) picture.setImageDrawable(state.newDrawable(getResources()));
        }
        if (picture.getRotation() != rotation) picture.setRotation(rotation);
        // A step of the ring too small to see isn't drawn.
        boolean moved = Math.abs(progress - this.progress) * 360f >= 0.5f || progress < 0f != this.progress < 0f;
        if (!moved && playing == this.playing) return;
        this.progress = progress;
        this.playing = playing;
        invalidate();
    }

    private static Drawable.ConstantState shown(Drawable drawable) {
        return drawable == null ? null : drawable.getConstantState();
    }

    /** The art's side, px. */
    float size() {
        return getHeight() - 2f * Math.round(ROOM_DP * density);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (progress < 0f || getWidth() == 0) return;
        float r = size() / 2f + MiniPlayerGlass.RING_GAP_DP * density, cx = getWidth() / 2f, cy = getHeight() / 2f;
        ring.set(cx - r, cy - r, cx + r, cy + r);
        BarLook flat = NavbarStyle.flat();
        if (flat != null) FlatPaint.ring(canvas, paint, ring, density, flat, progress, playing, 1f);
        else MiniPlayerBackground.drawRing(canvas, paint, ring, density, NavbarStyle.miniPlayer().ring, progress, 1f);
    }
}
