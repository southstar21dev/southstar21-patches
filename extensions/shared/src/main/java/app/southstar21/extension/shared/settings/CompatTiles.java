package app.southstar21.extension.shared.settings;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/**
 * The Compatibility pages' pictures, drawn as Instagram's page draws them: letter tiles for the other
 * patch sets, our mark, the tiles of what overlaps, the header's glow and the small line icons.
 */
public final class CompatTiles {
    private static final Typeface BOLD = Typeface.create(Typeface.DEFAULT, Typeface.BOLD);

    private CompatTiles() {
    }

    /** A rounded square in a soft gradient of {@code color} with {@code letter} in white. */
    public static Drawable letter(String letter, int color) {
        return new Square(color) {
            private final Paint ink = new Paint(Paint.ANTI_ALIAS_FLAG);

            @Override
            void on(Canvas canvas, RectF r, float s) {
                ink.setColor(Color.WHITE);
                ink.setAlpha(alpha);
                ink.setTypeface(BOLD);
                ink.setTextAlign(Paint.Align.CENTER);
                ink.setTextSize(s * 0.48f);
                canvas.drawText(letter, r.centerX(), r.centerY() - (ink.descent() + ink.ascent()) / 2f, ink);
            }
        };
    }

    /** What overlaps: a tile like a patch's, the shape in white on it (one of Material's in that look). */
    static Drawable topic(String kind, int color, float density) {
        String svg = svg(kind).replace("/>", " stroke=\"W\"/>"); // i18n: skip
        return IconArt.tile("compat:" + kind, svg, color, density, Dims.dp(density, 34));
    }

    /** A line icon, {@code sizeDp} square. One it doesn't know is the bar's. */
    static Drawable glyph(String kind, int color, float density, float sizeDp, float stroke) {
        return IconArt.line("compatline:" + kind, svg(kind), color, Dims.dp(density, sizeDp), stroke,
                "chev".equals(kind));
    }

    /** The shapes on a 24 unit grid; one it doesn't know is the bar's. */
    private static String svg(String kind) {
        String svg;
        switch (kind) {
            case "link":
                svg = "<path d=\"M10 14a4 4 0 0 0 5.7 0l3-3a4 4 0 0 0-5.7-5.7l-1.4 1.4M14 10a4 4 0 0 0-5.7 0l-3 3a4 4 0 0 0 5.7 5.7l1.4-1.4\"/>"; // i18n: skip
                break;
            case "swap":
                svg = "<path d=\"M5 8h13l-3.5-3.5M19 16H6l3.5 3.5\"/>"; // i18n: skip
                break;
            case "chev":
                svg = "<path d=\"M9 5.5l6.5 6.5L9 18.5\"/>"; // i18n: skip
                break;
            case "external":
                svg = "<path d=\"M14 5h5v5M19 5l-8 8M10 7H6.5A1.5 1.5 0 0 0 5 8.5v9A1.5 1.5 0 0 0 6.5 19h9a1.5 1.5 0 0 0 1.5-1.5V14\"/>"; // i18n: skip
                break;
            case "check":
                svg = "<path d=\"M5 12.5l4.5 4.5L19 7.5\"/>"; // i18n: skip
                break;
            case "hide":
                svg = "<path d=\"M4 4l16 16M9.6 6.3A9 9 0 0 1 20.5 12a10 10 0 0 1-2.2 2.8M6.2 8.1A10 10 0 0 0 3.5 12c1.5 3.2 4.7 5.5 8.5 5.5 1.2 0 2.3-.2 3.4-.7\"/>"; // i18n: skip
                break;
            case "palette":
                svg = "<path d=\"M12 3.6a8.4 8.4 0 0 0 0 16.8c1.2 0 1.8-.8 1.8-1.7 0-1.3-1.1-1.6-.5-2.7.8-1.3 7.1.6 7.1-4 0-4.7-3.8-8.4-8.4-8.4z\"/><path d=\"M7.8 11.4h.1M10.6 7.8h.1M15 8h.1\"/>"; // i18n: skip
                break;
            case "size":
                svg = "<path d=\"M4.6 9V4.6H9M15 4.6h4.4V9M19.4 15v4.4H15M9 19.4H4.6V15\"/>"; // i18n: skip
                break;
            case "scroll":
                svg = "<path d=\"M12 4v15M7 14.5l5 5 5-5\"/>"; // i18n: skip
                break;
            case "frost":
                svg = "<path d=\"M12 3.2v17.6M4.4 7.6l15.2 8.8M4.4 16.4l15.2-8.8\"/>"; // i18n: skip
                break;
            case "play":
                svg = "<path d=\"M8 5.5l11 6.5-11 6.5z\"/>"; // i18n: skip
                break;
            default:
                svg = "<rect x=\"3\" y=\"8\" width=\"18\" height=\"8\" rx=\"4\"/><path d=\"M8 12h.1M12 12h.1M16 12h.1\"/>"; // i18n: skip
        }
        return svg;
    }

