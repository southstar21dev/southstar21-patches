package app.southstar21.extension.instagram.liquidglass;

import java.lang.ref.WeakReference;

/**
 * Which chat the glass was taken off again because it wouldn't settle there. That chat gets a few more
 * tries, further and further apart, and another one starts fresh: one chat must not turn the glass off
 * in every chat after it until Instagram restarts (#223).
 */
final class GiveUps {
    static final int MAX_TRIES = 3;
    static final long FIRST_WAIT_MS = 1500;

    private WeakReference<Object> chat = new WeakReference<>(null);
    private int times;
    private long at;

    /** The glass was taken off {@code chat}. */
    void add(Object chat, long now) {
        if (this.chat.get() != chat) {
            this.chat = new WeakReference<>(chat);
            times = 0;
        }
        times++;
        at = now;
    }

    /** Whether {@code chat} may get the glass (again) now. */
    boolean mayTry(Object chat, long now) {
        if (times == 0 || this.chat.get() != chat) return true;
        return times < MAX_TRIES && now - at >= waitMs();
    }

    /** How long to leave the chat alone after the last time, longer each time. */
    long waitMs() {
        return FIRST_WAIT_MS << 2 * (times - 1);
    }

    /** No chat is on screen: the next one, the same or another, starts fresh. */
    void none() {
        times = 0;
    }
}
