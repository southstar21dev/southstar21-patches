package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** Which space in the player's top row the speed button takes the place of. */
public class PlaybackSpeedRowTest {
    /** The row after the speed button: b button, s space, w the switch, in capitals while hidden. */
    private static int slot(String row) {
        int n = row.length();
        boolean[] spaces = new boolean[n], shown = new boolean[n], fills = new boolean[n];
        for (int i = 0; i < n; i++) {
            char c = Character.toLowerCase(row.charAt(i));
            spaces[i] = c == 's';
            fills[i] = c == 'w';
            shown[i] = Character.isLowerCase(row.charAt(i));
        }
        return PlaybackSpeed.slot(spaces, shown, fills, 0);
    }

    @Test
    public void takesTheSpaceNextToIt() {
        assertEquals(0, slot("sSwbBb"));
        assertEquals(0, slot("sswbbb"));
    }

    @Test
    public void looksPastMorphesHiddenSoundproofButton() {
        assertEquals(1, slot("BsSwbBb"));
        assertEquals(1, slot("Bsswbbb"));
    }

    @Test
    public void takesTheAskSpaceWhileTheSoundproofButtonShows() {
        assertEquals(2, slot("bSswbbb"));
        assertEquals(-1, slot("bSSwbBb"));
    }

    @Test
    public void leavesWhatComesAfterTheSwitch() {
        assertEquals(-1, slot("Swsb"));
        assertEquals(-1, slot(""));
    }
}
