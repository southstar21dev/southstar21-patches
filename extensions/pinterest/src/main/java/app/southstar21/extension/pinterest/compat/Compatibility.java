package app.southstar21.extension.pinterest.compat;

import java.util.ArrayList;
import java.util.List;

import app.southstar21.extension.shared.bar.BarSettings;
import app.southstar21.extension.shared.compat.PatchSets;
import app.southstar21.extension.shared.menu.Overlap;
import app.southstar21.extension.shared.menu.Partner;

/** Where other patches do something to the navigation bar too, and what comes of it. */
public final class Compatibility {
    /** Which of {@link PatchSets} are for Pinterest. */
    public static final String APP = "pinterest";

    private Compatibility() {
    }

    /** Listed with or without the others in this app. */
    public static List<Overlap> overlaps() {
        List<Overlap> all = new ArrayList<>();
        hides(all, Partner.HUSH_PINTEREST, "Hide navigation buttons"); // i18n: skip
        hides(all, Partner.BROWZOMJE, "Hide Create nav button", "Hide Notifications nav button", "Hide Search nav button"); // i18n: skip
        // A patch without a setting: it's there or it isn't.
        boolean glass = PatchSets.installed(APP, Partner.WAGG), ours = BarSettings.ON.get();
        all.add(new Overlap("Glass navigation bar",
                "Puts glass on Pinterest's own bar, which this bar takes the place of. It still copies the screen many "
                        + "times a second for that, which can slow Pinterest down. Leave it out the next time you patch "
                        + "Pinterest.")
                .where(Partner.WAGG)
                .state(glass && ours ? Overlap.State.SETTLED : Overlap.State.CLEAR, !glass ? "Not in this build"
                        : ours ? "Hidden under this bar" : "Visible, because this bar is off"));
        // A switch in their settings, off at first: its glass is on Pinterest's bar, out of sight under this one.
        boolean theirs = PatchSets.installed(APP, Partner.BROWZOMJE);
        all.add(new Overlap("Liquid glass navigation", "Puts glass on Pinterest's own bar, which this bar takes the place of.")
                .from(Partner.BROWZOMJE)
                .state(theirs && ours ? Overlap.State.SETTLED : Overlap.State.CLEAR,
                        !theirs ? "Not in this build" : ours ? "Without effect on this bar" : "Works together"));
        return all;
    }

    private static void hides(List<Overlap> all, String set, String... names) {
        boolean there = PatchSets.installed(APP, set);
        for (String name : names) {
            all.add(new Overlap(name, "This bar leaves out the same buttons.").from(set)
                    .state(there ? Overlap.State.SETTLED : Overlap.State.CLEAR, there ? "Followed" : "Not in this build"));
        }
    }
}
