package dev.midnightcoder.rpg.content.skills.firemaking;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for how long a {@link Campfire} burns.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Campfire Tests")
class CampfireTest {

    @Test
    @DisplayName("burns out after its burn time")
    void burnsOut() {
        var campfire = new Campfire(null, 3, 10);
        assertFalse(campfire.tick());
        assertFalse(campfire.tick());
        assertTrue(campfire.tick());
    }

    @Test
    @DisplayName("adding logs extends the burn time up to the cap")
    void fuelIsCapped() {
        var campfire = new Campfire(null, 4, 10);
        assertTrue(campfire.addFuel(4));
        assertEquals(8, campfire.getRemainingUpdates());
        assertTrue(campfire.addFuel(4));
        assertEquals(10, campfire.getRemainingUpdates());
        assertTrue(campfire.isFull());
        assertFalse(campfire.addFuel(1));
    }

    @Test
    @DisplayName("a log longer than the cap starts the fire full")
    void startsNoHigherThanCap() {
        assertTrue(new Campfire(null, 50, 10).isFull());
    }
}
