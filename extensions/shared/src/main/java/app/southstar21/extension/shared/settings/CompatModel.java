package app.southstar21.extension.shared.settings;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import app.southstar21.extension.shared.compat.PatchSet;
import app.southstar21.extension.shared.compat.PatchSets;

/**
 * What a Compatibility page knows, apart from how it's drawn: the other patch sets, what each does that
 * these patches do too, and whose setting the user picked to keep. The same states as Instagram's page.
 */
public final class CompatModel {
    /** Whose setting stays. */
    public enum Side { NONE, THEIRS, OURS }

    /** Where the picks to keep theirs are remembered. */
    public static final String KEPT_KEY = "compat_kept_theirs";

    private static final int INDIGO = 0xFF5E5CE6;

    /** Something another patch set does that these do too. */
    public static final class Entry {
        final String key;
        /** Their setting, as their settings name it. */
        final String theirs;
        /** Ours, as this menu names it. */
        final String ours;
        /** What happens with both on. */
        final String what;
        String topic, icon = "tabs", state, where;
        int color = INDIGO;
        boolean clashing, settled, restart, turnsOursOff;
        Runnable theirsOff, theirsOn, oursOff, oursOn;
        /** What keeping theirs does to ours, when it isn't pausing: already in the menu's language. */
        String keepTheirs;

        public Entry(String key, String theirs, String ours, String what) {
            this.key = key;
            this.theirs = theirs;
            this.ours = ours;
            this.what = what;
            this.topic = theirs;
        }

        /** What both change, in a word or two, with the line icon and color of its tile. */
        public Entry topic(String topic, String icon, int color) {
            if (topic != null) this.topic = topic;
            if (icon != null) this.icon = icon;
            if (color != 0) this.color = color;
            return this;
        }

        /** Where their setting is, and a few words on how it stands. */
        public Entry at(String where, String state) {
            this.where = where;
            this.state = state;
            return this;
        }

        /** Both are on now and get in each other's way. */
        public Entry clashing(boolean clashing) {
            this.clashing = clashing;
            return this;
        }

        /** Theirs is on and changes something here, or is changed by ours, with nothing to pick. */
        public Entry settled(boolean settled) {
            this.settled = settled;
            return this;
        }

        /**
         * How keeping ours turns theirs off, and how that's put back; either may be null when it can't be done
         * from here.
         */
        public Entry theirs(Runnable off, Runnable on, boolean restart) {
            this.theirsOff = off;
            this.theirsOn = on;
            this.restart = restart;
            return this;
        }

        /**
         * For what doesn't stand down by itself: how keeping theirs turns ours off and back on, and the line
         * that says so.
         */
        public Entry ours(Runnable off, Runnable on, String line) {
            this.oursOff = off;
            this.oursOn = on;
            this.keepTheirs = line;
            this.turnsOursOff = true;
            return this;
        }

        /** For what can both stay on: the line that says so. */
        public Entry both(String line) {
            ours(() -> { }, () -> { }, line);
            this.turnsOursOff = false;
            return this;
        }

        public boolean isClashing() {
            return clashing;
        }

        public String theirs() {
            return theirs;
        }
    }

    /** Another patch set, its row on the first page and its own page. */
    public static final class Partner {
        final String name;
        int color;
        final List<Entry> entries;
        boolean installed = true;
        /** What's known about it and its developer; null for "Other patches". */
        PatchSet set;
        /** On the menu's first page also while it isn't in this app. */
        boolean first = true;
        /** Opens its settings; false when it couldn't. Null when there is no way from here. */
        java.util.function.Predicate<android.app.Activity> open;

        public Partner(String name, int color, List<Entry> entries) {
            this.name = name;
            this.color = color;
            this.entries = entries;
        }

        public Partner installed(boolean installed) {
            this.installed = installed;
            return this;
        }

        /** Off for one that's on the menu's first page only while it's in this app. */
        public Partner first(boolean first) {
            this.first = first;
            return this;
        }

        /** Its developer, versions and patches; the color is the set's then. */
        Partner set(PatchSet set) {
            this.set = set;
            this.color = set.color;
            return this;
        }

        public Partner opens(java.util.function.Predicate<android.app.Activity> open) {
            this.open = open;
            return this;
        }

        public String name() {
            return name;
        }

        /** Whether it has a row on the menu's first page, not only on the page of all developers. */
        public boolean onFirstPage() {
            return first || installed;
        }
    }

    /** {@code named}, each with what's known about its developer, then everyone else's patches for {@code app}. */
    public static List<Partner> all(String app, List<Partner> named) {
        List<Partner> all = new ArrayList<>(named);
        for (PatchSet set : PatchSets.of(app)) {
            Partner known = null;
            for (Partner one : named) if (one.name.equals(set.name)) known = one;
            if (known == null) {
                known = new Partner(set.name, set.color, new ArrayList<>()).installed(set.installed()).first(false);
                all.add(known);
            }
            known.set(set);
        }
        return all;
    }

    /** Picks made since the app started: they show as picked until the restart. */
    private static final Map<String, Side> picked = new HashMap<>();
    /** The entries picked, as they were when picked, so they stay listed after their setting goes off. */
    private static final Map<String, Entry> pickedEntries = new HashMap<>();

