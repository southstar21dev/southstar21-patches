package app.southstar21.extension.youtubemusic.liquidglass;

import android.graphics.Color;

import java.util.Map;

import app.southstar21.extension.shared.bar.BarLook;
import app.southstar21.extension.youtubemusic.settings.Settings;

/**
 * The bar's look: by default values measured from iOS (as in the Instagram patch, with a clearer
 * material, no rim and smaller margins for YouTube Music), with blur, refraction and the style from
 * the patch options; each can be stored otherwise (see {@link GlassLook}). Lightweight or full
 * glass is the settings menu's choice. An instance never changes: a change makes a new one.
 */
final class NavbarStyle {

    /** Where a bar gets its values. */
    interface Source {
        NavbarStyle get();
    }

    final float blurDp;
    /** 0..1 */
    final float refraction;
    /** How much of the glass is material: 55% on the bar (the Instagram patch's Clear preset). */
    final float opacity;
    final float vibrancy;
    final float edgeClarity;
    /** Only in light mode, which YouTube Music has none of. */
    final float glare = 0.30f;
    final float shadow;
    final boolean bottomBlur;
    /** The blur along the bottom is only a thin lip at the screen's edge. */
    final boolean edgeOnly;
    final int heightDp;
    /** 8dp from the screen edges, like the mini player card. */
    final int sideMarginDp;
    final int bottomGapDp;
    /** 0..1, 1 = a full pill, a capsule like Instagram's bar. */
    final float roundness;
    /**
     * The tabs' inset from the pill's ends: the selected capsule (5dp wider than its tab on each
     * side) then keeps 4dp from the ends, as from the top and bottom (selectionInsetDp).
     */
    final int tabInsetDp;
    final float selectionShade;
    final int selectionWidthDp;
    final int selectionInsetDp;
    final float dropScale;
    final boolean southstar21;
    /** 0..1 */
    final float edgeColors;
    final boolean haptics;
    /** The glass bar above the docked player, and its progress ring ({@link GlassLook#RING_RED} and so on). */
    final int songHeightDp;
    final int ring;
    /** The solid or Expressive bar's colors and sizes while one of those is the style ({@link KitBar}), else null. */
    final BarLook flat;
    /** Null for the settings menu's choice; a draft has its own. */
    private final Boolean lightweightOverride;

    /**
     * One blur and plain shading: no refraction shader, no edge blur (see LiquidGlassDrawable).
     * The settings menu's choice, so it can change at any time.
     */
    boolean lightweight() {
        return lightweightOverride != null ? lightweightOverride : Settings.lightweightGlass();
    }

    private NavbarStyle(Map<String, Integer> look, boolean miniPlayer) {
        blurDp = look.get(GlassLook.BLUR);
        refraction = look.get(GlassLook.REFRACTION) / 100f;
        roundness = look.get(GlassLook.ROUNDNESS) / 100f;
        opacity = look.get(miniPlayer ? GlassLook.SONG_OPACITY : GlassLook.OPACITY) / 100f;
        vibrancy = look.get(GlassLook.VIBRANCY) / 100f;
        edgeClarity = look.get(GlassLook.EDGE_CLARITY) / 100f;
        shadow = look.get(GlassLook.SHADOW) / 100f;
        bottomBlur = look.get(GlassLook.BOTTOM_BLUR) != 0;
        edgeOnly = look.get(GlassLook.EDGE_ONLY) != 0;
        heightDp = look.get(GlassLook.HEIGHT);
        sideMarginDp = look.get(GlassLook.SIDE_MARGIN);
        bottomGapDp = look.get(GlassLook.BOTTOM_GAP);
        tabInsetDp = look.get(GlassLook.TAB_INSET);
        selectionShade = look.get(GlassLook.SELECTION_SHADE) / 100f;
        selectionWidthDp = look.get(GlassLook.SELECTION_WIDTH);
        selectionInsetDp = look.get(GlassLook.SELECTION_INSET);
        dropScale = look.get(GlassLook.DROP_SIZE) / 100f;
        southstar21 = look.get(GlassLook.DROP) != 0;
        edgeColors = look.get(GlassLook.EDGE_COLORS) / 100f;
        haptics = look.get(GlassLook.HAPTICS) != 0;
        songHeightDp = look.get(GlassLook.SONG_HEIGHT);
        ring = look.get(GlassLook.RING);
        Integer light = look.get(GlassLook.LIGHTWEIGHT);
        lightweightOverride = light == null ? null : light != 0;
        flat = null;
    }

