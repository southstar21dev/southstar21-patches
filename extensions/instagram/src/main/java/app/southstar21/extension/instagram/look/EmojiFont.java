package app.southstar21.extension.instagram.look;

import android.annotation.TargetApi;
import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.graphics.fonts.FontVariationAxis;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.os.Build;
import android.util.Log;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import app.southstar21.extension.instagram.Health;

/**
 * Emoji in a font the user picked. Android asks a typeface's own fallback fonts for a character
 * before its emoji font, so a typeface with the picked font as its fallback draws every emoji in
 * it, and all other text as before. No text is looked at or changed for it.
 * <p>
 * A Look font takes the fallback as it's built. With Instagram's own font or the phone's, Android
 * is asked which font files a typeface draws with (Android 12 and newer), and the same typeface is
 * made again from them with the fallback.
 */
final class EmojiFont {
    private static final String TAG = "southstar21/Look";
    private static final Health.Feature FEATURE = Health.feature("Look", "Emoji");
    /** An emoji every emoji font has: the grinning face. */
    private static final String PROBE = "\uD83D\uDE00";
    private static final int[] WEIGHTS = {300, 400, 500, 600, 700, 900};

    /** The typefaces made so far, by the one each stands in for. */
    private static final Map<Typeface, Typeface> made = new ConcurrentHashMap<>();
    /** The picked font as this start uses it; null while the phone's emoji are used. */
    private static volatile FontFamily chosen;

    private EmojiFont() {
    }

    static File file(Context context) {
        return new File(FontFetch.dir(context), "emoji.font");
    }

    static File nameFile(Context context) {
        return new File(FontFetch.dir(context), "emoji.txt");
    }

    /** Whether emoji can be changed next to this font (one of LookSettings' FONT indexes) on this Android. */
    static boolean worksWith(int font) {
        return Build.VERSION.SDK_INT >= 31
                || Build.VERSION.SDK_INT == 30 && font != LookSettings.FONT_INSTAGRAM && font != LookSettings.FONT_PHONE;
    }

    /** Reads the picked font for this start. False when it's not wanted, not there or broken. */
    static boolean start(Context context) {
        if (LookSettings.emoji() != LookSettings.EMOJI_FILE) return false;
        chosen = load(context);
        return chosen != null;
    }

    static boolean isOn() {
        return chosen != null;
    }

    static FontFamily load(Context context) {
        File file = file(context);
        if (!file.isFile()) return null;
        try {
            return new FontFamily.Builder(new Font.Builder(file).build()).build();
        } catch (Throwable t) {
            Log.w(TAG, "Emoji: the picked font could not be read: " + t);
            return null;
        }
    }

    /** Adds the picked emoji to a typeface being built, ahead of the phone's. */
    static Typeface.CustomFallbackBuilder addTo(Typeface.CustomFallbackBuilder builder) {
        FontFamily emoji = chosen;
        return emoji == null ? builder : builder.addCustomFallback(emoji);
    }

    /** {@code original} with the picked emoji, made once. Itself if that isn't possible. */
    static Typeface with(Typeface original) {
        FontFamily emoji = chosen;
        if (emoji == null || original == null || Build.VERSION.SDK_INT < 31) return original;
        Typeface known = made.get(original);
        if (known != null) return known;
        Typeface result = original;
        try {
            result = with(original, emoji);
        } catch (Throwable t) {
            Health.report(FEATURE, t);
        }
        made.put(original, result);
        // Asked for again by its own result, it stays as it is.
        made.put(result, result);
        return result;
    }

    /** For the studio's preview: the phone's default font with the emoji of {@code emoji}. */
    @TargetApi(31)
    static Typeface with(Typeface original, FontFamily emoji) throws IOException {
        FontFamily.Builder family = null;
        Set<String> styles = new HashSet<>();
        for (int i = 0; i < WEIGHTS.length * 2; i++) {
            int weight = WEIGHTS[i % WEIGHTS.length];
            boolean italic = i >= WEIGHTS.length;
            Font drawn = drawnWith(Typeface.create(original, weight, italic), "a");
            Font font = drawn == null ? null : styled(drawn, weight, italic);
            // One file can answer for several weights. A family holds each style once.
            if (font == null || !styles.add(font.getStyle().getWeight() + "/" + font.getStyle().getSlant())) continue;
            if (family == null) family = new FontFamily.Builder(font);
            else family.addFont(font);
        }
        if (family == null) return original;
        return new Typeface.CustomFallbackBuilder(family.build())
                .addCustomFallback(emoji)
                .setSystemFallback("sans-serif")
                .setStyle(new FontStyle(original.getWeight(),
                        original.isItalic() ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT))
                .build();
    }

    /**
     * A variable font holds all weights in one file, and Android sets the one it needs as it draws. In
     * a family of its own it needs that said for each. Any other font stays as it is.
     */
    @TargetApi(31)
    private static Font styled(Font font, int weight, boolean italic) throws IOException {
        Set<String> axes = FontAxes.of(font.getBuffer(), font.getTtcIndex());
        if (!axes.contains("wght")) return font;
        List<FontVariationAxis> set = new ArrayList<>();
        if (font.getAxes() != null) {
            for (FontVariationAxis axis : font.getAxes()) {
                String tag = axis.getTag();
                if (!tag.equals("wght") && !tag.equals("ital") && !tag.equals("slnt")) set.add(axis);
            }
        }
        set.add(new FontVariationAxis("wght", weight));
        boolean slanted = italic && (axes.contains("ital") || axes.contains("slnt"));
        if (slanted) set.add(axes.contains("ital") ? new FontVariationAxis("ital", 1) : new FontVariationAxis("slnt", -10));
        boolean isItalic = slanted || font.getStyle().getSlant() == FontStyle.FONT_SLANT_ITALIC;
        return new Font.Builder(font).setFontVariationSettings(set.toArray(new FontVariationAxis[0])).setWeight(weight)
                .setSlant(isItalic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT).build();
    }

    /** The font file Android draws the first glyph of {@code text} with. */
    @TargetApi(31)
    private static Font drawnWith(Typeface typeface, String text) {
        Paint paint = new Paint();
        paint.setTypeface(typeface);
        paint.setTextSize(16f);
        PositionedGlyphs glyphs = TextRunShaper.shapeTextRun(text, 0, text.length(), 0, text.length(), 0f, 0f, false, paint);
        return glyphs.glyphCount() == 0 ? null : glyphs.getFont(0);
    }

    /** Whether the font in {@code file} has emoji Android can draw. */
    static boolean hasEmoji(File file) {
        try {
            Font font = new Font.Builder(file).build();
            Typeface alone = new Typeface.CustomFallbackBuilder(new FontFamily.Builder(font).build()).build();
            Paint paint = new Paint();
            paint.setTypeface(alone);
            paint.setTextSize(48f);
            if (Build.VERSION.SDK_INT >= 31) {
                Font used = drawnWith(alone, PROBE);
                // The phone's own emoji font steps in where the picked one has none.
                if (used == null || used.getBuffer().capacity() != font.getBuffer().capacity()) return false;
            }
            return paint.hasGlyph(PROBE) && paint.measureText(PROBE) > 0f;
        } catch (Throwable t) {
            return false;
        }
    }
}