    /** Our mark, cream on a dark roast tile, as the logo kit's plain tile. */
    static Drawable mark() {
        return new Base() {
            private final Paint tile = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Paint digits = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF box = new RectF();
            private final RectF r = new RectF();

            {
                RectF one = new RectF();
                for (Path path : new Path[]{LogoMark.ring, LogoMark.digits}) {
                    path.computeBounds(one, true);
                    box.union(one);
                }
            }

            @Override
            public void draw(Canvas canvas) {
                Rect b = getBounds();
                float s = Math.min(b.width(), b.height());
                r.set(b.left, b.top, b.left + s, b.top + s);
                tile.setColor(0xFF1F1A17);
                tile.setAlpha(alpha);
                canvas.drawRoundRect(r, s * 0.3f, s * 0.3f, tile);
                // The kit's clear space: the mark spans about 80% of the tile's width.
                float scale = s * 0.8f / Math.max(1f, box.width());
                canvas.save();
                canvas.translate(r.centerX() - box.centerX() * scale, r.centerY() - box.centerY() * scale);
                canvas.scale(scale, scale);
                ring.setColor(0xFFE6D8B8);
                ring.setAlpha(alpha);
                digits.setColor(0xFFF5ECD7);
                digits.setAlpha(alpha);
                canvas.drawPath(LogoMark.ring, ring);
                canvas.drawPath(LogoMark.digits, digits);
                canvas.restore();
            }
        };
    }

    /** Two soft lights behind a page's header: the other set's color on the left, ours on the right. */
    static Drawable glow(int left, int right, boolean dark) {
        return new Base() {
            private final Paint[] paints = {new Paint(), new Paint()};

            // The lights only depend on the bounds: nothing is made while the page scrolls.
            @Override
            protected void onBoundsChange(Rect b) {
                if (b.isEmpty()) return;
                float cy = b.top + b.height() * 0.3f;
                // Each light fades out well inside the bounds, so no edge of them shows.
                float rad = Math.min(b.width() * 0.24f, (cy - b.top) / 0.75f);
                light(paints[0], b.exactCenterX() - rad * 0.7f, cy, rad, left);
                light(paints[1], b.exactCenterX() + rad * 0.7f, cy, rad, right);
            }

            private void light(Paint paint, float cx, float cy, float rad, int color) {
                int c = (color & 0x00FFFFFF) | ((dark ? 0x4D : 0x26) << 24);
                RadialGradient shader = new RadialGradient(cx, cy, Math.max(1f, rad), c, color & 0x00FFFFFF,
                        Shader.TileMode.CLAMP);
                Matrix squash = new Matrix();
                squash.setScale(1f, 0.75f, cx, cy);
                shader.setLocalMatrix(squash);
                paint.setShader(shader);
            }

            @Override
            public void draw(Canvas canvas) {
                for (Paint paint : paints) if (paint.getShader() != null) canvas.drawRect(getBounds(), paint);
            }
        };
    }

    private static int lighten(int color, float amount) {
        int r = Color.red(color), g = Color.green(color), b = Color.blue(color);
        return Color.rgb(r + Math.round((255 - r) * amount), g + Math.round((255 - g) * amount),
                b + Math.round((255 - b) * amount));
    }

    private abstract static class Base extends Drawable {
        int alpha = 255;

        @Override
        public void setAlpha(int alpha) {
            this.alpha = alpha;
            invalidateSelf();
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /** A rounded square in a soft gradient, with something on it. */
    private abstract static class Square extends Base {
        private final int color;
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Square(int color) {
            this.color = color;
        }

        @Override
        protected void onBoundsChange(Rect b) {
            float s = Math.min(b.width(), b.height());
            r.set(b.left, b.top, b.left + s, b.top + s);
            fill.setShader(new LinearGradient(r.left, r.top, r.right, r.bottom, lighten(color, 0.3f), color,
                    Shader.TileMode.CLAMP));
        }

        @Override
        public void draw(Canvas canvas) {
            float s = r.width();
            fill.setAlpha(alpha);
            canvas.drawRoundRect(r, s * 0.3f, s * 0.3f, fill);
            on(canvas, r, s);
        }

        abstract void on(Canvas canvas, RectF r, float s);
    }
}
