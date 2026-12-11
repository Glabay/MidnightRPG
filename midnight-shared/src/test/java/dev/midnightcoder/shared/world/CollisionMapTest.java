package dev.midnightcoder.shared.world;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for which tiles and steps a collision map allows.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Collision map")
class CollisionMapTest {

    @Test
    @DisplayName("blocks walls, objects and anything off the map")
    void walkable() {
        var map = MapFixture.parse(
            ".#",
            "T.");

        assertTrue(map.isWalkable(0, 0));
        assertFalse(map.isWalkable(1, 0), "wall");
        assertFalse(map.isWalkable(0, 1), "object");
        assertFalse(map.isWalkable(-1, 0));
        assertFalse(map.isWalkable(2, 1));
    }

    @Test
    @DisplayName("frees a tile only once every object on it has gone")
    void objectsAreCounted() {
        var map = new CollisionMap(3, 3);
        map.addObject(1, 1, 1);
        map.addObject(1, 1, 1);

        map.removeObject(1, 1, 1);
        assertFalse(map.isWalkable(1, 1));
        map.removeObject(1, 1, 1);
        assertTrue(map.isWalkable(1, 1));
        map.removeObject(1, 1, 1);
        assertTrue(map.isWalkable(1, 1), "removing more than was added leaves the tile free");
    }

    @Test
    @DisplayName("blocks every tile a large object covers, and ignores the part hanging off the map")
    void largeObjects() {
        var map = new CollisionMap(3, 3);
        map.addObject(1, 1, 2);

        assertFalse(map.isWalkable(1, 1));
        assertFalse(map.isWalkable(2, 2));
        assertTrue(map.isWalkable(0, 0));
        map.removeObject(1, 1, 2);
        assertTrue(map.isWalkable(2, 2));
    }

    @Test
    @DisplayName("allows single steps in 8 directions onto open ground")
    void steps() {
        var map = new CollisionMap(3, 3);

        assertTrue(map.canStep(1, 1, 2, 2));
        assertTrue(map.canStep(1, 1, 1, 0));
        assertFalse(map.canStep(1, 1, 1, 1), "standing still is not a step");
        assertFalse(map.canStep(0, 0, 2, 0), "two tiles at once");
    }

    @Test
    @DisplayName("never cuts a corner past something in the way")
    void noCornerCutting() {
        var map = MapFixture.parse(
            ".T",
            "..");

        assertFalse(map.canStep(0, 0, 1, 1), "the object is beside the diagonal");
        assertTrue(map.canStep(0, 0, 0, 1));
        assertTrue(map.canStep(0, 1, 1, 1));
    }
}
