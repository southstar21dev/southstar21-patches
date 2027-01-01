package app.southstar21.extension.instagram.download;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.instagram.ui.PatchIcons;
import app.southstar21.extension.shared.settings.Dims;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;

/**
 * What's in the download sheet: the post's photos to choose from, or what to keep of a video, where it
 * goes, and the Save button. It's laid out once at its full size; {@link DownloadStage} moves it.
 */
@SuppressLint("ViewConstructor")
final class SheetBody extends FrameLayout {
    interface Host {
        /** Something else was picked: the Save button says something else. */
        void onPicked();

        void onSave();

        void onShare();
    }

    private static final int PILL_HEIGHT = 54, EDGE = 16, SHARE_ROOM = 62;
    /** Small enough that the start of the next photo shows there's more. */
    private static final int SHOT_WIDTH = 78, SHOT_HEIGHT = 98, SHOT_GAP = 10;

    private final float density, textScale;
    private final Fluid.Palette palette;
    /** On the glass sheet the gray words are stronger and the gray boxes are a light layer. */
    private final boolean glass;
    private final int sub;
    private final Springs springs;
    private final Job job;
    private final Host host;
    private final boolean rtl;
    private final int accentInk;

    /** Its size and the middle of the Save button, in dp. */
    final float width, height, pillMiddle;
    final List<ShotView> shots = new ArrayList<>();

    private final TextView title, hint;
    private TextView where, size;
    private HorizontalScrollView scroller;
    private Options options;
    private final Pill pill;
    private final View share;
    /** The Save button's two ends and its words, the Share button, and a shake of what has to stay. */
    private final Springs.Spring pillStart, pillEnd, label, shareSize, stay;
    private boolean round;

    SheetBody(Context context, Springs springs, Fluid.Palette palette, boolean glass, Job job, float width, float room,
              Host host) {
        super(context);
        this.springs = springs;
        this.palette = palette;
        this.glass = glass;
        sub = sub(palette, glass);
        this.job = job;
        this.host = host;
        this.width = width;
        density = Dims.density(context);
        rtl = Dims.menuRtl(context);
        textScale = Math.max(1f, Math.min(1.35f, context.getResources().getConfiguration().fontScale));
        // The color the kit puts words in on its main button.
        accentInk = Fluid.button(context, palette, "", true, () -> {
        }).getCurrentTextColor();
        setClipChildren(false);
        setClipToPadding(false);
        stay = springs.add(0f);

        View grabber = new View(context);
        grabber.setBackground(Fluid.pill(palette.off));
        grabber.setAlpha(0.6f);
        LayoutParams g = new LayoutParams(px(36), px(5), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        g.topMargin = px(9);
        addView(grabber, g);
        title = line("", 20, palette.text, Fluid.BOLD, 24, 30 * textScale);
        title.setAccessibilityHeading(true);
        hint = line("", 14, sub, Typeface.DEFAULT, 24 + 30 * textScale, 22 * textScale);

        float y = 24 + 52 * textScale + 14;
        boolean video = job.parts.size() == 1 && job.parts.get(0).item.video;
        if (video) y = video(context, y);
        else if (job.parts.size() == 1) y = photo(context, y);
        else y = pages(context, y);

        // On a short screen the sheet does without what's only good to know.
        float rowHeight = 42 * textScale, rest = 18 + PILL_HEIGHT + 18;
        if (!video && y + 14 + 2 * rowHeight + rest <= room) {
            size = row(context, "expand", "Size", y + 14);
            y += rowHeight;
        }
        if (y + 14 + rowHeight + rest <= room) {
            where = row(context, "folder", "Goes to", y + 14);
            y += 14 + rowHeight;
        }
        float pillTop = y + 18;
        pillMiddle = pillTop + PILL_HEIGHT / 2f;
        height = pillTop + PILL_HEIGHT + 18;

        pillStart = springs.add(EDGE);
        pillEnd = springs.add(width - EDGE - SHARE_ROOM);
        label = springs.add(1f);
        shareSize = springs.add(1f);
        pill = new Pill(context);
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, px(PILL_HEIGHT), Gravity.TOP);
        p.topMargin = px(pillTop);
        addView(pill, p);
        share = share(context);
        LayoutParams s = new LayoutParams(px(PILL_HEIGHT), px(PILL_HEIGHT), Gravity.TOP | Gravity.END);
        s.topMargin = px(pillTop);
        s.setMarginEnd(px(EDGE));
        addView(share, s);
        ready();
        picked();
    }

