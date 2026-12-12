package dev.midnightcoder.server.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the server's own measures of how it's coping.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Server stats")
class ServerStatsTest {
    private static final long MS = TimeUnit.MILLISECONDS.toNanos(1);
    private static final long MINUTE = ServerStats.REPORT_NANOS;

    @Test
    @DisplayName("a report comes once a minute, with update times and packets a second, then the counts start again")
    void report() {
        var stats = new ServerStats();
        for (var i = 0; i < 120; i++) {
            stats.packetIn();
        }
        for (var i = 0; i < 300; i++) {
            stats.packetOut();
        }
        assertEquals(Optional.empty(), stats.updated(0, 2 * MS));
        assertEquals(Optional.empty(), stats.updated(30_000 * MS, 30_008 * MS));
        var report = stats.updated(MINUTE - 2 * MS, MINUTE).orElseThrow();
        assertEquals(new ServerStats.Report(3, 4.0, 8.0, 2.0, 5.0), report);

        stats.packetIn();
        var next = stats.updated(2 * MINUTE - MS, 2 * MINUTE).orElseThrow();
        assertEquals(1, next.updates());
        assertEquals(1.0, next.slowestMillis());
        assertEquals(1 / 60.0, next.packetsInPerSecond(), 1e-9);
    }

    @Test
    @DisplayName("an update is slow once it takes over 100 ms")
    void slow() {
        assertFalse(ServerStats.slow(0, 100 * MS));
        assertTrue(ServerStats.slow(0, 100 * MS + 1));
    }
}
