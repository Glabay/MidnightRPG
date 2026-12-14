package dev.midnightcoder.server.net;

import java.net.InetAddress;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * How many connections one address may have open at once, so a single machine can't take up the server. Safe to use
 * from any thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class ConnectionLimit {
    private final int perAddress;
    private final ConcurrentHashMap<InetAddress, Integer> open = new ConcurrentHashMap<>();

    ConnectionLimit(int perAddress) {
        this.perAddress = perAddress;
    }

    /** @return whether the address may open another connection, which is then counted until {@link #release} */
    boolean take(InetAddress address) {
        var taken = new AtomicBoolean();
        open.compute(
            address, (_, count) -> {
                var now = count == null
                    ? 0
                    : count;
                if (now >= perAddress) {
                    return now;
                }
                taken.set(true);
                return now + 1;
            }
        );
        return taken.get();
    }

    /** One of the address's connections has closed. */
    void release(InetAddress address) {
        open.computeIfPresent(address, (_, count) -> count <= 1
            ? null
            : count - 1
        );
    }

    int openFrom(InetAddress address) {
        return open.getOrDefault(address, 0);
    }
}
