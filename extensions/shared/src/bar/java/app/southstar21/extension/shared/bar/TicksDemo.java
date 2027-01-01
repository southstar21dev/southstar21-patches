package app.southstar21.extension.shared.bar;

import android.annotation.SuppressLint;
import android.app.Activity;

import java.util.Collections;

/**
 * {@link BarSettings#HAPTICS}: the selection is dragged along the bar. On, the phone shakes a little where it
 * would tick. The phone in the hand doesn't: nobody asked it to by opening a sheet.
 */
@SuppressLint("ViewConstructor")
final class TicksDemo extends OptionDemo {
    private static final long PRESS = 250, DRAG = 700, MOVE = 1100, LET_GO = 2200, LENGTH = 2800;
    private static final long SHAKE = 170;
    private static final int TABS = 5;

    private final BarDemo bar;
    private final DemoScreen screen;
    private int step, over = -1;
    private long tickAt = -1, before;
    private float strength;

    TicksDemo(Activity activity, boolean dark) {
        super(activity, dark);
        bar = new BarDemo(activity, new DemoPage(activity, dark), dark,
                new DemoStyles(Collections.emptyMap(), Collections.singletonMap(BarSettings.HAPTICS.key, 0)));
        screen = new DemoScreen(activity, dark);
        screen.fill(bar.view());
        picture(screen);
    }

    @Override
    protected long length() {
        return LENGTH;
    }

    @Override
    protected long still() {
        return DRAG + MOVE / 2;
    }

    @Override
    protected void show(long at, boolean on, boolean first) {
        if (at < before) {
            step = 0;
            tickAt = -1;
        }
        before = at;
        // There with it off, back with it on: each starts where the other ended.
        float from = bar.tabX(on ? TABS - 1 : 0), to = bar.tabX(on ? 0 : TABS - 1);
        if (Float.isNaN(from) || Float.isNaN(to)) {
            bar.moved();
            return;
        }
        float t = part(at, DRAG, MOVE), x = from + (to - from) * t * t * (3 - 2 * t);
        if (step == 0 && at >= PRESS) {
            step = 1;
            over = nearest(from);
            bar.press(from);
        }
        if (step == 1) {
            if (at >= DRAG) bar.drag(x);
            int now = nearest(x);
            if (now != over) {
                over = now;
                tick(at, 1f);
            }
            if (at >= LET_GO) {
                step = 2;
                bar.letGo(to);
                // The southstar21 style doesn't tick as it is let go.
                if (!BarStyle.get().southstar21) tick(at, 1.6f);
            }
        }
        long age = at - tickAt;
        boolean shakes = on && tickAt >= 0 && age < SHAKE;
        float gone = age / (float) SHAKE;
        screen.setTranslationX(!shakes ? 0f : strength * 2.2f * density * (1f - gone) * (float) Math.sin(gone * 4 * Math.PI));
        bar.moved();
    }

    private void tick(long at, float strength) {
        tickAt = at;
        this.strength = strength;
    }

    private int nearest(float x) {
        int found = 0;
        for (int i = 1; i < TABS; i++) {
            if (Math.abs(bar.tabX(i) - x) < Math.abs(bar.tabX(found) - x)) found = i;
        }
        return found;
    }
}
