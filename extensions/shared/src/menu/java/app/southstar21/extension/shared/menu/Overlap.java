package app.southstar21.extension.shared.menu;

import java.util.List;

/**
 * Something another patch bundle does that this one does too, for the Compatibility page. The app says
 * how it stands right now; the page is built again after its action.
 */
public final class Overlap {
    /** How it stands. */
    public enum State {
        /** Off, or not in this app: nothing to say. */
        CLEAR,
        /** Both are there and one of them stands down by itself, so it works. */
        SETTLED,
        /** Both are on and get in each other's way. */
        CLASHING
    }

    final String name;
    final String what;
    String where;
    /** Whose it is, the partner's name; null to tell it from {@link #where}. */
    String from;
    String ours = MenuPages.BAR;
    String topic, icon;
    int color;
    Runnable undo;
    State state = State.CLEAR;
    String stateLine = "Off";
    String actionLabel;
    Runnable action;
    boolean restarts;

    /**
     * @param name the other bundle's setting or patch, as it calls it
     * @param what which of ours it overlaps with and what goes wrong or gives way, in a sentence or two
     */
    public Overlap(String name, String what) {
        this.name = name;
        this.what = what;
    }

    /** Where the other bundle has it, e.g. "Morphe settings > General". */
    public Overlap where(String path) {
        this.where = path;
        return this;
    }

    /** The partner it belongs to ({@link Partner}), where {@link #where} doesn't start with its name. */
    public Overlap from(String partner) {
        this.from = partner;
        return this;
    }

    /** Which of ours it's about, where that isn't the navigation bar. */
    public Overlap ours(String name) {
        this.ours = name;
        return this;
    }

    /** What both change, in a word or two, with the line icon and color of its tile. */
    public Overlap topic(String topic, String icon, int color) {
        this.topic = topic;
        this.icon = icon;
        this.color = color;
        return this;
    }

    /** Puts theirs back after {@link #action}, for a pick that changes to theirs. */
    public Overlap undo(Runnable undo) {
        this.undo = undo;
        return this;
    }

    /** How it stands now, with a few words on it: "On, clashing now", "Off", "Not in this build". */
    public Overlap state(State state, String line) {
        this.state = state;
        this.stateLine = line;
        return this;
    }

    /**
     * How keeping ours settles it while it is clashing.
     *
     * @param restarts it takes a restart of the app to count, which the menu then offers
     */
    public Overlap action(String label, boolean restarts, Runnable action) {
        this.actionLabel = label;
        this.restarts = restarts;
        this.action = action;
        return this;
    }

    boolean clashing() {
        return state == State.CLASHING;
    }
}
