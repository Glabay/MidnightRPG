package dev.midnightcoder.server.session;

import java.util.concurrent.TimeUnit;

/**
 * How many packets one connection may send in a tick: {@link #MAX_PACKETS}, far more than anyone playing sends, so
 * a client past it is broken or flooding the server. Used only on the connection's own Netty thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class PacketBudget {
    static final int MAX_PACKETS = 50;
    static final long WINDOW_NANOS = TimeUnit.MILLISECONDS.toNanos(600);

    private boolean started;
    private long windowStart;
    private int count;

    /** @return whether a packet arriving now is within the budget, counting it */
    boolean take(long nowNanos) {
        if (! started || nowNanos - windowStart >= WINDOW_NANOS) {
            started = true;
            windowStart = nowNanos;
            count = 0;
        }
        return ++ count <= MAX_PACKETS;
    }
}
