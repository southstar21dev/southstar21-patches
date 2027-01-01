package app.southstar21.extension.shared.bar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import app.southstar21.extension.shared.liquidglass.GlassShaders;

/** The glass around the bar and its button is made of the bar's own by swapping its shape. */
public class GlassShaderTest {
    @Test
    public void bothAreTheSameGlass() {
        String alone = GlassDrawable.GLASS_SHADER, beside = GlassDrawable.GLASS_SHADER_BESIDE;
        assertTrue(alone.contains(GlassShaders.SD_ROUND_RECT));
        assertFalse(beside.contains(GlassShaders.SD_ROUND_RECT));
        assertTrue(beside.contains("float goo("));
        assertEquals(alone.substring(alone.indexOf("float bendProfile")), beside.substring(beside.indexOf("float bendProfile")));
    }

    @Test
    public void theFlatMiddleIsSampledOnce() {
        for (String shader : new String[]{GlassDrawable.GLASS_SHADER, GlassDrawable.GLASS_SHADER_BESIDE}) {
            String main = shader.substring(shader.indexOf("half4 main("));
            int rim = main.indexOf("if (t > 0.0) {");
            assertEquals(1, count(main.substring(0, rim), "content.eval("));
            String after = main.substring(main.indexOf('}', rim));
            assertEquals(0, count(after, "content.eval("));
        }
    }

    private static int count(String in, String what) {
        return in.split(java.util.regex.Pattern.quote(what), -1).length - 1;
    }
}
