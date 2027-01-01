package app.southstar21.extension.shared.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.MotionEvent;

import org.junit.After;
import org.junit.Test;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.Errors;

/** An error in what we do with a touch: the app still gets it, once. */
public class GlassTouchRouterTest {
    /** Everything of its own fails. */
    private static final class Failing extends GlassTouchRouter<GlassTouchRouter.Lens> {
        Failing(Dispatch original) {
            super(original, (Lens) Proxy.newProxyInstance(Lens.class.getClassLoader(), new Class<?>[]{Lens.class},
                    (proxy, method, args) -> method.getReturnType() == boolean.class ? false : null));
        }

        @Override
        protected void onTouch(MotionEvent event) {
            throw new IllegalStateException();
        }

        @Override
        protected void onGestureStart(MotionEvent event) {
            throw new IllegalStateException();
        }

        @Override
        protected boolean takeTap(MotionEvent up) {
            throw new IllegalStateException();
        }
    }

    private final List<String> told = new ArrayList<>();

    @After
    public void putBack() {
        Errors.to(null);
    }

    /** Its kind is always a finger going down here. */
    private static MotionEvent event() throws Exception {
        java.lang.reflect.Constructor<MotionEvent> make = MotionEvent.class.getDeclaredConstructor();
        make.setAccessible(true);
        return make.newInstance();
    }

    @Test
    public void theAppGetsTheTouchOnce() throws Exception {
        Errors.to((what, t) -> told.add(what));
        int[] dispatched = {0};
        Failing router = new Failing(event -> {
            dispatched[0]++;
            return true;
        });
        MotionEvent event = event();
        assertTrue(router.dispatchTouchEvent(event));
        assertTrue(router.dispatchTouchEvent(event));
        assertEquals(2, dispatched[0]);
        assertFalse(router.taken(event));
        // Told once, not with every touch.
        assertEquals(1, told.size());
    }

    @Test(expected = ArithmeticException.class)
    public void theAppsOwnErrorsStayIts() throws Exception {
        new Failing(event -> {
            throw new ArithmeticException();
        }).dispatchTouchEvent(event());
    }
}
