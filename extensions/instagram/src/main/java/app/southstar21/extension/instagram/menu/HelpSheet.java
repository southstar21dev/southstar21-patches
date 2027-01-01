package app.southstar21.extension.instagram.menu;

import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import app.southstar21.extension.instagram.preview.Demo;
import app.southstar21.extension.instagram.settings.BooleanSetting;
import app.southstar21.extension.instagram.settings.IntSetting;
import app.southstar21.extension.instagram.settings.PatchSettings;
import app.southstar21.extension.instagram.settings.Setting;
import app.southstar21.extension.instagram.ui.LineIcons;
import app.southstar21.extension.shared.settings.BottomSheet;
import app.southstar21.extension.shared.settings.Fluid;
import app.southstar21.extension.shared.settings.Tr;

/** The "?" after an option's name and the sheet it opens, in the menu and in the studios. */
public final class HelpSheet {
    /** Marks a "?", which keeps working in a row that's off or grey. */
    public static final String TAG = "setting_help";

    private HelpSheet() {
    }

    /** A thin "?" after the name {@code title}. */
    public static View button(Activity activity, Fluid.Palette p, String title, Runnable open) {
        ImageView help = new ImageView(activity);
        help.setImageDrawable(LineIcons.drawable(activity, "help", p.sub, 18));
        help.setScaleType(ImageView.ScaleType.CENTER);
        help.setContentDescription(Tr.f("What %s does", Tr.t(title)));
        help.setTag(TAG);
        help.setOnClickListener(v -> open.run());
        // Pressed, a small circle lights up around the "?", not the button's whole wide box.
        android.graphics.drawable.GradientDrawable dot = new android.graphics.drawable.GradientDrawable();
        dot.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        dot.setColor(0xFFFFFFFF);
        help.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((p.text & 0x00FFFFFF) | 0x24000000), null,
                new android.graphics.drawable.InsetDrawable(dot, dp(activity, 8), dp(activity, 1), dp(activity, 8), dp(activity, 1))));
        LinearLayout.LayoutParams helpLp = new LinearLayout.LayoutParams(dp(activity, 44), dp(activity, 30));
        // Wider than it looks, so the "?" is easy to hit; the icon stays where it was.
        helpLp.setMarginStart(dp(activity, -5));
        help.setLayoutParams(helpLp);
        Fluid.reach(help);
        return help;
    }

    /**
     * Slides up a sheet explaining {@code setting}: its name, a short looping demo of what it
     * changes (the patch's real one, when it has demos) and the explanation.
     */
    public static void show(Activity activity, Fluid.Palette p, PatchSettings patch, Setting setting, String name) {
        LinearLayout sheet = BottomSheet.card(activity, p);
        sheet.addView(BottomSheet.title(activity, p, name));

        View demo = null;
        // A patch with a scene shows it for its own switch too: the whole patch, off and on.
        boolean scenes = patch != null && patch.scene != null;
        try {
            // The ways into this menu are no patch's options.
            demo = CombinedEntryScene.create(activity, setting);
            if (demo == null && patch != null && patch.demo != null && (setting != patch.enabled || scenes)) {
                demo = patch.demo.create(activity, setting);
            }
        } catch (Throwable t) {
            android.util.Log.e(app.southstar21.extension.instagram.InstagramHooks.TAG, "Demo failed", t);
        }
        if (demo != null) {
            boolean drawn = demo instanceof Demo;
            LinearLayout.LayoutParams demoLp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, drawn ? ((Demo) demo).heightDp() : 210));
            demoLp.setMargins(dp(activity, 16), dp(activity, 16), dp(activity, 16), 0);
            sheet.addView(drawn ? rounded(activity, demo) : demo, demoLp);
            String hintText = "Plays on its own. Touch it to try it yourself.";
            if (drawn && setting instanceof BooleanSetting) {
                // Off and On, as the switch would be: the picture follows, and a tap on it flips them.
                Demo scene = (Demo) demo;
                BooleanSetting toggle = (BooleanSetting) setting;
                Fluid.Segmented pick = new Fluid.Segmented(activity, p, new String[]{"Off", "On"}, 1, 36, 14);
                pick.setListener(i -> scene.force(toggle, i == 1));
                scene.setOnToggled(on -> pick.setChosen(on ? 1 : 0, true));
                LinearLayout.LayoutParams pickLp = new LinearLayout.LayoutParams(dp(activity, 190), dp(activity, 36));
                pickLp.gravity = Gravity.CENTER_HORIZONTAL;
                pickLp.topMargin = dp(activity, 14);
                sheet.addView(pick, pickLp);
                hintText = "Pick Off or On, or tap the picture, to compare.";
            } else if (drawn) {
                hintText = setting instanceof IntSetting ? "Plays from the lowest value to the highest."
                        : "Plays on its own.";
            }
            TextView hint = Fluid.text(activity, hintText, 12, p.sub,
                    Typeface.DEFAULT);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(dp(activity, 24), dp(activity, 8), dp(activity, 24), 0);
            sheet.addView(hint);
        }

        TextView body = Fluid.text(activity, setting.help, 15, p.text, Typeface.DEFAULT);
        body.setLineSpacing(0, 1.3f);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        body.setPadding(dp(activity, 28), dp(activity, demo != null ? 14 : 10), dp(activity, 28), 0);
        sheet.addView(body);

        if (setting.places != null && setting.places.length > 0) {
            LinearLayout.LayoutParams placesLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            placesLp.setMargins(dp(activity, 20), dp(activity, 16), dp(activity, 20), 0);
            sheet.addView(new PlaceChips(activity, p, setting.places), placesLp);
        }

        Runnable[] close = new Runnable[1];
        TextView done = Fluid.button(activity, p, "Got it", true, () -> close[0].run());
        LinearLayout.LayoutParams doneLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(activity, 52));
        doneLp.setMargins(dp(activity, 16), dp(activity, 20), dp(activity, 16), 0);
        sheet.addView(done, doneLp);
        close[0] = BottomSheet.present(activity, sheet, p.dark ? 0.45f : 0.3f, p.dark, false, null);
    }

    /** A drawn demo in a frame with the menu's round corners. */
    private static View rounded(Activity activity, View demo) {
        android.widget.FrameLayout frame = new android.widget.FrameLayout(activity);
        float radius = dp(activity, 20);
        frame.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        frame.setClipToOutline(true);
        frame.addView(demo, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        return frame;
    }

    private static int dp(Activity activity, float value) {
        return Fluid.dp(activity, value);
    }
}
