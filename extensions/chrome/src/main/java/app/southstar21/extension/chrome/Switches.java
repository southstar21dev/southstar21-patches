package app.southstar21.extension.chrome;

import java.util.Arrays;

/**
 * What Chrome is started with besides its own switches. On most phones it hands a web page to Android in several
 * layers, and the surface a copy for the glass is made of stays empty: the bar had nothing to show and was opaque.
 * Without that feature a page is one picture in that surface, as on phones that can't do layers.
 */
final class Switches {
    private static final String OFF = "--disable-features=", LAYERS = "AndroidSurfaceControl";

    private Switches() {
    }

    /** @param theirs the program's name and the switches after it, or null for none */
    static String[] withoutLayers(String[] theirs) {
        if (theirs == null || theirs.length == 0) return new String[]{"", OFF + LAYERS};
        String[] all = theirs.clone();
        // Of a switch that is there twice only the last counts.
        for (int i = all.length - 1; i > 0; i--) {
            if (all[i] == null || !all[i].startsWith(OFF)) continue;
            all[i] += (all[i].length() > OFF.length() ? "," : "") + LAYERS;
            return all;
        }
        // Right after the name: what follows a lone "--" isn't a switch any more.
        all = Arrays.copyOf(all, all.length + 1);
        System.arraycopy(theirs, 1, all, 2, theirs.length - 1);
        all[1] = OFF + LAYERS;
        return all;
    }
}
