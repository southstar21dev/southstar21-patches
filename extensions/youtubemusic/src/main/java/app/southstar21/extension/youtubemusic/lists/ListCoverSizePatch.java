package app.southstar21.extension.youtubemusic.lists;

import android.content.Context;
import android.content.res.Resources;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;

import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * List cover size: the covers on the left of songs in playlists (and of the other rows built the
 * same way, like the library's list) are bigger.
 * <p>
 * Rows in a list keep their layout's cover size (two_column_item_image_size, 48 dp). Each time
 * one is filled in, the cover's frame and its overlay (the play button and the playing bars) get
 * the chosen size; the image follows the frame and the row grows to fit. Rows in carousels,
 * which have a fixed width and a size of their own, are left alone.
 */
@SuppressWarnings("unused")
public final class ListCoverSizePatch {
    /** The choices, by their size against YouTube Music's own (48 dp). */
    public static final String[] SIZE_NAMES = {"Default", "Large", "Larger", "Largest"};
    private static final float[] SCALES = {1f, 56f / 48f, 64f / 48f, 72f / 48f};
    private static final String PACKAGE = "com.google.android.apps.youtube.music";

    private static boolean resolved;
    private static int coverId;
    private static int overlayId;
    private static int defaultSize;

    private ListCoverSizePatch() {
    }

    /** The patch makes this return true. */
    public static boolean isIncluded() {
        return false;
    }

    /** Called by the patch on the UI thread once a song row is filled in, with the row. */
    public static void onRowBound(View row) {
        try {
            if (!isIncluded() || row == null) return;
            ViewGroup.LayoutParams rowParams = row.getLayoutParams();
            if (rowParams != null && rowParams.width != ViewGroup.LayoutParams.MATCH_PARENT) return;
            if (!resolve(row.getContext())) return;
            int choice = Settings.listCoverSize();
            if (choice < 0 || choice >= SCALES.length) choice = 0;
            int size = Math.round(defaultSize * SCALES[choice]);
            resize(row.findViewById(coverId), size);
            resizeTree(row.findViewById(overlayId), size, 3);
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "List cover size", t);
        }
    }

    /** Gives the view the size, if it has one of the sizes this hands out (else it's a row of another kind). */
    private static void resize(View view, int size) {
        if (view == null) return;
        ViewGroup.LayoutParams params = view.getLayoutParams();
        if (params == null || params.width == size && params.height == size) return;
        if (!isOurs(params.width) || !isOurs(params.height)) return;
        params.width = size;
        params.height = size;
        view.setLayoutParams(params);
    }

    /**
     * The overlay's frame and what YouTube Music puts in it (the play button, the playing bars),
     * which it sizes to the cover's default size.
     */
    private static void resizeTree(View view, int size, int depth) {
        if (view == null) return;
        resize(view, size);
        if (depth <= 1 || !(view instanceof ViewGroup)) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) resizeTree(group.getChildAt(i), size, depth - 1);
    }

    private static boolean isOurs(int size) {
        for (float scale : SCALES) {
            if (size == Math.round(defaultSize * scale)) return true;
        }
        return false;
    }

    private static boolean resolve(Context context) {
        if (resolved) return defaultSize > 0;
        resolved = true;
        Resources resources = context.getResources();
        String renamed = context.getPackageName();
        coverId = identifier(resources, renamed, "thumbnail_parent", "id");
        overlayId = identifier(resources, renamed, "thumbnail_overlay_parent", "id");
        int dimen = identifier(resources, renamed, "two_column_item_image_size", "dimen");
        if (coverId == 0 || overlayId == 0 || dimen == 0) return false;
        defaultSize = resources.getDimensionPixelSize(dimen);
        return defaultSize > 0;
    }

    /** Resources may keep the original package name when the app was renamed (GmsCore support). */
    private static int identifier(Resources resources, String renamed, String name, String type) {
        int id = resources.getIdentifier(name, type, PACKAGE);
        return id != 0 ? id : resources.getIdentifier(name, type, renamed);
    }
}
