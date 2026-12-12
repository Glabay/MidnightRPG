package dev.midnightcoder.server.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for keeping a player who dropped out in the world for a grace, and until their fight is over.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Lingering")
class LingeringTest {
    private static final Duration GRACE = Duration.ofSeconds(30);

    private final Map<String, Integer> seconds = new HashMap<>();
    private final List<String> left = new ArrayList<>();
    private long now;
    private final Lingering<String> lingering =
        new Lingering<>(key -> seconds.getOrDefault(key, 0), left::add, () -> now);

    @Test
    @DisplayName("with no grace, a player out of combat leaves at once; one in a fight stays until it is over")
    void staysUntilTheFightIsOver() {
        seconds.put("bob", 3);
        lingering.gone("alice", Duration.ZERO);
        lingering.gone("bob", Duration.ZERO);
        assertEquals(List.of("alice"), left);

        lingering.release();
        assertEquals(List.of("alice"), left, "bob is still fighting");
        seconds.put("bob", 0);
        lingering.release();
        lingering.release();
        assertEquals(List.of("alice", "bob"), left, "bob leaves once, when their fight is over");
    }

    @Test
    @DisplayName("a dropped player stays for the grace, and longer if still fighting when it ends")
    void grace() {
        lingering.gone("alice", GRACE);
        lingering.gone("bob", GRACE);
        assertTrue(lingering.has("alice"));
        now = GRACE.toNanos() - 1;
        lingering.release();
        assertEquals(List.of(), left);

        seconds.put("bob", 2);
        now = GRACE.toNanos();
        lingering.release();
        assertEquals(List.of("alice"), left);
        assertFalse(lingering.has("alice"));
        seconds.put("bob", 0);
        lingering.release();
        assertEquals(List.of("alice", "bob"), left);
    }

    @Test
    @DisplayName("a player coming back leaves the world at once, and only once")
    void leaveNow() {
        lingering.gone("alice", GRACE);
        lingering.leaveNow("alice");
        lingering.leaveNow("alice");
        now = GRACE.toNanos();
        lingering.release();
        assertEquals(List.of("alice"), left);
    }

    @Test
    @DisplayName("everyone still lingering leaves when the server shuts down")
    void shutdown() {
        seconds.put("bob", 3);
        lingering.gone("bob", GRACE);
        lingering.releaseAll();
        lingering.release();
        assertEquals(List.of("bob"), left);
    }
}
