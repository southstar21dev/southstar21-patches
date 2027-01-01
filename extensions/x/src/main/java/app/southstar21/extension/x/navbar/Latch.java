package app.southstar21.extension.x.navbar;

/** Stops our bar for good the first time something of it fails. Until the app starts again, X's own is back. */
final class Latch {
    private final Runnable told;
    private volatile Throwable cause;
    private volatile String where;

    /** @param told run once, on the thread that failed */
    Latch(Runnable told) {
        this.told = told;
    }

    boolean holds() {
        return cause == null;
    }

    void stopped(String where, Throwable cause) {
        synchronized (this) {
            if (this.cause != null) return;
            this.where = where;
            this.cause = cause;
        }
        told.run();
    }

    /** What failed, or null. */
    String why() {
        Throwable t = cause;
        return t == null ? null : where + ": " + t;
    }

    /** In which step of ours, or null. */
    String where() {
        return cause == null ? null : where;
    }

    Throwable cause() {
        return cause;
    }
}
