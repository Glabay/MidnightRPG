package dev.midnightcoder.shared.world;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Finds the shortest route to a goal with a breadth-first search over 8 directions, taking only the steps a
 * {@link StepRule} allows.
 *
 * <p>The search stays within {@link #SEARCH_RADIUS} tiles of the start, so its cost is bounded however large the
 * map. When the goal can't be reached, the route ends on the reachable tile closest to it, nearest first, the way
 * clicking a spot across a river walks to the bank.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class PathFinder {
    public static final int SEARCH_RADIUS = 64;

    /** Straight steps first, so routes on open ground look natural. */
    private static final int[][] DIRECTIONS = {
        {-1, 0}, {1, 0}, {0, 1}, {0, -1}, {-1, 1}, {1, 1}, {-1, -1}, {1, -1}
    };

    private PathFinder() {
    }

    /**
     * @param width the map's width in tiles; tiles outside {@code width} x {@code height} are never entered
     * @return the tiles to step onto in order, not counting the start; empty when the start is already the best
     * place to be
     */
    public static List<TilePoint> find(StepRule rule, int width, int height, TilePoint start, WalkGoal goal) {
        var outsideMap = start.x() < 0 || start.y() < 0 || start.x() >= width || start.y() >= height;
        if (outsideMap || goal.isReachedAt(start.x(), start.y())) {
            return List.of();
        }
        var search = new Search(width, height, start);
        var best = start;
        var bestDistance = goal.distance(start.x(), start.y());
        var queue = new ArrayDeque<TilePoint>();
        queue.add(start);
        while (!queue.isEmpty()) {
            var tile = queue.poll();
            if (goal.isReachedAt(tile.x(), tile.y())) {
                return search.routeTo(tile);
            }
            var distance = goal.distance(tile.x(), tile.y());
            if (distance < bestDistance) {
                best = tile;
                bestDistance = distance;
            }
            for (var direction : DIRECTIONS) {
                var next = tile.step(direction[0], direction[1]);
                if (search.canVisit(next) && rule.canStep(tile.x(), tile.y(), next.x(), next.y())) {
                    search.visit(next, tile);
                    queue.add(next);
                }
            }
        }
        return search.routeTo(best);
    }

    /** The tiles seen so far and the tile each was first reached from, inside the search window. */
    private static final class Search {
        private final int minX;
        private final int minY;
        private final int maxX;
        private final int maxY;
        private final int windowWidth;
        private final int[] cameFrom;
        private final TilePoint start;

        Search(int width, int height, TilePoint start) {
            this.start = start;
            this.minX = Math.max(0, start.x() - SEARCH_RADIUS);
            this.minY = Math.max(0, start.y() - SEARCH_RADIUS);
            this.maxX = Math.min(width - 1, start.x() + SEARCH_RADIUS);
            this.maxY = Math.min(height - 1, start.y() + SEARCH_RADIUS);
            this.windowWidth = Math.max(1, maxX - minX + 1);
            this.cameFrom = new int[windowWidth * Math.max(1, maxY - minY + 1)];
            Arrays.fill(cameFrom, -1);
            if (inWindow(start)) {
                cameFrom[index(start)] = index(start);
            }
        }

        boolean canVisit(TilePoint tile) {
            return inWindow(tile) && cameFrom[index(tile)] < 0;
        }

        void visit(TilePoint tile, TilePoint from) {
            cameFrom[index(tile)] = index(from);
        }

        List<TilePoint> routeTo(TilePoint end) {
            var route = new ArrayList<TilePoint>();
            var tile = end;
            while (!tile.equals(start)) {
                route.add(tile);
                var from = cameFrom[index(tile)];
                tile = new TilePoint(minX + from % windowWidth, minY + from / windowWidth);
            }
            Collections.reverse(route);
            return route;
        }

        private boolean inWindow(TilePoint tile) {
            return tile.x() >= minX && tile.x() <= maxX && tile.y() >= minY && tile.y() <= maxY;
        }

        private int index(TilePoint tile) {
            return (tile.y() - minY) * windowWidth + (tile.x() - minX);
        }
    }
}
