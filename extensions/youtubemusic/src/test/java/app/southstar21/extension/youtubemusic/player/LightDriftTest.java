package app.southstar21.extension.youtubemusic.player;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import java.util.Arrays;

public class LightDriftTest {
    @Test
    public void itComesAndGoesWithoutAJump() {
        assertEquals(0f, LightDrift.ease(-1f), 0f);
        assertEquals(0.5f, LightDrift.ease(0.5f), 0.001f);
        assertEquals(1f, LightDrift.ease(2f), 0f);
        float before = 0f;
        for (int i = 1; i <= 36; i++) {
            float now = LightDrift.ease(i / 36f);
            assertTrue(now >= before && now - before < 0.05f);
            before = now;
        }
    }

    private static final int FULL = LightDrift.SIZE;

    private static void run(LightDrift drift, boolean playing, float seconds) {
        for (float t = 0; t < seconds; t += 1f / 30f) drift.step(playing, 1f / 30f);
    }

    @Test
    public void comesToRestWhenPaused() {
        LightDrift drift = new LightDrift();
        assertFalse(drift.moving());
        run(drift, true, 3f);
        assertTrue(drift.moving());
        run(drift, false, 2f);
        assertFalse(drift.moving());
        float rest = drift.time();
        run(drift, false, 5f);
        assertEquals(rest, drift.time(), 0f);
    }

    @Test
    public void startsOverWithoutAJump() {
        LightDrift drift = new LightDrift();
        run(drift, true, 2f);
        float before = drift.time(), angle = 0f, x = 0f, y = 0f, scale = 1f;
        while (drift.time() >= before) {
            before = drift.time();
            angle = drift.angle(0);
            x = drift.x(1);
            y = drift.y(1);
            scale = drift.scale(1);
            drift.step(true, 1f / 30f);
        }
        float turned = Math.abs(drift.angle(0) - angle) % 360f;
        assertTrue(Math.min(turned, 360f - turned) < 1f);
        assertEquals(x, drift.x(1), 0.01f);
        assertEquals(y, drift.y(1), 0.01f);
        assertEquals(scale, drift.scale(1), 0.01f);
    }

    @Test
    public void aLongFrameIsOneShortStep() {
        LightDrift drift = new LightDrift();
        run(drift, true, 3f);
        float before = drift.time();
        drift.step(true, 20f);
        assertEquals(before + 0.1f, drift.time(), 0.01f);
    }

    @Test
    public void takesEachPartsOwnColor() {
        int size = 40;
        int[] pixels = new int[size * size];
        for (int i = 0; i < pixels.length; i++) pixels[i] = i % size < size / 2 ? 0xFFC80000 : 0xFF0000C8;
        int[] colors = LightDrift.colors(pixels, size);
        assertTrue((colors[0] >> 16 & 0xFF) > 150 && (colors[0] & 0xFF) < 20);
        assertTrue((colors[LightDrift.GRID - 1] & 0xFF) > 150 && (colors[LightDrift.GRID - 1] >> 16 & 0xFF) < 20);
    }

    @Test
    public void isNeverBlackNorWhite() {
        assertEquals(0xFFC8C8C8, LightDrift.lit(255, 255, 255));
        int dark = LightDrift.lit(10, 4, 4);
        assertEquals(90, dark >> 16 & 0xFF);
        // All black: no color to bring out.
        assertEquals(0xFF000000, LightDrift.lit(0, 0, 0));
    }

    @Test
    public void fadesToNothingBeforeItsEdge() {
        int[] colors = new int[LightDrift.GRID * LightDrift.GRID];
        Arrays.fill(colors, 0xFF804020);
        int[] picture = LightDrift.picture(colors);
        for (int i = 0; i < FULL; i++) {
            assertEquals(0, picture[i] >>> 24);
            assertEquals(0, picture[i * FULL] >>> 24);
            assertEquals(0, picture[i * FULL + FULL - 1] >>> 24);
            assertEquals(0, picture[(FULL - 1) * FULL + i] >>> 24);
        }
        int middle = picture[FULL / 2 * FULL + FULL / 2];
        assertTrue(middle >>> 24 > 240);
        assertEquals(0x804020, middle & 0xFFFFFF);
    }
}
