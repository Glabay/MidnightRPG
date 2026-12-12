package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.shared.world.EdgeCrossing;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for walking off the edge of one region into the next.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Region edges")
class EdgeCrossingTest {
    private static final int WIDTH = 96;
    private static final int HEIGHT = 114;

    private static RegionDefinition region(int id, int gridX, int gridY, boolean connected) {
        var region = new RegionDefinition(id);
        region.setGridX(gridX);
        region.setGridY(gridY);
        region.setConnected(connected);
        return region;
    }

    @Test
    @DisplayName("nothing happens away from the edges")
    void inside() {
        assertEquals(Optional.empty(), EdgeCrossing.at(1, 1, WIDTH, HEIGHT));
        assertEquals(Optional.empty(), EdgeCrossing.at(WIDTH - 2, HEIGHT - 2, WIDTH, HEIGHT));
    }

    @Test
    @DisplayName("each edge arrives one tile in from the opposite edge, on the same row or column")
    void arrival() {
        assertEquals(Optional.of(new EdgeCrossing(EdgeCrossing.Side.WEST, WIDTH - 2, 40)), EdgeCrossing.at(0, 40, WIDTH, HEIGHT));
        assertEquals(Optional.of(new EdgeCrossing(EdgeCrossing.Side.EAST, 1, 40)), EdgeCrossing.at(WIDTH - 1, 40, WIDTH, HEIGHT));
        assertEquals(Optional.of(new EdgeCrossing(EdgeCrossing.Side.NORTH, 30, HEIGHT - 2)), EdgeCrossing.at(30, 0, WIDTH, HEIGHT));
        assertEquals(Optional.of(new EdgeCrossing(EdgeCrossing.Side.SOUTH, 30, 1)), EdgeCrossing.at(30, HEIGHT - 1, WIDTH, HEIGHT));
    }

    @Test
    @DisplayName("the arrival tile is not itself on an edge, so the player isn't sent straight back")
    void arrivalIsInside() {
        for (var side : List.of(new int[]{0, 50}, new int[]{WIDTH - 1, 50}, new int[]{50, 0}, new int[]{50, HEIGHT - 1})) {
            var crossing = EdgeCrossing.at(side[0], side[1], WIDTH, HEIGHT).orElseThrow();
            assertEquals(Optional.empty(), EdgeCrossing.at(crossing.arrivalX(), crossing.arrivalY(), WIDTH, HEIGHT));
        }
    }

    @Test
    @DisplayName("neighbours come from the grid, and the world ends where the grid does")
    void neighbours() {
        var city = region(5, 1, 1, true);
        var farms = region(6, 2, 1, true);
        var grid = new WorldGrid(List.of(city, farms, region(0, 1, 2, false)));

        assertEquals(Optional.of(farms), grid.neighbour(city, EdgeCrossing.Side.EAST));
        assertEquals(Optional.of(city), grid.neighbour(farms, EdgeCrossing.Side.WEST));
        assertEquals(Optional.empty(), grid.neighbour(farms, EdgeCrossing.Side.EAST));
        assertEquals(Optional.empty(), grid.neighbour(city, EdgeCrossing.Side.SOUTH), "unconnected regions can't be walked into");
    }

    @Test
    @DisplayName("an unconnected region has no way out by walking")
    void unconnected() {
        var island = region(0, 1, 0, false);
        var grid = new WorldGrid(List.of(island, region(1, 1, 1, true)));
        assertEquals(Optional.empty(), grid.neighbour(island, EdgeCrossing.Side.SOUTH));
    }
}
