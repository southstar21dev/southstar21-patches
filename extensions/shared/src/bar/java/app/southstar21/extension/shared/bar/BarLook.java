package app.southstar21.extension.shared.bar;

import android.content.Context;

import app.southstar21.extension.shared.settings.ColorMath;

/**
 * What an app needs to draw something of its own in one piece with a solid or an Expressive bar, a player above
 * it say: the bar's sizes and its colors, all opaque. Doesn't change.
 */
public final class BarLook {
    /** One of {@link BarMenu#STYLES}. */
    public final int style;
    /** Along the screen's bottom edge, from side to side. */
    public final boolean docked;
    /** The bar's own height and the space under it, in dp. */
    public final int heightDp, gapDp;
    /** How round the bar is: 0..1, 1 for a full pill. */
    public final float round;
    /** How big the bar is set to, 1 as designed. */
    public final float size;
    /** The bar at its top and at its bottom: the same but for the glow bar. */
    public final int surface, surfaceEnd;
    /** Words and icons on it, and the ones that matter less. */
    public final int ink, soft;
    /** The open tab's color and what's on it; the bar's own for a solid one. */
    public final int mark, onMark;
    /** A card that isn't part of the bar. */
    public final int card, onCard;
    /** Progress next to the bar: what is done, the rest of it, and what both lie on. */
    public final int progress, track, under;
    /** The shadow under the bar, 0..1, drawn as wide as {@link #SHADOW_BLUR_DP} and {@link #SHADOW_DOWN_DP} down. */
    public final float shadow;
    public static final float SHADOW_BLUR_DP = ExpressivePainter.SHADOW_BLUR_DP,
            SHADOW_DOWN_DP = ExpressivePainter.SHADOW_DOWN_DP;
    /** The page blurs towards the screen's bottom behind the bar, and only as a thin lip there. */
    public final boolean frostedEdge, edgeOnly;

    private final BarStyle from;

    private BarLook(BarStyle from, ExpressiveColors colors, boolean dark) {
        this.from = from;
        docked = from.docked();
        heightDp = Math.max(from.heightDp, BarView.HEIGHT_DP);
        gapDp = from.bottomGapDp;
        frostedEdge = from.frostedEdge;
        edgeOnly = from.edgeOnly;
        if (colors == null) {
            style = from.solid ? BarMenu.SOLID : BarMenu.GLASS;
            round = from.roundness;
            size = 1f;
            surface = surfaceEnd = mark = card = under = from.material(dark, 255);
            ink = onMark = onCard = progress = SideLook.ink(dark);
            soft = ColorMath.mix(surface, ink, 0.65f);
            track = ColorMath.mix(surface, ink, 0.2f);
            shadow = Math.min(1f, from.shadow) * 0.28f;
            return;
        }
        ExpressiveLook look = from.expressiveLook;
        style = BarMenu.EXPRESSIVE;
        round = 0.2f + 0.8f * look.corners;
        size = look.size;
        shadow = Math.min(1f, 0x47 / 255f * look.shadow);
        card = colors.surfaceContainerHigh;
        onCard = colors.onSurface;
        if (from.expressive == ExpressiveLayout.GLOW) {
            surface = colors.glowTop();
            surfaceEnd = colors.glowBottom();
            ink = colors.onSurface;
            soft = colors.onSurfaceVariant;
            mark = colors.mark;
            onMark = colors.onMark;
        } else {
            ExpressiveColors.Bar bar = colors.bar(from.expressive, look.fill);
            surface = surfaceEnd = bar.bar;
            ink = bar.openName;
            soft = bar.name;
            mark = bar.mark;
            onMark = bar.on;
        }
        // On the docked bar in its strongest color the primary one is the bar itself.
        boolean vivid = docked && look.fill == ExpressiveLook.VIVID;
        progress = vivid ? colors.onPrimary : colors.primary;
        under = docked ? surface : colors.surfaceContainer;
        track = vivid ? ColorMath.mix(under, colors.onPrimary, 0.3f) : colors.secondaryContainer;
    }

    /** As the bar is set now, in light or dark. Reads resources: keep it until {@link #current} is false. */
    public static BarLook now(Context context, boolean dark) {
        BarStyle style = BarStyle.get();
        return new BarLook(style, style.expressive == ExpressiveLayout.NONE ? null : ExpressiveColors.of(context,
                style.expressiveColors, style.expressiveSeed, dark), dark);
    }

    /** Whether nothing about the bar was set since. */
    public boolean current() {
        return from == BarStyle.get();
    }

    /** Runs {@code changed} whenever a setting of the bar changes. Held weakly: keep it. */
    public static void watch(Runnable changed) {
        BarStyle.watch(changed);
    }

    public static void unwatch(Runnable changed) {
        BarStyle.unwatch(changed);
    }
}
