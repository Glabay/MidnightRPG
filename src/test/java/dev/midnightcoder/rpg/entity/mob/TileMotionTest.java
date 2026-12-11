package dev.midnightcoder.rpg.entity.mob;

import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.rpg.util.GameTick;
import dev.midnightcoder.shared.world.CollisionMap;
import dev.midnightcoder.shared.world.StepRule;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for walking one tile per game tick and drawing the walk smoothly between tiles.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Tile motion")
class TileMotionTest {
    private static final StepRule OPEN = new CollisionMap(10, 10);

    private static void runUpdates(TileMotion motion, StepRule rule, int updates) {
        for (var i = 0; i < updates; i++) {
            motion.update(rule);
        }
    }

    @Test
    @DisplayName("takes one tile per game tick")
    void oneTilePerTick() {
        var motion = new TileMotion(new TilePoint(1, 1));
        motion.walk(List.of(new TilePoint(2, 1), new TilePoint(3, 1)));

        assertEquals(Optional.of(Direction.EAST), motion.update(OPEN));
        assertEquals(new TilePoint(2, 1), motion.tile(), "the tile changes as soon as the step starts");
        runUpdates(motion, OPEN, GameTick.UPDATES_PER_TICK - 1);
        assertEquals(new TilePoint(2, 1), motion.tile());
        assertTrue(motion.isReadyToStep());

        motion.update(OPEN);
        assertEquals(new TilePoint(3, 1), motion.tile());
        assertFalse(motion.hasRoute());
    }

    @Test
    @DisplayName("slides the drawn position from the old tile to the new one over the tick")
    void interpolates() {
        var motion = new TileMotion(new TilePoint(0, 0));
        assertEquals(0, motion.pixelX());
        motion.walk(List.of(new TilePoint(1, 1)));

        runUpdates(motion, OPEN, GameTick.UPDATES_PER_TICK / 2);
        assertEquals(16, motion.pixelX());
        assertEquals(16, motion.pixelY());
        assertTrue(motion.isMoving());

        runUpdates(motion, OPEN, GameTick.UPDATES_PER_TICK / 2);
        assertEquals(32, motion.pixelX());
        assertFalse(motion.isMoving());
    }

    @Test
    @DisplayName("ends the walk at a step that is no longer allowed")
    void blockedStep() {
        var map = new CollisionMap(5, 1);
        var motion = new TileMotion(new TilePoint(0, 0));
        motion.walk(List.of(new TilePoint(1, 0), new TilePoint(2, 0), new TilePoint(3, 0)));
        runUpdates(motion, map, GameTick.UPDATES_PER_TICK);

        map.addObject(2, 0, 1);
        assertEquals(Optional.empty(), motion.update(map));
        assertEquals(new TilePoint(1, 0), motion.tile());
        assertFalse(motion.hasRoute());
    }

    @Test
    @DisplayName("teleports straight onto a tile, dropping the walk")
    void teleport() {
        var motion = new TileMotion(new TilePoint(0, 0));
        motion.walk(List.of(new TilePoint(1, 0)));
        motion.update(OPEN);

        motion.teleport(new TilePoint(5, 6));
        assertEquals(160, motion.pixelX());
        assertEquals(192, motion.pixelY());
        assertFalse(motion.isMoving());
        assertFalse(motion.hasRoute());
    }

    @Test
    @DisplayName("rounds a drawn position to the nearest tile, and faces sideways on diagonals")
    void conversions() {
        assertEquals(new TilePoint(2, 3), TileMotion.fromPixels(70, 90));
        assertEquals(Direction.WEST, TileMotion.facing(-1, 1));
        assertEquals(Direction.NORTH, TileMotion.facing(0, -1));
        assertEquals(Direction.SOUTH, TileMotion.facing(0, 1));
    }
}
