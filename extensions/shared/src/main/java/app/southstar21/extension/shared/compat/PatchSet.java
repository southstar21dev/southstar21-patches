package app.southstar21.extension.shared.compat;

/** One developer's patches for this app, as their page under Compatibility tells about them. */
public final class PatchSet {
    public final String name, developer;
    /** Where it is on GitHub: owner and name. */
    public final String repo;
    public final int color;
    /** The versions it was checked with; null where the page says so elsewhere. */
    public String versions;
    /** Whether the app was also used with both, not only patched with them. */
    public boolean used;
    /** The set it's made from, whose settings it has too; null for none. */
    public String builtOn;
    /** The app versions theirs are made for, where none works with all of theirs and of these; null otherwise. */
    public String apart;
    /** The app versions to pick for both, where theirs fail on others these take; null otherwise. */
    public String madeFor;
    /** Its patches for this app; empty for a set too large to list. */
    public String[] patches = {};
    public int count;

    private String marker;
    private Boolean there;

    PatchSet(String name, String developer, String repo, int color) {
        this.name = name;
        this.developer = developer;
        this.repo = repo;
        this.color = color;
    }

    PatchSet checked(String versions, boolean used) {
        this.versions = versions;
        this.used = used;
        return this;
    }

    /** A class only this set puts in an app, whichever of its patches were picked. */
    PatchSet told(String marker) {
        this.marker = marker;
        return this;
    }

    PatchSet builtOn(String name) {
        this.builtOn = name;
        return this;
    }

    PatchSet apart(String versions) {
        this.apart = versions;
        return this;
    }

    PatchSet madeFor(String versions) {
        this.madeFor = versions;
        return this;
    }

    PatchSet patches(String... names) {
        this.patches = names;
        this.count = names.length;
        return this;
    }

    PatchSet patches(int count) {
        this.count = count;
        return this;
    }

    /** Whether anything in an app tells that it's there. Some sets bring no class of their own. */
    public boolean tells() {
        return marker != null;
    }

    public synchronized boolean installed() {
        if (there == null) there = marker != null && has(marker, PatchSet.class.getClassLoader());
        return there;
    }

    static boolean has(String name, ClassLoader loader) {
        try {
            Class.forName(name, false, loader);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }
}
