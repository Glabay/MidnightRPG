package dev.midnightcoder.rpg.entity.combat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for how full a {@link HealthBar} is drawn.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("HealthBar Tests")
class HealthBarTest {

    @Test
    @DisplayName("shows the share of health left")
    void shareLeft() {
        assertEquals(0.5, HealthBar.fraction(4, 8), 1e-9);
        assertEquals(1.0, HealthBar.fraction(8, 8), 1e-9);
        assertEquals(0.0, HealthBar.fraction(0, 8), 1e-9);
    }

    @Test
    @DisplayName("stays within the bar when health is out of range")
    void clamped() {
        assertEquals(1.0, HealthBar.fraction(12, 8), 1e-9);
        assertEquals(0.0, HealthBar.fraction(-3, 8), 1e-9);
    }

    @Test
    @DisplayName("an unknown maximum shows an empty bar instead of dividing by zero")
    void unknownMaximum() {
        assertEquals(0.0, HealthBar.fraction(5, 0), 1e-9);
    }
}
