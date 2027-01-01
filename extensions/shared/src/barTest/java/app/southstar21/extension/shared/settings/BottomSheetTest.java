package app.southstar21.extension.shared.settings;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.app.Activity;
import android.view.WindowManager;

import org.junit.Test;

/** A sheet asked for once its screen is gone. */
public class BottomSheetTest {
    @Test
    public void noneOverAnActivityThatIsGone() {
        for (boolean destroyed : new boolean[]{true, false}) {
            int[] dismissed = {0}, gone = {0};
            Runnable close = BottomSheet.present(new Activity() {
                @Override
                public boolean isDestroyed() {
                    return destroyed;
                }

                @Override
                public boolean isFinishing() {
                    return !destroyed;
                }
            }, null, 0.3f, false, false, () -> dismissed[0]++, () -> gone[0]++);
            close.run();
            assertEquals(0, dismissed[0]);
            assertEquals(1, gone[0]);
        }
    }

    @Test
    public void itsWindowGoesAwayAsItOpens() {
        assertFalse(BottomSheet.opens(() -> {
            throw new WindowManager.BadTokenException();
        }));
        assertTrue(BottomSheet.opens(() -> {
        }));
    }
}
