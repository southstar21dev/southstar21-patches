package app.southstar21.extension.instagram.menu;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.instagram.compat.Compatibility;
import app.southstar21.extension.instagram.liquidglass.InstagramStyle;
import app.southstar21.extension.instagram.preview.SwitchScene;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.Setting;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.PatchesEntry;
import app.southstar21.extension.shared.settings.Tr;

/**
 * The ways into this menu, acted out with their real card and sheet. {@link CombinedEntry#ONE}: the top
 * of Instagram's settings with a row for each patch set, or one card for all that asks whose settings to
 * open. {@link CombinedEntry#NO_BUTTON}: a profile's top bar with this menu's button, or without it and
 * the way through Instagram's settings.
 */
@SuppressLint("ViewConstructor")
final class CombinedEntryScene extends SwitchScene {
    /** How big the card and the sheet are here, next to the phone's. */
    private static final float CARD = 0.86f, SHEET = 0.74f;

    private final boolean one;
    private final List<Compatibility.Source> others = new ArrayList<>();
    private final PatchesEntry ours, all;
    private final View sheet;
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private float sheetScale;

    /** The scene for {@code setting}, or null if it isn't one of the two. */
    static View create(Activity activity, Setting setting) {
        if (setting != CombinedEntry.ONE && setting != CombinedEntry.NO_BUTTON) return null;
        return new CombinedEntryScene(activity, (BooleanSetting) setting);
    }

    private CombinedEntryScene(Activity activity, BooleanSetting option) {
        super(activity, null, option);
        one = option == CombinedEntry.ONE;
        for (Compatibility.Source source : Compatibility.Source.values()) if (source.installed()) others.add(source);
        if (others.isEmpty()) others.add(Compatibility.Source.HUSHGRAM);
        ours = entry(activity, Tr.t("southstar21 Patches"), InstagramStyle.name(InstagramStyle.current()));
        all = entry(activity, Tr.t(CombinedEntry.TITLE), CombinedEntry.names(others));
        Fluid.Palette p = new Fluid.Palette(dark);
        sheet = CombinedEntry.sheet(activity, p, others, picked -> {
        });
        sheet.setBackground(Fluid.card(activity, p, 32));
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeWidth(1.8f);
        stroke.setColor(ink);
    }

    private PatchesEntry entry(Activity activity, String name, String line) {
        PatchesEntry entry = new PatchesEntry(activity);
        entry.setColors(0, bg, dark);
        entry.setName(name);
        entry.setLine(line);
        return entry;
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldW, int oldH) {
        super.onSizeChanged(w, h, oldW, oldH);
        if (w <= 0 || h <= 0) return;
        lay(ours, w / CARD);
        lay(all, w / CARD);
        lay(sheet, (w - 16f * density) / SHEET);
        // With more to pick from, or bigger letters, it's shown smaller.
        sheetScale = Math.min(SHEET, (h - 24f * density) / sheet.getMeasuredHeight());
        if (sheetScale < SHEET) lay(sheet, (w - 16f * density) / sheetScale);
    }

