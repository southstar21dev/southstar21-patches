package app.southstar21.extension.instagram.liquidglass;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Our lift next to HushGram's on the same view, frame by frame, whichever of the two runs first. */
public class SharedLiftTest {
    private static final int FRAMES = 60;

    /** One view: its scroll and translation, and what each side remembers having written. */
    private static final class Reel {
        int scroll, up;
        Integer theirScroll, theirUp;
        int ourScroll, ourUp;
        /** Whether its translation is the one too small to see that ReelsBlur puts there. */
        boolean marked;

        int total() {
            return scroll + up;
        }

        /** HushGram 0.0.27's ReelLift.lift: scrolls as far as there is room, translates by the rest. */
        void hushGram(int by, int room) {
            int s = Math.min(by, room);
            if (theirScroll == null ? scroll != 0 : scroll != theirScroll) theirScroll = null;
            else {
                theirScroll = s == 0 ? null : (Integer) s;
                scroll = s;
            }
            int rest = by - (theirScroll == null ? 0 : s);
            if (marked || (theirUp == null ? up != 0 : up != theirUp)) theirUp = null;
            else {
                theirUp = rest == 0 ? null : (Integer) rest;
                up = rest;
            }
        }

        /** ReelsBlur.holdCaption: all of it by scroll, with HushGram kept off. */
        void caption(int need) {
            if (need <= 0) {
                if (ourScroll != 0 && ourScroll == scroll) scroll = 0;
                ourScroll = 0;
                marked = false;
                return;
            }
            up = 0;
            marked = true;
            ourScroll = scroll = need;
        }

        /** As it was up to v1.10.0-dev.1: only what HushGram's lift left short. */
        void captionShared(int need) {
            int ours = ourScroll == scroll ? ourScroll : 0;
            int own = SharedLift.own(need, total(), ours);
            if (own != ours) scroll = own;
            ourScroll = own;
        }

        void seekBar(int need) {
            int ours = ourUp == up ? ourUp : 0;
            int own = SharedLift.own(need, total(), ours);
            if (own != ours) up = own;
            ourUp = own;
        }

        /** What the lift did before: the scroll it needs, going by where the view shows. */
        void captionBefore(int need) {
            scroll = Math.max(0, need - up);
        }
    }

    private interface Side {
        void run(Reel reel);
    }

    /** Runs both for a while and returns how many of the last frames showed it somewhere else. */
    private static int moves(Reel reel, Side ours, int by, int room, boolean oursFirst) {
        int moves = 0;
        int last = 0;
        for (int i = 0; i < FRAMES; i++) {
            if (oursFirst) ours.run(reel);
            reel.hushGram(by, room);
            if (!oursFirst) ours.run(reel);
            if (i > 5 && reel.total() != last) moves++;
            last = reel.total();
        }
        return moves;
    }

    @Test
    public void settlesAndIsNeverLiftedTwice() {
        for (int by : new int[]{0, 150, 240}) {
            for (int need = 0; need <= 400; need += 20) {
                for (int room : new int[]{0, 60, 2000}) {
                    for (boolean first : new boolean[]{true, false}) {
                        int n = need;
                        String at = "need " + need + ", theirs " + by + ", room " + room + ", ours first " + first;
                        Reel caption = new Reel();
                        assertEquals(at, 0, moves(caption, r -> r.caption(n), by, room, first));
                        assertEquals(at, need > 0 ? need : by, caption.total());
                        Reel seekBar = new Reel();
                        assertEquals(at, 0, moves(seekBar, r -> r.seekBar(n), by, room, first));
                        // With ours there first and no room to scroll, HushGram leaves it at ours.
                        assertTrue(at, seekBar.total() >= need && seekBar.total() <= Math.max(need, by));
                    }
                }
            }
        }
    }

    /**
     * What #193 shows: a photo or a wide video, whose lowest row needs less of a lift than HushGram's,
     * jumped up and down, and the seek bar was lifted twice.
     */
    @Test
    public void theLiftBeforeJumpedWhereLessWasNeeded() {
        for (boolean first : new boolean[]{true, false}) {
            assertTrue(moves(new Reel(), r -> r.captionBefore(180), 240, 2000, first) > 20);
            Reel seekBar = new Reel();
            moves(seekBar, r -> r.up = 240, 240, 2000, first);
            assertEquals(480, seekBar.total());
        }
    }

    /**
     * #246: HushGram moves the caption's host by what it can't scroll, and Litho leaves the rows it
     * places meanwhile down by that much. With the caption held here it's never moved in a frame.
     */
    @Test
    public void theCaptionIsNeverMovedOnlyScrolled() {
        for (boolean first : new boolean[]{true, false}) {
            Reel before = new Reel();
            moves(before, r -> r.captionShared(291), 273, 18, first);
            assertTrue(before.up > 0);
            Reel now = new Reel();
            for (int i = 0; i < FRAMES; i++) {
                if (first) now.caption(291);
                now.hushGram(273, 18);
                if (!first) now.caption(291);
                assertEquals(0, now.up);
                assertEquals(291, now.scroll);
            }
        }
    }

    /**
     * A reel opening from a profile (#251): Litho moves the seek bar's frame to its new place, counting
     * our lift of its host, and that move is put back at 0 each frame. Read as part of the lift, it asked
     * for the whole lift again every frame, and the seek bar flew off the top.
     */
    @Test
    public void lithosMoveIsNoPartOfTheLift() {
        for (boolean counted : new boolean[]{true, false}) {
            int up = 0;
            for (int i = 0; i < FRAMES; i++) {
                int litho = up;
                up = SharedLift.own(240, counted ? up - litho : up, up);
            }
            assertEquals(counted ? 240 * FRAMES : 240, up);
        }
    }

    @Test
    public void aloneItLiftsByAllOfIt() {
        assertEquals(240, SharedLift.own(240, 0, 0));
        assertEquals(240, SharedLift.own(240, 200, 200));
        assertEquals(0, SharedLift.own(0, 200, 200));
    }
}
