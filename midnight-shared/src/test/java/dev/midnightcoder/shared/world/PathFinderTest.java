package dev.midnightcoder.shared.world;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for finding routes over a collision map.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Path finder")
class PathFinderTest {

    private static List<TilePoint> route(CollisionMap map, int fromX, int fromY, WalkGoal goal) {
        return PathFinder.find(map, map.width(), map.height(), new TilePoint(fromX, fromY), goal);
    }

    private static void assertWalkable(CollisionMap map, TilePoint start, List<TilePoint> route) {
        var tile = start;
        for (var next : route) {
            assertTrue(map.canStep(tile.x(), tile.y(), next.x(), next.y()), "step %s -> %s".formatted(tile, next));
            tile = next;
        }
    }

    @Test
    @DisplayName("walks diagonally across open ground, one step per tile")
    void openGround() {
        var map = new CollisionMap(6, 6);
        var route = route(map, 0, 0, WalkGoal.tile(new TilePoint(3, 5)));

        assertEquals(5, route.size());
        assertEquals(new TilePoint(3, 5), route.getLast());
        assertWalkable(map, new TilePoint(0, 0), route);
    }

    @Test
    @DisplayName("goes around a wall by the shortest way, without cutting its corners")
    void aroundWall() {
        var map = MapFixture.parse(
            ".....",
            ".###.",
            ".....");
        var start = new TilePoint(2, 0);
        var route = route(map, 2, 0, WalkGoal.tile(new TilePoint(2, 2)));

        // Down past the wall's end and back: diagonals around its corners would cut them.
        assertEquals(6, route.size());
        assertEquals(new TilePoint(2, 2), route.getLast());
        assertWalkable(map, start, route);
    }

    @Test
    @DisplayName("walks as close as it can when the clicked tile can't be reached")
    void unreachableTile() {
        var map = MapFixture.parse(
            "...#.",
            "...#.",
            "...#.");
        var route = route(map, 0, 1, WalkGoal.tile(new TilePoint(4, 1)));

        assertEquals(new TilePoint(2, 1), route.getLast());
    }

    @Test
    @DisplayName("stays put when already as close as it can get")
    void alreadyClosest() {
        var map = MapFixture.parse(
            ".#.");

        assertTrue(route(map, 0, 0, WalkGoal.tile(new TilePoint(2, 0))).isEmpty());
        assertTrue(route(map, 0, 0, WalkGoal.tile(new TilePoint(0, 0))).isEmpty());
    }

    @Test
    @DisplayName("stops beside a tree instead of walking into it")
    void besideObject() {
        var map = MapFixture.parse(
            ".....",
            "..T..",
            ".....");
        var route = route(map, 0, 1, WalkGoal.beside(new TilePoint(2, 1), 1));

        assertEquals(List.of(new TilePoint(1, 1)), route);
    }

    @Test
    @DisplayName("stops beside any tile of a large object")
    void besideLargeObject() {
        var map = new CollisionMap(8, 8);
        map.addObject(3, 3, 2);
        var goal = WalkGoal.beside(new TilePoint(3, 3), 2);

        assertTrue(goal.isReachedAt(5, 5));
        assertTrue(goal.isReachedAt(2, 4));
        assertFalse(goal.isReachedAt(4, 4), "on the object");
        assertFalse(goal.isReachedAt(6, 4), "two tiles away");
        assertEquals(new TilePoint(5, 5), route(map, 7, 7, goal).getLast());
    }

    @Test
    @DisplayName("stops as soon as the target is in range")
    void withinRange() {
        var map = new CollisionMap(12, 3);
        var route = route(map, 0, 1, WalkGoal.withinRange(new TilePoint(11, 1), 1, 7));

        assertEquals(new TilePoint(4, 1), route.getLast());
    }

    @Test
    @DisplayName("keeps to the extra rule, such as a locked area")
    void extraRule() {
        var map = new CollisionMap(5, 1);
        StepRule locked = (fromX, fromY, toX, toY) -> toX != 3;

        var route = PathFinder.find(map.and(locked), 5, 1, new TilePoint(0, 0), WalkGoal.tile(new TilePoint(4, 0)));

        assertEquals(new TilePoint(2, 0), route.getLast());
    }

    @Test
    @DisplayName("looks no further than its search radius")
    void searchRadius() {
        var size = PathFinder.SEARCH_RADIUS * 3;
        var map = new CollisionMap(size, 1);
        var route = route(map, 0, 0, WalkGoal.tile(new TilePoint(size - 1, 0)));

        assertEquals(new TilePoint(PathFinder.SEARCH_RADIUS, 0), route.getLast());
    }

    @Test
    @DisplayName("finds nothing to do from a start off the map")
    void startOffMap() {
        var map = new CollisionMap(3, 3);

        assertTrue(route(map, -1, 0, WalkGoal.tile(new TilePoint(2, 2))).isEmpty());
    }
}
