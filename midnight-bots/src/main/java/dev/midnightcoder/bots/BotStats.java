package dev.midnightcoder.bots;

import java.util.concurrent.atomic.AtomicInteger;

/**
 * How the bots are getting on, counted from the connections' threads.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class BotStats {
    private final AtomicInteger connected = new AtomicInteger();
    private final AtomicInteger loggedIn = new AtomicInteger();
    private final AtomicInteger walks = new AtomicInteger();
    private final AtomicInteger failed = new AtomicInteger();

    void connected() {
        connected.incrementAndGet();
    }

    void disconnected(boolean wasLoggedIn) {
        connected.decrementAndGet();
        if (wasLoggedIn) {
            loggedIn.decrementAndGet();
        }
    }

    void loggedIn() {
        loggedIn.incrementAndGet();
    }

    void walked() {
        walks.incrementAndGet();
    }

    void failed() {
        failed.incrementAndGet();
    }

    public int loggedInNow() {
        return loggedIn.get();
    }

    public int walksSent() {
        return walks.get();
    }

    public int failures() {
        return failed.get();
    }

    public String summary() {
        return "%d connected, %d logged in, %d walks sent, %d failed".formatted(connected.get(), loggedIn.get(),
            walks.get(), failed.get());
    }
}
