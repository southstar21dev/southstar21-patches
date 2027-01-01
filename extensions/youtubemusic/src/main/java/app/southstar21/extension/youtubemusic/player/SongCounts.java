package app.southstar21.extension.youtubemusic.player;

import android.annotation.SuppressLint;
import android.icu.text.CompactDecimalFormat;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import app.southstar21.extension.shared.settings.Tr;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * Player tweaks: how often the song that's on was played and liked, under its artist. Both come with the
 * song: the views from what the server says of it for playing it, the likes from its like button (see
 * {@link SongLikes}). Beside Morphe Patches' upload date when that's shown, on a line of its own else.
 */
final class SongCounts {
    private static final long LOOK_MS = 400;
    /** A song's line keeps its room this long before its numbers are given up on. */
    private static final long WAIT_MS = 4000;
    /** The server's field for a video's views, as text. */
    private static final int VIEWS = 32;
    private static final String MORPHE_DATE = ".UploadDateView";
    private static final float SIZE = 0.875f;

    private static WeakReference<ViewGroup> on = new WeakReference<>(null);
    private static WeakReference<TextView> line = new WeakReference<>(null);
    private static String song, viewsOf;
    private static long views, since, nextLook;
    private static boolean lookPending;

    private SongCounts() {
    }

    /** Before each frame. */
    static void apply(View root, float open) {
        TextView text = line.get();
        if (!Settings.songCounts()) {
            if (text != null && text.getParent() instanceof ViewGroup) ((ViewGroup) text.getParent()).removeView(text);
            line.clear();
            on.clear();
            nextLook = 0;
            return;
        }
        long now = SystemClock.uptimeMillis();
        if (open <= 0f) return;
        ViewGroup block = on.get();
        if (now < nextLook) {
            // A paused player draws nothing more: this frame may be the last for a while.
            if (!lookPending && block != null) lookLater(block, nextLook - now);
            return;
        }
        lookPending = false;
        nextLook = now + LOOK_MS;
        if (block == null || !block.isAttachedToWindow() || text == null || text.getParent() != block) {
            View found = AlbumArt.find(root, PlayerTweaksPatch.currentSongId);
            // Its title, then a row with the artist.
            if (!(found instanceof LinearLayout) || ((LinearLayout) found).getOrientation() != LinearLayout.VERTICAL) return;
            block = (ViewGroup) found;
            text = add(block);
            on = new WeakReference<>(block);
            line = new WeakReference<>(text);
        }
        String playing = PlayingSong.id();
        if (playing == null) {
            show(block, text, View.GONE);
            song = null;
            return;
        }
        if (!playing.equals(song)) {
            song = playing;
            since = now;
        }
        if (!playing.equals(viewsOf)) {
            byte[] details = PlayingSong.details(PlayingSong.service());
            if (details != null) {
                views = views(details);
                viewsOf = playing;
            }
        }
        String words = words(playing.equals(viewsOf) ? views : 0, SongLikes.of(playing), Tr.locale());
        if (words == null) {
            // The last song's room stays for this one's numbers, so the player doesn't jump between songs.
            if (text.getVisibility() == View.VISIBLE) show(block, text, View.INVISIBLE);
            if (now - since > WAIT_MS) show(block, text, View.GONE);
            else lookLater(block, LOOK_MS);
            return;
        }
        place(block, text, words);
    }

    /** "413K views, 4K likes", or the one of them that's known; null without either. */
    static String words(long views, String likes, Locale locale) {
        String viewed = views <= 0 ? null : Tr.f("%s views",
                CompactDecimalFormat.getInstance(locale, CompactDecimalFormat.CompactStyle.SHORT).format(views));
        String liked = likes == null ? null : Tr.f("%s likes", likes);
        return viewed == null ? liked : liked == null ? viewed : viewed + ", " + liked;
    }

    /** The views in a video's details, 0 when they aren't there. */
    static long views(byte[] details) {
        int[] at = {0};
        while (at[0] < details.length) {
            long tag = AudioQuality.varint(details, at);
            int type = (int) (tag & 7);
            if (type == 0) {
                AudioQuality.varint(details, at);
            } else if (type == 2) {
                int length = (int) AudioQuality.varint(details, at);
                if (length < 0 || length > details.length - at[0]) return 0;
                if (tag >>> 3 == VIEWS) {
                    try {
                        return Long.parseLong(new String(details, at[0], length, StandardCharsets.US_ASCII));
                    } catch (NumberFormatException e) {
                        return 0;
                    }
                }
                at[0] += length;
            } else if (type == 1) {
                at[0] += 8;
            } else if (type == 5) {
                at[0] += 4;
            } else {
                return 0;
            }
        }
        return 0;
    }

    private static void show(ViewGroup block, TextView text, int visibility) {
        int was = text.getVisibility();
        if (was == visibility) return;
        text.setVisibility(visibility);
        if (was == View.GONE || visibility == View.GONE) AlbumArt.layOutAgain(block);
    }

    private static void lookLater(View block, long ms) {
        lookPending = true;
        block.postInvalidateDelayed(ms + 1);
    }

    private static TextView add(ViewGroup block) {
        TextView text = new TextView(block.getContext());
        text.setSingleLine(true);
        text.setEllipsize(TextUtils.TruncateAt.END);
        text.setGravity(Gravity.START);
        text.setIncludeFontPadding(false);
        text.setVisibility(View.GONE);
        block.addView(text, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return text;
    }

    @SuppressLint("SetTextI18n")
    private static void place(ViewGroup block, TextView text, String words) {
        View row = null;
        TextView date = null;
        for (int i = 0; i < block.getChildCount(); i++) {
            View child = block.getChildAt(i);
            if (child instanceof ViewGroup) row = child;
            else if (child instanceof TextView && child.getVisibility() == View.VISIBLE
                    && child.getClass().getName().endsWith(MORPHE_DATE) && ((TextView) child).length() > 0) date = (TextView) child;
        }
        View artist = row == null ? null : AlbumArt.find(row, PlayerTweaksPatch.artistId);
        if (artist instanceof TextView) {
            TextView like = (TextView) artist;
            text.setTextColor(like.getTextColors());
            text.setTypeface(like.getTypeface());
            if (text.getTextSize() != like.getTextSize() * SIZE) {
                text.setTextSize(TypedValue.COMPLEX_UNIT_PX, like.getTextSize() * SIZE);
            }
        }
        int start = 0, end = 0, top = 0;
        View beside = date != null ? date : row;
        if (beside != null && beside.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
            ViewGroup.MarginLayoutParams its = (ViewGroup.MarginLayoutParams) beside.getLayoutParams();
            start = its.getMarginStart();
            end = its.getMarginEnd();
        }
        if (date != null && date.getLayout() != null && date.getHeight() > 0) {
            // On the date's line, after it.
            start += date.getPaddingStart() + (int) Math.ceil(date.getLayout().getLineWidth(0) + date.getTextSize() * 0.4f);
            top = -(date.getBaseline() > 0 && text.getBaseline() > 0
                    ? date.getHeight() - date.getBaseline() + text.getBaseline() : date.getHeight());
            words = "| " + words;
        }
        ViewGroup.MarginLayoutParams params = (ViewGroup.MarginLayoutParams) text.getLayoutParams();
        if (params.getMarginStart() != start || params.getMarginEnd() != end || params.topMargin != top) {
            params.setMarginStart(start);
            params.setMarginEnd(end);
            params.topMargin = top;
            text.setLayoutParams(params);
            AlbumArt.layOutAgain(block);
        }
        if (!TextUtils.equals(text.getText(), words)) text.setText(words);
        show(block, text, View.VISIBLE);
    }
}