    /** The song bar at the size the bar is designed for. */
    private static final int FLAT_SONG_HEIGHT_DP = 56;

    /** With the solid or an Expressive bar: its sizes, and nothing of the glass. */
    private NavbarStyle(BarLook flat, Map<String, Integer> look) {
        this.flat = flat;
        blurDp = look.get(GlassLook.BLUR);
        refraction = vibrancy = edgeClarity = shadow = selectionShade = edgeColors = 0f;
        opacity = 1f;
        roundness = flat.round;
        bottomBlur = flat.frostedEdge;
        edgeOnly = flat.edgeOnly;
        heightDp = flat.heightDp;
        bottomGapDp = flat.gapDp;
        sideMarginDp = tabInsetDp = 12;
        selectionWidthDp = selectionInsetDp = 0;
        dropScale = 1f;
        southstar21 = false;
        haptics = false;
        songHeightDp = songHeight(flat.size);
        ring = look.get(GlassLook.RING);
        lightweightOverride = true;
    }

    /** The narrowest song bar beside a solid or Expressive bar, where the screen has room for it. */
    private static final int FLAT_SONG_WIDTH_DP = 344, FLAT_SONG_SIDE_DP = 12;

    /** How far that song bar goes past each end of the bar's row, {@code row} px wide, on a screen of {@code screen} px. */
    static int songPast(int row, int screen, float density) {
        int wanted = Math.min(Math.round(FLAT_SONG_WIDTH_DP * density), screen - 2 * Math.round(FLAT_SONG_SIDE_DP * density));
        return Math.max(0, (wanted - row) / 2);
    }

    /** Never lower than its 48dp buttons, whatever {@code size} (1 as designed) the bar has. */
    static int songHeight(float size) {
        return Math.max(48, Math.round(FLAT_SONG_HEIGHT_DP * size));
    }

    /** A look that isn't the stored one: a draft's or a picture's. */
    static NavbarStyle of(Map<String, Integer> look, boolean miniPlayer) {
        return new NavbarStyle(look, miniPlayer);
    }

    private static NavbarStyle current;
    private static NavbarStyle miniPlayer;

    static NavbarStyle get() {
        NavbarStyle style = current;
        if (style == null) {
            style = make(false);
            // Not kept while the preferences can't be read yet: the defaults would stick.
            if (Settings.preferences() != null) current = style;
        }
        return style;
    }

    private static NavbarStyle make(boolean miniPlayer) {
        BarLook flat = KitBar.look();
        return flat != null ? new NavbarStyle(flat, GlassLook.stored()) : new NavbarStyle(GlassLook.stored(), miniPlayer);
    }

    /** The solid or Expressive bar's look while one of those is the style, else null: everything is glass then. */
    static BarLook flat() {
        return get().flat;
    }

    /** Whether Jelly mode may move the glass: there has to be some. */
    static boolean jelly() {
        return Settings.jellyMode() && flat() == null;
    }

    /** The mini player's glass: the bar's, on the mini player card. */
    static NavbarStyle miniPlayer() {
        NavbarStyle style = miniPlayer;
        if (style == null) {
            style = make(true);
            if (Settings.preferences() != null) miniPlayer = style;
        }
        return style;
    }

    /** The stored look changed: read it again. */
    static void reload() {
        current = null;
        miniPlayer = null;
    }

    /**
     * The glass material's color at {@code alpha}: iOS's near black rgb(12, 14, 17) in dark
     * mode or white in light mode.
     */
    int material(boolean dark, int alpha) {
        return dark ? Color.argb(alpha, 12, 14, 17) : Color.argb(alpha, 0xFA, 0xFA, 0xFC);
    }
}