    private int px(float dp) {
        return Math.round(dp * density);
    }

    // region Building

    private TextView line(String words, float sp, int color, Typeface face, float top, float height) {
        TextView t = Fluid.text(getContext(), words, sp, color, face);
        t.setGravity(Gravity.CENTER);
        t.setMaxLines(1);
        t.setEllipsize(TextUtils.TruncateAt.END);
        t.setAutoSizeTextTypeUniformWithConfiguration(11, Math.round(sp), 1, TypedValue.COMPLEX_UNIT_SP);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, px(height), Gravity.TOP);
        lp.topMargin = px(top);
        lp.leftMargin = lp.rightMargin = px(20);
        addView(t, lp);
        return t;
    }

    private float pages(Context context, float y) {
        LinearLayout line = new LinearLayout(context);
        line.setGravity(Gravity.CENTER_HORIZONTAL);
        line.setPadding(px(EDGE), 0, px(EDGE), 0);
        line.setClipChildren(false);
        line.setClipToPadding(false);
        for (int i = 0; i < job.parts.size(); i++) {
            Job.Part part = job.parts.get(i);
            ShotView shot = shot(context, part, 16, true, SHOT_WIDTH);
            shot.setContentDescription(Tr.f(part.item.video ? "Video %d" : "Photo %d", i + 1));
            shot.setOnClickListener(v -> toggle(shot));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px(SHOT_WIDTH), px(SHOT_HEIGHT));
            if (i > 0) lp.setMarginStart(px(SHOT_GAP));
            line.addView(shot, lp);
        }
        scroller = new HorizontalScrollView(context);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setFillViewport(true);
        scroller.setClipChildren(false);
        scroller.setClipToPadding(false);
        scroller.addView(line, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, px(SHOT_HEIGHT), Gravity.TOP);
        lp.topMargin = px(y);
        // The photos fly over what's under them.
        scroller.setOutlineProvider(null);
        scroller.setZ(1f);
        addView(scroller, lp);
        return y + SHOT_HEIGHT;
    }

    private float photo(Context context, float y) {
        Rendition r = job.parts.get(0).item.size();
        float ratio = r == null || r.width <= 0 || r.height <= 0 ? 0.8f : Math.max(0.56f, Math.min(1.6f, (float) r.width / r.height));
        float h = 150, w = h * ratio;
        ShotView shot = shot(context, job.parts.get(0), 18, false, w);
        LayoutParams lp = new LayoutParams(px(w), px(h), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = px(y);
        addView(shot, lp);
        return y + h;
    }

    private float video(Context context, float y) {
        Job.Part part = job.parts.get(0);
        options = new Options(context, part);
        float h = options.height(), w = 96;
        ShotView shot = shot(context, part, 18, false, w);
        LayoutParams lp = new LayoutParams(px(w), px(h), Gravity.TOP | Gravity.START);
        lp.topMargin = px(y);
        lp.setMarginStart(px(EDGE));
        addView(shot, lp);
        LayoutParams o = new LayoutParams(px(width - EDGE - w - 14 - EDGE), px(h), Gravity.TOP | Gravity.START);
        o.topMargin = px(y);
        o.setMarginStart(px(EDGE + w + 14));
        addView(options, o);
        return y + h;
    }

    private ShotView shot(Context context, Job.Part part, float radius, boolean choosable, float widthDp) {
        ShotView shot = new ShotView(context, springs, palette, accentInk, part, radius, choosable);
        shots.add(shot);
        Previews.load(part.item.small, px(widthDp), shot::show);
        return shot;
    }

    /** An icon and a name at the start, what it is at the end. */
    private TextView row(Context context, String icon, String name, float top) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        ImageView i = new ImageView(context);
        i.setImageDrawable(PatchIcons.line(icon, sub, density, 20));
        row.addView(i, new LinearLayout.LayoutParams(px(20), px(20)));
        TextView n = Fluid.text(context, name, 14, sub, Typeface.DEFAULT);
        n.setSingleLine(true);
        LinearLayout.LayoutParams nl = new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        nl.setMarginStart(px(10));
        nl.setMarginEnd(px(12));
        row.addView(n, nl);
        TextView v = Fluid.text(context, "", 14, palette.text, Fluid.SEMIBOLD);
        v.setSingleLine(true);
        v.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        v.setGravity(rtl ? Gravity.LEFT : Gravity.RIGHT);
        row.addView(v, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f));
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, px(42 * textScale), Gravity.TOP);
        lp.topMargin = px(top);
        lp.leftMargin = lp.rightMargin = px(EDGE + 2);
        addView(row, lp);
        return v;
    }

    private View share(Context context) {
        FrameLayout b = new FrameLayout(context);
        b.setBackground(glass ? onGlass(palette, density) : Fluid.pill(palette.track));
        ImageView i = new ImageView(context);
        i.setImageDrawable(PatchIcons.line("share", palette.text, density, 24, 2f));
        b.addView(i, new LayoutParams(px(24), px(24), Gravity.CENTER));
        b.setContentDescription(Tr.t("Share"));
        b.setClickable(true);
        b.setFocusable(true);
        b.setOnClickListener(v -> host.onShare());
        return b;
    }

    // endregion

    // region On glass

    /** Gray words that still read at 4.5 to 1 with a photo, white or black behind the glass. */
    static int sub(Fluid.Palette palette, boolean glass) {
        return !glass ? palette.sub : palette.dark ? 0xFFD6D6DA : 0xFF45454B;
    }

    /** A button on the glass: a light layer with a fine edge, not a gray box. */
    static Drawable onGlass(Fluid.Palette palette, float density) {
        GradientDrawable layer = new GradientDrawable();
        layer.setCornerRadius(100f * density);
        layer.setColor(palette.dark ? 0x1FFFFFFF : 0x8CFFFFFF);
        layer.setStroke(Math.max(1, Math.round(density)), palette.dark ? 0x29FFFFFF : 0x14000000);
        return layer;
    }

    // endregion

    // region What it says

    /** The words over the photos before anything is saved. */
    void ready() {
        if (options != null) say(Tr.t("Save this video"), Tr.t("Choose what to keep"));
        else if (shots.size() == 1) say(Tr.t("Save this photo"), Tr.t("In the best quality Instagram has"));
        else say(Tr.t("Save to gallery"), Tr.t(videos() ? "Tap one to leave it out" : "Tap a photo to leave it out"));
    }

    void say(String title, String hint) {
        this.title.setText(title);
        this.hint.setText(hint);
    }

    /** Whether any of the post's pages is a video. */
    private boolean videos() {
        for (Job.Part p : job.parts) if (p.item.video) return true;
        return false;
    }

    /** "Pictures/Instagram", or both folders when it's photos and videos. */
    String folder() {
        List<String> names = new ArrayList<>();
        for (Job.Part p : job.picked()) {
            String name = !p.item.video || p.keep == Job.Keep.COVER ? Downloader.PICTURES
                    : p.keep == Job.Keep.SOUND ? Downloader.MUSIC : Downloader.MOVIES;
            if (!names.contains(name)) names.add(name);
        }
        return names.size() == 1 ? names.get(0) + "/Instagram" : String.join(", ", names);
    }

    private String button() {
        List<Job.Part> picked = job.picked();
        if (picked.size() == 1) {
            Job.Part p = picked.get(0);
            if (!p.item.video) return Tr.t("Save photo");
            return Tr.t(p.keep == Job.Keep.SOUND ? "Save sound" : p.keep == Job.Keep.COVER ? "Save picture" : "Save video");
        }
        boolean mixed = false;
        for (Job.Part p : picked) mixed |= p.item.video;
        return Tr.f(mixed ? "Save %d files" : "Save %d photos", picked.size());
    }

    /** Everything that depends on what's picked. */
    private void picked() {
        relabel(button());
        if (where != null) where.setText(folder());
        if (size != null) size.setText(sizes());
    }

    /** The size in pixels, of the smallest and the largest when they differ. */
    private String sizes() {
        Rendition least = null, most = null;
        for (Job.Part p : job.picked()) {
            Rendition r = p.item.size();
            if (r == null || r.pixels() == 0) continue;
            if (least == null || r.pixels() < least.pixels()) least = r;
            if (most == null || r.pixels() > most.pixels()) most = r;
        }
        if (most == null) return Tr.t("Original");
        String large = size(most);
        return least.pixels() == most.pixels() ? large : Tr.f("up to %s", large);
    }

    private static String size(Rendition r) {
        return Dims.leftToRight(r.width + " x " + r.height);
    }

    void relabel(String words) {
        pill.say(words);
    }

    // endregion

    // region Picking

    private void toggle(ShotView shot) {
        if (!isEnabled()) return;
        if (shot.part.picked && job.picked().size() == 1) {
            // One has to stay: it shakes its head.
            stay.snap(7f);
            stay.to(0f, 700f, 0.18f);
            host.onPicked();
            return;
        }
        shot.part.picked = !shot.part.picked;
        shot.chosen.to(shot.part.picked ? 1f : 0f, 320f, 0.55f);
        shot.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
        shot.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);
        picked();
        host.onPicked();
    }

    /** Nothing can be picked while it saves. */
    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        for (ShotView s : shots) s.setEnabled(enabled);
        if (options != null) options.setEnabled(enabled);
    }

    /** Saving the sound found there is none: its choice says so and goes off. */
    void noSound() {
        if (options != null && options.part.noSound) options.soundOff();
    }

    // endregion

    // region Moving

    /** The Save button draws in to a circle for the ring, or back out. */
    void round(boolean on) {
        round = on;
        float middle = width / 2f, half = PILL_HEIGHT / 2f;
        pillStart.to(on ? middle - half : EDGE, 190f, 0.78f);
        pillEnd.to(on ? middle + half : width - EDGE - SHARE_ROOM, 190f, 0.78f);
        label.to(on ? 0f : 1f, on ? 500f : 160f, 1f);
        shareSize.to(on ? 0f : 1f, 260f, 0.8f);
        pill.setEnabled(!on);
        share.setEnabled(!on);
        setEnabled(!on);
    }

    /** Where the arrow is on the Save button, from the sheet's left edge in dp. */
    float arrow() {
        if (round) return width / 2f;
        float x = (EDGE + width - EDGE - SHARE_ROOM) / 2f - pill.words / 2f - 5f;
        return rtl ? width - x : x;
    }

    int ink() {
        return accentInk;
    }

    /** Brings a photo on screen before it's saved. */
    void reveal(ShotView shot) {
        if (scroller == null) return;
        scroller.smoothScrollTo(shot.getLeft() - (scroller.getWidth() - shot.getWidth()) / 2, 0);
    }

    /** Puts everything where it is in this frame. {@code in} is how far the sheet has opened. */
    void place(float in, float progress) {
        float pillX = density * (rtl ? width - (pillStart.x + pillEnd.x) / 2f : (pillStart.x + pillEnd.x) / 2f);
        for (int i = 0; i < shots.size(); i++) {
            ShotView s = shots.get(i);
            float x = s.getLeft() + s.getWidth() / 2f, y = s.getTop() + s.getHeight() / 2f;
            if (scroller != null) {
                x += scroller.getLeft() - scroller.getScrollX();
                y += scroller.getTop();
            }
            // One after the other. All past the fourth come with it: they're further than one can see.
            float e = Math.max(0f, Math.min(1f, (in - 0.12f * Math.min(i, 3)) / 0.6f));
            s.missing = 1f - progress;
            s.wave = options == null ? 0f : options.wave.part();
            s.place(pillX - x, pillMiddle * density - y, e, s.part.picked ? stay.x : 0f);
        }
        if (options != null) options.place(in, round);
        pill.invalidate();
        float z = Math.max(0f, shareSize.x);
        share.setVisibility(z < 0.01f ? INVISIBLE : VISIBLE);
        share.setScaleX(z);
        share.setScaleY(z);
        share.setAlpha(shareSize.part());
    }

    // endregion

    /** The Save button. It draws its own words, so nothing is laid out while it changes its width. */
    private final class Pill extends View {
        private final TextPaint text = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shape = new RectF();
        private String shown = "";
        /** How wide its words are, in dp. */
        float words;

        Pill(Context context) {
            super(context);
            text.setTypeface(Fluid.BOLD);
            text.setColor(accentInk);
            text.setTextAlign(Paint.Align.CENTER);
            fill.setColor(palette.accent);
            setClickable(true);
            setFocusable(true);
            setOnClickListener(v -> host.onSave());
            Fluid.press(this, 0.97f, 0.95f);
        }

        void say(String label) {
            setContentDescription(label);
            float room = (width - 2 * EDGE - SHARE_ROOM - 24 - 10 - 36) * density;
            float sp = 16f;
            do {
                text.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, sp, getResources().getDisplayMetrics()));
                sp -= 1f;
            } while (sp >= 11f && text.measureText(label) > room);
            shown = Dims.drawn(TextUtils.ellipsize(label, text, room, TextUtils.TruncateAt.END).toString());
            words = text.measureText(shown) / density;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float l = density * (rtl ? width - pillEnd.x : pillStart.x), r = density * (rtl ? width - pillStart.x : pillEnd.x);
            shape.set(l, 0f, r, getHeight());
            c.drawRoundRect(shape, getHeight() / 2f, getHeight() / 2f, fill);
            if (label.part() < 0.01f) return;
            text.setAlpha(Math.round(255f * label.part()));
            c.save();
            c.clipRect(shape);
            c.drawText(shown, (l + r) / 2f + (rtl ? -13f : 13f) * density,
                    getHeight() / 2f - (text.ascent() + text.descent()) / 2f, text);
            c.restore();
        }

        @Override
        public CharSequence getAccessibilityClassName() {
            return "android.widget.Button";
        }
    }

    /** What to keep of a video: the choices, with a highlight that slides to the chosen one. */
    private final class Options extends LinearLayout {
        private final Job.Part part;
        private final List<Job.Keep> kinds = new ArrayList<>();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF shape = new RectF();
        private final float rowHeight = 54 * textScale;
        /** The highlight's two edges, and the picture turning into the look of a sound. */
        private final Springs.Spring top = springs.add(0f), bottom = springs.add(rowHeight), wave = springs.add(0f);

        private TextView soundAbout;

        Options(Context context, Job.Part part) {
            super(context);
            this.part = part;
            setOrientation(VERTICAL);
            setWillNotDraw(false);
            Item item = part.item;
            Rendition video = item.size();
            String size = video == null || video.pixels() == 0 ? Tr.t("Original") : SheetBody.size(video);
            add(Job.Keep.FILE, "video", "Video", item.silent ? size : Tr.f("%s, with sound", size));
            add(Job.Keep.SOUND, "sound", "Sound only", item.seconds > 0 ? "M4A, " + ShotView.length(item.seconds) : "M4A");
            if (item.silent || part.noSound) soundOff();
            if (item.cover != null) {
                add(Job.Keep.COVER, "image", "Cover picture", item.cover.pixels() == 0 ? Tr.t("Original") : SheetBody.size(item.cover));
            }
        }

        /** As high as three choices, also with fewer: the picture next to it keeps its shape. */
        float height() {
            return 3 * rowHeight + 2 * 4;
        }

        private void add(Job.Keep keep, String icon, String name, String about) {
            Context context = getContext();
            LinearLayout row = new LinearLayout(context) {
                @Override
                public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(info);
                    info.setClassName("android.widget.RadioButton");
                    info.setCheckable(true);
                    info.setChecked(part.keep == keep);
                }
            };
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(px(14), 0, px(10), 0);
            ImageView i = new ImageView(context);
            i.setImageDrawable(PatchIcons.line(icon, palette.text, density, 22));
            row.addView(i, new LayoutParams(px(22), px(22)));
            LinearLayout words = new LinearLayout(context);
            words.setOrientation(VERTICAL);
            TextView n = Fluid.text(context, name, 15, palette.text, Fluid.SEMIBOLD);
            TextView a = Fluid.text(context, about, 13, sub, Typeface.DEFAULT);
            for (TextView t : new TextView[]{n, a}) {
                t.setSingleLine(true);
                t.setEllipsize(TextUtils.TruncateAt.END);
            }
            // A longer line, in another language or with large text, gets a little smaller before it's cut.
            float room = (width - 2 * EDGE - 96 - 14 - 14 - 22 - 12 - 10) * density, wide = a.getPaint().measureText(a.getText().toString());
            if (wide > room) a.setTextSize(TypedValue.COMPLEX_UNIT_PX, a.getTextSize() * Math.max(0.7f, 0.99f * room / wide));
            a.setPadding(0, px(2), 0, 0);
            words.addView(n);
            words.addView(a);
            LayoutParams wl = new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f);
            wl.setMarginStart(px(12));
            row.addView(words, wl);
            row.setClickable(true);
            row.setFocusable(true);
            row.setOnClickListener(v -> choose(keep));
            if (keep == Job.Keep.SOUND) soundAbout = a;
            LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, px(rowHeight));
            if (!kinds.isEmpty()) lp.topMargin = px(4);
            kinds.add(keep);
            addView(row, lp);
        }

        /** Whether this choice can't be had. */
        private boolean off(Job.Keep keep) {
            return keep == Job.Keep.SOUND && (part.item.silent || part.noSound);
        }

        void soundOff() {
            soundAbout.setText(Tr.t("No sound"));
            getChildAt(kinds.indexOf(Job.Keep.SOUND)).setEnabled(false);
        }

        private void choose(Job.Keep keep) {
            if (!SheetBody.this.isEnabled() || part.keep == keep || off(keep)) return;
            part.keep = keep;
            float y = kinds.indexOf(keep) * (rowHeight + 4);
            boolean down = y > top.x;
            // The edge in front is quicker, so it stretches on the way.
            top.to(y, down ? 150f : 330f, 0.78f);
            bottom.to(y + rowHeight, down ? 330f : 150f, 0.78f);
            wave.to(keep == Job.Keep.SOUND ? 1f : 0f, 200f, 1f);
            performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            picked();
            host.onPicked();
        }

        @Override
        public void setEnabled(boolean enabled) {
            super.setEnabled(enabled);
            for (int i = 0; i < getChildCount(); i++) getChildAt(i).setEnabled(enabled && !off(kinds.get(i)));
        }

        void place(float in, boolean saving) {
            for (int i = 0; i < getChildCount(); i++) {
                float o = Math.max(0f, Math.min(1f, (in - 0.12f * i) / 0.6f));
                View row = getChildAt(i);
                row.setAlpha(o * (off(kinds.get(i)) || saving && kinds.get(i) != part.keep ? 0.4f : 1f));
                row.setTranslationX((1f - o) * (rtl ? -36f : 36f) * density);
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas c) {
            float line = 2f * density;
            shape.set(0f, top.x * density, getWidth(), Math.max(top.x + 20f, bottom.x) * density);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(!glass ? palette.idle : palette.dark ? 0x1FFFFFFF : 0x8CFFFFFF);
            c.drawRoundRect(shape, 18f * density, 18f * density, paint);
            shape.inset(line / 2f, line / 2f);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(line);
            paint.setColor(palette.accent);
            c.drawRoundRect(shape, 17f * density, 17f * density, paint);
        }
    }
}
