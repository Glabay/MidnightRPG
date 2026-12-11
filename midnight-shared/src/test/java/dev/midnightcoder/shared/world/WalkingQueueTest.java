package dev.midnightcoder.shared.world;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the queue of tiles a mob still has to walk.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Walking queue")
class WalkingQueueTest {

    @Test
    @DisplayName("hands out the route in order, and a new route replaces the old one")
    void order() {
        var queue = new WalkingQueue();
        queue.set(List.of(new TilePoint(1, 0), new TilePoint(2, 0)));

        assertEquals(Optional.of(new TilePoint(2, 0)), queue.destination());
        assertEquals(Optional.of(new TilePoint(1, 0)), queue.next());

        queue.set(List.of(new TilePoint(0, 5)));
        assertEquals(Optional.of(new TilePoint(0, 5)), queue.next());
        assertTrue(queue.isEmpty());
        assertEquals(Optional.empty(), queue.next());
    }
}
