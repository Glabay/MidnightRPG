package dev.midnightcoder.server.world;

import dev.midnightcoder.shared.world.CollisionMap;
import dev.midnightcoder.shared.world.TilePoint;

/**
 * A region as the server sees it: where it sits in the world grid, where players arrive, and where they can walk.
 *
 * @param connected whether it joins its neighbours in the grid, so players can walk off its edges into them
 * @param spawn     where players arrive when brought here other than by walking
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ServerRegion(
    int id,
    String name,
    int gridX,
    int gridY,
    boolean connected,
    TilePoint spawn,
    CollisionMap collision
) {
    private static final int NEAREST_SEARCH_RADIUS = 6;

    public int width() {
        return collision.width();
    }

    public int height() {
        return collision.height();
    }

    /**
     * @return the tile itself when it can be walked on, otherwise the closest that can within a few tiles, or the
     * spawn point; the same search the game makes
     */
    public TilePoint nearestWalkable(TilePoint tile) {
        for (var radius = 0; radius <= NEAREST_SEARCH_RADIUS; radius++) {
            for (var dx = - radius; dx <= radius; dx++) {
                for (var dy = - radius; dy <= radius; dy++) {
                    var onRing = Math.abs(dx) == radius || Math.abs(dy) == radius;
                    if (onRing && collision.isWalkable(tile.x() + dx, tile.y() + dy)) {
                        return new TilePoint(tile.x() + dx, tile.y() + dy);
                    }
                }
            }
        }
        return spawn;
    }
}
