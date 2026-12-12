package dev.midnightcoder.server.session;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for keeping players who leave mid-fight in the world until the fight is over.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Lingering after a fight")
class LingeringTest {
    private final Map<String, Integer> seconds = new HashMap<>();
    private final List<String> left = new ArrayList<>();
    private final Lingering<String> lingering = new Lingering<>(key -> seconds.getOrDefault(key, 0), left::add);

    @Test
    @DisplayName("a player out of combat leaves at once; one in a fight stays until it is over")
    void staysUntilTheFightIsOver() {
        seconds.put("bob", 3);
        lingering.gone("alice");
        lingering.gone("bob");
        assertEquals(List.of("alice"), left);

        lingering.release();
        assertEquals(List.of("alice"), left, "bob is still fighting");
        seconds.put("bob", 0);
        lingering.release();
        lingering.release();
        assertEquals(List.of("alice", "bob"), left, "bob leaves once, when their fight is over");
    }

    @Test
    @DisplayName("everyone still lingering leaves when the server shuts down")
    void shutdown() {
        seconds.put("bob", 3);
        lingering.gone("bob");
        lingering.releaseAll();
        lingering.release();
        assertEquals(List.of("bob"), left);
    }
}