    private CompatModel() {
    }

    private static String id(Partner partner, Entry entry) {
        return partner.name + "|" + entry.key;
    }

    /** The overlaps: what clashes now, plus what was picked since the app started. None without the partner. */
    public static List<Entry> overlaps(Partner partner) {
        List<Entry> list = new ArrayList<>();
        if (!partner.installed) return list;
        for (Entry entry : partner.entries) {
            Entry before = pickedEntries.get(id(partner, entry));
            if (entry.clashing) list.add(entry);
            else if (before != null) list.add(before);
        }
        return list;
    }

    /** Whose setting {@code entry} keeps: picked since the start, or theirs kept before. */
    public static Side side(Partner partner, Entry entry, Set<String> kept) {
        String id = id(partner, entry);
        Side now = picked.get(id);
        if (now != null) {
            // The one that was turned off is on again since: it's to pick again.
            Entry current = current(partner, entry.key);
            boolean again = current != null && current.clashing && (now == Side.OURS || current.turnsOursOff);
            return again ? Side.NONE : now;
        }
        if (!kept.contains(id)) return Side.NONE;
        // Keeping theirs turned ours off. Both clash, so ours was turned on again since.
        return entry.clashing && entry.turnsOursOff ? Side.NONE : Side.THEIRS;
    }

    private static Entry current(Partner partner, String key) {
        for (Entry entry : partner.entries) if (entry.key.equals(key)) return entry;
        return null;
    }

    /** How many overlaps have no pick yet. */
    public static int toPick(Partner partner, Set<String> kept) {
        int n = 0;
        for (Entry entry : overlaps(partner)) if (side(partner, entry, kept) == Side.NONE) n++;
        return n;
    }

    /** What a pick came to. */
    public static final class Result {
        /** False when it can't be done from here: nothing changed. */
        public final boolean done;
        /** A change to theirs that counts after a restart was made or taken back. */
        public final boolean restartNeeded, restartDropped;

        Result(boolean done, boolean restartNeeded, boolean restartDropped) {
            this.done = done;
            this.restartNeeded = restartNeeded;
            this.restartDropped = restartDropped;
        }
    }

    /** Keeps {@code side}'s setting of {@code entry}; {@code kept} is changed to remember it. */
    public static Result keep(Partner partner, Entry entry, Side side, Set<String> kept) {
        Side before = side(partner, entry, kept);
        if (side == Side.NONE || side == before) return new Result(true, false, false);
        boolean turnedOff = picked.get(id(partner, entry)) == Side.OURS && before == Side.OURS;
        if (side == Side.OURS && entry.theirsOff == null) return new Result(false, false, false);
        if (side == Side.THEIRS && turnedOff && entry.theirsOn == null) return new Result(false, false, false);
        boolean needed = false, dropped = false;
        String id = id(partner, entry);
        if (side == Side.OURS) {
            if (before == Side.THEIRS && picked.get(id) == Side.THEIRS && entry.oursOn != null) entry.oursOn.run();
            entry.theirsOff.run();
            needed = entry.restart;
            kept.remove(id);
        } else {
            if (turnedOff) {
                entry.theirsOn.run();
                dropped = entry.restart;
            }
            if (entry.oursOff != null) entry.oursOff.run();
            kept.add(id);
        }
        // The page on screen goes on from here without being built again.
        Entry current = current(partner, entry.key);
        if (current != null && side == Side.OURS) current.clashing = false;
        if (current != null && turnedOff && side == Side.THEIRS) current.clashing = true;
        if (current != null && current.turnsOursOff) current.clashing = false;
        picked.put(id, side);
        pickedEntries.put(id, entry);
        return new Result(true, needed, dropped);
    }

    /** How a page or a row stands: what it says, and whether that's fine, waiting or plain. */
    public enum Tone { PLAIN, FINE, WAITING }

    public static final class Status {
        public final String words;
        public final Tone tone;
        /** Overlaps without a pick. */
        public final int left;

        Status(String words, Tone tone, int left) {
            this.words = words;
            this.tone = tone;
            this.left = left;
        }
    }

    /** The words are Instagram's, in the menu's language. */
    public static Status status(Partner partner, Set<String> kept) {
        if (!partner.installed) {
            // Nothing in the app tells whether it's there: only that it may be.
            boolean unknown = partner.set != null && !partner.set.tells() && partner.set.apart == null;
            return unknown ? new Status(Tr.t("Works together"), Tone.FINE, 0) : new Status(Tr.t("Not installed"), Tone.PLAIN, 0);
        }
        if (overlaps(partner).isEmpty()) return new Status(Tr.t("Nothing overlaps"), Tone.FINE, 0);
        int left = toPick(partner, kept);
        if (left == 0) return new Status(Tr.t("All picked"), Tone.FINE, 0);
        return new Status(Tr.n(left, "1 overlap to pick", "%s overlaps to pick"), Tone.WAITING, left);
    }

    /** Forgets this run's picks, for tests. */
    static void forget() {
        picked.clear();
        pickedEntries.clear();
    }
}
