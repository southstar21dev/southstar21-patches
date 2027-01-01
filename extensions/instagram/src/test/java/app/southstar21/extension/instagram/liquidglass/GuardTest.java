package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Canvas;
import android.graphics.ColorFilter;

import app.southstar21.extension.shared.Errors;

import org.junit.Test;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/** The bar's parts made without a constructor have nothing in them: whatever Android calls on them throws. */
public class GuardTest {
    private final List<Throwable> told = new ArrayList<>();
    private Guard guard = new Guard(told::add);

    @Test
    public void onlyTheFirstErrorIsTold() {
        guard.caught(new NoSuchFieldError("first"));
        guard.caught(new IllegalStateException("second"));
        assertTrue(guard.broken());
        assertEquals("first", told.get(0).getMessage());
        assertEquals(1, told.size());
    }

    @Test
    public void whatWasSavedOnTheCanvasIsRestored() {
        int[] depth = {5};
        Canvas canvas = new Canvas() {
            @Override
            public int getSaveCount() {
                return depth[0];
            }

            @Override
            public void restoreToCount(int to) {
                depth[0] = to;
            }
        };
        guard.caught(new IllegalStateException(), canvas, 2);
        assertEquals(2, depth[0]);
    }

    @Test
    public void noTouchOfTheLensThrows() throws Exception {
        LiquidGlassLens lens = empty(LiquidGlassLens.class);
        ends(lens, () -> assertFalse(lens.onTouchEvent(null)));
        ends(lens, () -> lens.beginPress(1f));
        ends(lens, () -> lens.dragTo(1f));
        ends(lens, () -> lens.endDrag(1f));
        ends(lens, lens::release);
        ends(lens, () -> lens.onContentScroll(1f));
        // The tap then goes to Instagram as it is.
        ends(lens, () -> assertFalse(lens.deferTapOnOtherTab()));
        assertFalse(lens.claimedDown());
    }

    @Test
    public void theGlassDoesNotThrowWhileDrawing() throws Exception {
        LiquidGlassDrawable glass = empty(LiquidGlassDrawable.class);
        glass.guard = guard;
        glass.draw(new Canvas());
        glass.draw(new Canvas());
        assertEquals(1, told.size());
    }

    @Test
    public void theEdgeBlurDoesNotThrowWhileDrawing() throws Exception {
        EdgeBlurView edge = empty(BrokenEdge.class);
        edge.guard = guard;
        Canvas canvas = new Canvas();
        edge.onDraw(canvas);
        edge.onDraw(canvas);
        assertEquals(1, told.size());
    }

    @Test
    public void aFrameOfTheBarThatFailsIsStillDrawn() throws Exception {
        LiquidGlassController controller = empty(LiquidGlassController.class);
        Field field = LiquidGlassController.class.getDeclaredField("guard");
        field.setAccessible(true);
        field.set(controller, guard);
        assertTrue(controller.onPreDraw());
        assertTrue(controller.onPreDraw());
        assertEquals(1, told.size());
    }

    @Test
    public void aDrawableOnInstagramsViewsDrawsPlainAfterAnError() {
        List<String> stopped = new ArrayList<>();
        int[] drawn = {0, 0};
        GuardedDrawable drawable = new GuardedDrawable() {
            @Override
            String part() {
                return "part";
            }

            @Override
            void drawNow(Canvas canvas) {
                drawn[0]++;
                throw new IllegalStateException();
            }

            @Override
            void drawPlain(Canvas canvas) {
                drawn[1]++;
                throw new IllegalStateException();
            }

            @Override
            public void setAlpha(int alpha) {
            }

            @Override
            public void setColorFilter(ColorFilter filter) {
            }

            @Override
            public int getOpacity() {
                return 0;
            }
        };
        Errors.to((what, t) -> stopped.add(what));
        try {
            drawable.draw(new Canvas());
            drawable.draw(new Canvas());
        } finally {
            Errors.to(null);
        }
        assertEquals(1, drawn[0]);
        assertEquals(2, drawn[1]);
        assertEquals(java.util.Collections.singletonList("Liquid Glass: part"), stopped);
        assertTrue(drawable.broken());
    }

    private static final class BrokenEdge extends EdgeBlurView {
        BrokenEdge() {
            super(null, 1f);
        }

        @Override
        void drawNow(Canvas canvas) {
            throw new IllegalStateException();
        }
    }

    private void ends(LiquidGlassLens lens, Runnable call) {
        told.clear();
        lens.guard = guard = new Guard(told::add);
        call.run();
        assertTrue(guard.broken());
        call.run();
        assertEquals(1, told.size());
    }

    @SuppressWarnings("unchecked")
    private static <T> T empty(Class<T> type) throws Exception {
        Class<?> unsafe = Class.forName("sun.misc.Unsafe");
        Field field = unsafe.getDeclaredField("theUnsafe");
        field.setAccessible(true);
        return (T) unsafe.getMethod("allocateInstance", Class.class).invoke(field.get(null), type);
    }
}
