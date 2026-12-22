package app.southstar21.extension.youtubemusic.liquidglass;

import android.graphics.Color;

/**
 * The bar's look: values measured from iOS (as in the Instagram patch, with a clearer material,
 * no rim and smaller margins for YouTube Music), with blur, refraction and the style from the
 * patch options, and lightweight or full glass from the settings menu.
 */
final class NavbarStyle {

    /** Where a bar gets its values. */
    interface Source {
        NavbarStyle get();
    }

    final float blurDp;
    /** 0..1 */
    final float refraction = LiquidGlassNavBarPatch.refractionPercent() / 100f;
    /** How much of the glass is material: 55% on the bar (the Instagram patch's Clear preset). */
    final float opacity;
    final float vibrancy = 1.25f;
    final float edgeClarity = 0.55f;
    final float glare = 0.30f;
    final float shadow = 0.50f;
    final int heightDp = 64;
    /** 8dp from the screen edges, like the mini player card. */
    final int sideMarginDp = 8;
    final int bottomGapDp = 8;
    /** 0..1, 1 = a full pill. */
    final float roundness;
    /**
     * The tabs' inset from the pill's ends: the selected capsule (5dp wider than its tab on each
     * side) then keeps 4dp from the ends, as from the top and bottom (selectionInsetDp).
     */
    final int tabInsetDp = 9;
    final float selectionShade = 1f;
    final int selectionWidthDp = 10;
    final int selectionInsetDp = 4;
    final float dropScale = 1.30f;
    final boolean southstar21 = LiquidGlassNavBarPatch.southstar21Style();
    /**
     * One blur and plain shading: no refraction shader, no edge blur (see LiquidGlassDrawable).
     * The settings menu's choice, so it can change at any time.
     */
    boolean lightweight() {
        return app.southstar21.extension.youtubemusic.settings.Settings.lightweightGlass();
    }
    /** 0..1 */
    final float edgeColors = 0.5f;
    final boolean haptics = true;

    private static NavbarStyle current;
    private static NavbarStyle miniPlayer;

    private NavbarStyle(float roundness, float opacity) {
        this.blurDp = LiquidGlassNavBarPatch.blurRadiusDp();
        this.roundness = roundness;
        this.opacity = opacity;
    }

    static NavbarStyle get() {
        // A full capsule, like Instagram's bar.
        if (current == null) current = new NavbarStyle(1f, 0.55f);
        return current;
    }

    /** The mini player's glass: the bar's, on the mini player card. */
    static NavbarStyle miniPlayer() {
        // A capsule too, like the bar.
        if (miniPlayer == null) miniPlayer = new NavbarStyle(1f, 0.55f);
        return miniPlayer;
    }

    /**
     * The glass material's color at {@code alpha}: iOS's near black rgb(12, 14, 17) in dark
     * mode or white in light mode.
     */
    int material(boolean dark, int alpha) {
        return dark ? Color.argb(alpha, 12, 14, 17) : Color.argb(alpha, 0xFA, 0xFA, 0xFC);
    }
}
