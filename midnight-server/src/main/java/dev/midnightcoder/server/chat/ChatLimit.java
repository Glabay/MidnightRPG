package dev.midnightcoder.server.chat;

import java.util.concurrent.TimeUnit;

/**
 * How fast one player may chat: a burst of {@link #BURST} messages, then one a second.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class ChatLimit {
    static final int BURST = 3;
    static final long INTERVAL_NANOS = TimeUnit.SECONDS.toNanos(1);

    private boolean started;
    /** When the next message would be due if the player sent them one a second, steadily. */
    private long due;

    /** @return whether a message sent now is allowed, counting it if so */
    boolean allow(long nowNanos) {
        if (started && nowNanos - (due - (BURST - 1) * INTERVAL_NANOS) < 0) {
            return false;
        }
        due = (started && due - nowNanos > 0
            ? due
            : nowNanos) + INTERVAL_NANOS;
        started = true;
        return true;
    }
}