    private void lay(View v, float width) {
        v.setLayoutDirection(getLayoutDirection());
        v.measure(MeasureSpec.makeMeasureSpec(Math.round(width), MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        v.layout(0, 0, v.getMeasuredWidth(), v.getMeasuredHeight());
    }

    @Override
    protected void paintScene(Canvas c) {
        if (one) oneEntry(c);
        else noButton(c);
    }

    // region One entry

    private static final long ONE_OFF_MS = 4200, ONE_ON_MS = 5400;

    private void oneEntry(Canvas c) {
        boolean on = on(CombinedEntry.ONE);
        long t = act(on ? ONE_ON_MS : ONE_OFF_MS);
        float s = shown(), a = resting() || on ? 0f : during(t, 500, 1100, 160), b = resting() || on ? 0f : during(t, 2300, 2900, 160);
        float tap = resting() || !on ? 0f : during(t, 500, 1100, 160);
        float cardY = settings(c, s, a, 1f - 0.03f * Math.max(b, tap));
        touch(c, w * 0.55f, 44f + 23f, a);
        touch(c, w * 0.62f, cardY + cardHeight() / 2f, Math.max(b, tap));

        float up = resting() || !on ? 0f : span(t, 1000, 1420) * (1f - span(t, 3900, 4260));
        if (up <= 0f) return;
        paint.setColor(withAlpha(0xFF000000, (dark ? 0.45f : 0.3f) * up));
        c.drawRect(0f, 0f, w, h, paint);
        float sh = sheet.getMeasuredHeight() * sheetScale / density, top = h - (sh + 8f) * up;
        view(c, sheet, 8f, top, sheetScale);
        // Whose settings: the first one's, say.
        float row = 62f * sheetScale, firstY = top + sh - (18f + 4f) * sheetScale - row * (others.size() + 0.5f);
        touch(c, w * 0.6f, firstY, during(t, 2700, 3400, 180) * up);
    }

    /**
     * Instagram's settings: the other set's row, which goes as {@code single} goes to 1, and the card, which
     * stands for all of them then. {@code pressed} lights the row up, {@code cardScale} is the card's give.
     *
     * @return the card's top
     */
    private float settings(Canvas c, float single, float pressed, float cardScale) {
        // Laid out as the card is: from the right where the menu's language is.
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        chevron(c, rtl ? w - 20f : 20f, 22f, 18f, ink, 255, !rtl);
        words(c, w / 2f - 56f, 17f, 112f, 10f, ink);
        float y = 44f;
        // Only HushGram has a row of its own there.
        float row = others.contains(Compatibility.Source.HUSHGRAM) ? 46f * (1f - single) : 0f;
        if (row > 0f) {
            c.save();
            c.clipRect(0f, y, w, y + row);
            paint.setColor(withAlpha(ink, 0.08f * pressed));
            c.drawRect(0f, y, w, y + 46f, paint);
            float cy = y + row - 23f, seen = 1f - span(single, 0f, 0.6f);
            icon(c, "layers", rtl ? w - 30f : 30f, cy, 22f, ink, 1.8f, Math.round(255 * seen));
            String name = Compatibility.Source.HUSHGRAM.title;
            say(c, name, rtl ? w - 54f - measure(name, 15.5f, false) : 54f, cy + 5f, 15.5f, withAlpha(ink, seen), false);
            chevron(c, rtl ? 24f : w - 24f, cy, 14f, sub, Math.round(255 * seen), rtl);
            paint.setColor(line);
            c.drawRect(0f, y + row - 1f, w, y + row, paint);
            c.restore();
        }
        y += row;
        float card = cardHeight(), top = y;
        c.save();
        c.scale(cardScale, cardScale, w / 2f, y + card / 2f);
        if (single < 1f) view(c, ours, 0f, y, CARD);
        if (single > 0f) {
            int layer = single < 1f ? c.saveLayerAlpha(0f, y, w, y + card, Math.round(255 * single)) : c.save();
            view(c, all, 0f, y, CARD);
            c.restoreToCount(layer);
        }
        c.restore();
        y += card + 4f;
        for (int i = 0; y < h; i++, y += 40f) {
            paint.setColor(chip);
            c.drawCircle(rtl ? w - 30f : 30f, y + 20f, 11f, paint);
            float bw = ROWS[i % ROWS.length];
            words(c, rtl ? w - 54f - bw : 54f, y + 16f, bw, 8f, withAlpha(sub, 0.55f));
        }
        return top;
    }

    private static final float[] ROWS = {124f, 156f, 98f, 140f};

    private void chevron(Canvas c, float x, float y, float size, int color, int alpha, boolean left) {
        c.save();
        if (left) c.rotate(180f, x, y);
        icon(c, "chev", x, y, size, color, 2.2f, alpha);
        c.restore();
    }

    private float cardHeight() {
        return all.getMeasuredHeight() * CARD / density;
    }

    /** A real view of the menu's, {@code scale} times its size. */
    private void view(Canvas c, View v, float x, float y, float scale) {
        c.save();
        c.translate(x, y);
        c.scale(scale / density, scale / density);
        v.draw(c);
        c.restore();
    }

    // endregion

    // region The profile button

    private static final long BUTTON_MS = 3200, WAY_MS = 5600;

    private void noButton(Canvas c) {
        boolean on = on(CombinedEntry.NO_BUTTON);
        long t = act(on ? WAY_MS : BUTTON_MS);
        float gone = shown();
        // Without the button: through Instagram's settings, where the card is.
        float over = resting() || !on ? 0f : span(t, 1500, 1950) * (1f - span(t, 4300, 4750));
        if (over < 1f) {
            c.save();
            c.translate(-w * 0.25f * over, 0f);
            float press = resting() || on ? 0f : during(t, 900, 1500, 160);
            profile(c, gone, press);
            if (!on) touch(c, w - 122f, 28f, press);
            else touch(c, w - 28f, 28f, resting() ? 0f : during(t, 900, 1500, 160));
            c.restore();
        }
        if (over <= 0f) return;
        c.save();
        c.translate(w * (1f - over), 0f);
        paint.setShader(null);
        paint.setColor(bg);
        c.drawRect(0f, 0f, w, h, paint);
        paint.setColor(withAlpha(line, 1f - over));
        c.drawRect(0f, 0f, 1f, h, paint);
        float tap = during(t, 2900, 3500, 160);
        float y = settings(c, CombinedEntry.ONE.get() ? 1f : 0f, 0f, 1f - 0.03f * tap);
        touch(c, w * 0.62f, y + cardHeight() / 2f, tap);
        c.restore();
    }

    private void profile(Canvas c, float gone, float press) {
        say(c, "mira", 18f, 35f, 21f, ink, true);
        // This menu's button, ringed, then Instagram's own.
        float x = w - 122f, y = 28f;
        if (gone < 1f) {
            float s = lerp(1f, 0.5f, gone);
            c.save();
            c.scale(s, s, x, y);
            stroke.setAlpha(Math.round(255 * (1f - gone) * (1f - 0.7f * press)));
            WhatsNew.drawSliders(c, x - 13f, y - 13f, 26f, stroke, stroke, null);
            stroke.setAlpha(255);
            mark(c, x, y, 20f, (1f - gone) * (1f - press));
            c.restore();
        }
        c.drawLine(w - 84f, y, w - 66f, y, stroke);
        c.drawLine(w - 75f, y - 9f, w - 75f, y + 9f, stroke);
        for (int i = -1; i <= 1; i++) c.drawLine(w - 38f, y + 7f * i, w - 18f, y + 7f * i, stroke);

        float ax = 54f, ay = 96f, ar = 32f;
        photo(c, ax - ar, ay - ar, ar * 2f, ar * 2f, 4, ar);
        float col = (w - ax - ar - 24f) / 3f;
        for (int i = 0; i < 3; i++) {
            float cx = ax + ar + 18f + col * (i + 0.5f);
            words(c, cx - 14f, ay - 12f, 28f, 10f, ink);
            words(c, cx - 22f, ay + 5f, 44f, 7f, sub);
        }
        words(c, 22f, 140f, 92f, 8f, ink);
        words(c, 22f, 154f, w * 0.5f, 7f, sub);
        float cell = (w - 4f) / 3f;
        for (int i = 0; i < 3; i++) photo(c, i * (cell + 2f), 174f, cell, cell, i, 0f);
    }

    // endregion
}
