package dev.midnightcoder.shared.world;

/**
 * A tile in a region, counted in whole tiles from the region's top-left corner.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record TilePoint(int x, int y) {

    public TilePoint step(int dx, int dy) {
        return new TilePoint(x + dx, y + dy);
    }

    /**
     * @return the number of 8-direction steps between the tiles on open ground
     */
    public int chebyshevDistance(TilePoint other) {
        return Math.max(Math.abs(x - other.x), Math.abs(y - other.y));
    }
}
