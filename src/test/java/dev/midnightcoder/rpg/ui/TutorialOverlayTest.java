package dev.midnightcoder.rpg.ui;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * Tests where the tutorial arrow is pinned when what it points at is off screen.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Tutorial arrow")
class TutorialOverlayTest {

    @Test
    @DisplayName("no edge arrow for a point on screen")
    void onScreen() {
        assertNull(TutorialOverlay.edgePoint(500, 400, 1024, 768, 40));
    }

    @Test
    @DisplayName("an off-screen point is pinned to the edge in its direction")
    void offScreen() {
        var right = TutorialOverlay.edgePoint(5000, 384, 1024, 768, 40);
        assertEquals(1024 - 40, right.x);
        assertEquals(384, right.y);
        var up = TutorialOverlay.edgePoint(512, -3000, 1024, 768, 40);
        assertEquals(512, up.x);
        assertEquals(40, up.y);
    }
}
