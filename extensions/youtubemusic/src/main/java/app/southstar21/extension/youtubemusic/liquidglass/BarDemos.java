package app.southstar21.extension.youtubemusic.liquidglass;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;

import app.southstar21.extension.shared.bar.OptionDemo;

/**
 * The moving pictures of the two switches that change the bar's shape in every style: the bar and the docked
 * player as they are set now ({@link LookStage}), going over to the switch turned on and back.
 */
@SuppressLint("ViewConstructor")
public final class BarDemos extends OptionDemo {
    private static final long LENGTH = 2400, MOVE = 700;
    private static final PathInterpolator EASE = new PathInterpolator(0.3f, 0f, 0.1f, 1f);
    /** Few buttons: a bar with all of them is as good as full. */
    private static final int FEW = 3;

    private final LookStage stage;
    private final boolean fits;

    /** "Fit the bar to its buttons". */
    public static BarDemos fit(Activity activity) {
        return new BarDemos(activity, true);
    }

    /** "Album art in the song bar". */
    public static BarDemos songArt(Activity activity) {
        return new BarDemos(activity, false);
    }

    private BarDemos(Activity activity, boolean fits) {
        super(activity, true);
        this.fits = fits;
        BarStyles.style();
        stage = new LookStage(activity, LookStage.STORED, NavbarStyle.flat());
        if (fits) stage.tabs(FEW);
        picture(new Scaled(activity, stage));
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return MOVE;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        float moved = first ? 1f : EASE.getInterpolation(part(at, 0, MOVE));
        float amount = on ? moved : 1f - moved;
        if (fits) stage.fit(amount);
        else stage.artInSong(amount);
    }

    /** The stage as wide as a phone's screen, drawn as small as there's room. */
    private static final class Scaled extends FrameLayout {
        private static final int WIDTH_DP = 430, HEIGHT_DP = 236;
        private final LookStage stage;

        Scaled(Activity activity, LookStage stage) {
            super(activity);
            this.stage = stage;
            setClipChildren(false);
            stage.setPivotX(0f);
            stage.setPivotY(0f);
            addView(stage);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int width = MeasureSpec.getSize(widthSpec), height = MeasureSpec.getSize(heightSpec);
            float density = getResources().getDisplayMetrics().density;
            float scale = Math.min(width / (WIDTH_DP * density), height / (HEIGHT_DP * density));
            stage.setScaleX(scale);
            stage.setScaleY(scale);
            stage.measure(MeasureSpec.makeMeasureSpec(Math.round(WIDTH_DP * density), MeasureSpec.EXACTLY),
                    MeasureSpec.makeMeasureSpec(Math.round(HEIGHT_DP * density), MeasureSpec.EXACTLY));
            setMeasuredDimension(width, height);
        }

        @Override
        protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int x = Math.round((right - left - stage.getMeasuredWidth() * stage.getScaleX()) / 2f);
            int y = Math.round((bottom - top - stage.getMeasuredHeight() * stage.getScaleY()) / 2f);
            stage.layout(x, y, x + stage.getMeasuredWidth(), y + stage.getMeasuredHeight());
        }
    }
}
