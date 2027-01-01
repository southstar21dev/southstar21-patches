package app.southstar21.extension.youtubemusic.player;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.RippleDrawable;
import android.util.Log;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Toast;

import java.io.ByteArrayOutputStream;
import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;

import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.Res;
import app.southstar21.extension.youtubemusic.YouTubeMusicHooks;
import app.southstar21.extension.youtubemusic.liquidglass.LiquidGlassNavBarPatch;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: the mini player's cast button hidden, or a Save button in its place. That one opens YouTube
 * Music's own Save to playlist sheet for the song that's on, the way its widget opens a page: the
 * main activity is started with the command to run. Nothing is saved until a playlist is picked there.
 */
final class SaveButton {
    /**
     * The main activity's other name, which only the app itself can start: YouTube Music drops the
     * command from an intent for the one other apps can start too.
     */
    private static final String MAIN_ACTIVITY = "com.google.android.apps.youtube.music.activities.InternalMusicActivity";
    private static final String NAVIGATE = "com.google.android.youtube.music.action.navigate";
    /** The extra the main activity reads a command from. */
    private static final String COMMAND = "navigation_endpoint";
    /** The command's field for adding to a playlist, whose first field is the song's id. */
    private static final int ADD_TO_PLAYLIST = 123046178;

    private static WeakReference<ImageView> button = new WeakReference<>(null);
    /** The cast button's container this hid, to show it again. */
    private static WeakReference<View> hidden = new WeakReference<>(null);

    private SaveButton() {
    }

    /** Puts the button there or takes it away, as set. YouTube Music's own mini player only: the glass one has no cast button. */
    static void apply(View root) {
        boolean own = !LiquidGlassNavBarPatch.active();
        boolean on = own && Settings.miniSave();
        ImageView save = button.get();
        if (!on) {
            if (save != null && save.getParent() instanceof ViewGroup) ((ViewGroup) save.getParent()).removeView(save);
            button.clear();
            // Hidden with nothing in its place, or back.
            View cast = own && Settings.hideMiniCast() ? AlbumArt.find(root, PlayerTweaksPatch.castContainerId) : null;
            if (cast != null) {
                hideCast(cast);
                return;
            }
            cast = hidden.get();
            if (cast != null) cast.setVisibility(View.VISIBLE);
            hidden.clear();
            return;
        }
        View cast = AlbumArt.find(root, PlayerTweaksPatch.castContainerId);
        if (cast == null || !(cast.getParent() instanceof ViewGroup)) return;
        ViewGroup row = (ViewGroup) cast.getParent();
        if (save == null || save.getParent() != row) {
            save = create(root);
            if (save == null) return;
            button = new WeakReference<>(save);
            int size = Dims.dp(AlbumArt.density, 48);
            row.addView(save, row.indexOfChild(cast), new ViewGroup.LayoutParams(size, size));
        }
        hideCast(cast);
    }

    private static void hideCast(View cast) {
        // One that YouTube Music or another patch hid stays that way when this is switched off.
        if (cast.getVisibility() == View.GONE) return;
        cast.setVisibility(View.GONE);
        hidden = new WeakReference<>(cast);
    }

    private static ImageView create(View root) {
        int icon = Res.id(root.getContext(), "yt_outline_experimental_playlist_add_vd_theme_24", "drawable");
        if (icon == 0) return null;
        ImageView save = new ImageView(root.getContext());
        save.setImageResource(icon);
        save.setImageTintList(ColorStateList.valueOf(Color.WHITE));
        save.setScaleType(ImageView.ScaleType.CENTER);
        save.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), null, null));
        save.setContentDescription(Tr.t("Save to playlist"));
        save.setOnClickListener(v -> open(v, HapticFeedbackConstants.VIRTUAL_KEY));
        return save;
    }

    /** Opens the sheet for the song that's on, with a short {@code haptic} on {@code view}. */
    static void open(View view, int haptic) {
        try {
            Activity activity = PlayerTweaksPatch.installedOn.get();
            String song = PlayingSong.id();
            if (activity == null) return;
            if (song == null || song.isEmpty()) {
                Toast.makeText(activity, Tr.t("Play the song first, then save it."), Toast.LENGTH_SHORT).show();
                return;
            }
            view.performHapticFeedback(haptic);
            activity.startActivity(new Intent(NAVIGATE).setClassName(activity, MAIN_ACTIVITY).putExtra(COMMAND, command(song)));
        } catch (Throwable t) {
            Log.e(YouTubeMusicHooks.TAG, "Save to playlist", t);
        }
    }

    /** The command that opens the sheet for this song, as YouTube Music stores its commands (a protobuf message). */
    static byte[] command(String song) {
        byte[] id = song.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream add = new ByteArrayOutputStream();
        field(add, 1, id);
        ByteArrayOutputStream command = new ByteArrayOutputStream();
        field(command, ADD_TO_PLAYLIST, add.toByteArray());
        return command.toByteArray();
    }

    private static void field(ByteArrayOutputStream out, int number, byte[] value) {
        varint(out, (long) number << 3 | 2);
        varint(out, value.length);
        out.write(value, 0, value.length);
    }

    private static void varint(ByteArrayOutputStream out, long value) {
        while (value > 0x7F) {
            out.write((int) (value & 0x7F | 0x80));
            value >>>= 7;
        }
        out.write((int) value);
    }
}
