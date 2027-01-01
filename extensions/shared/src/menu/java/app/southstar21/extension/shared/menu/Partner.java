package app.southstar21.extension.shared.menu;

import android.app.Activity;

import java.util.function.BooleanSupplier;
import java.util.function.Predicate;

/**
 * Another patch set people put in this app: its row under Compatibility and its page there. An app names
 * those it was tested with; {@link Overlap}s of others get a page of their own by where they are.
 */
public final class Partner {
    /** As it calls itself; an overlap's {@code where} starts with it. */
    final String name;
    final int color;
    BooleanSupplier installed;
    Predicate<Activity> opens;

    private Partner(String name, int color) {
        this.name = name;
        this.color = color;
    }

    /** By name; one in PatchSets has its color from there. */
    public static Partner of(String name) {
        return new Partner(name, 0xFF6E7A99);
    }

    public static final String MORPHE = "Morphe", PIKO = "Piko", BINOCULARS = "bin0culars", WAGG = "Wagg13Patch", // i18n: skip
            X_SWIPE = "X Swipe Patches", HUSH_PINTEREST = "HushPinterest", BROWZOMJE = "browzomje Patches", // i18n: skip
            OTHER = "Other patches";

    /** Whether it's in this app. Without one, what PatchSets tells; it is where that knows nothing. */
    public Partner installed(BooleanSupplier installed) {
        this.installed = installed;
        return this;
    }

    /** Opens its settings; false when it couldn't. */
    public Partner opens(Predicate<Activity> opens) {
        this.opens = opens;
        return this;
    }
}
