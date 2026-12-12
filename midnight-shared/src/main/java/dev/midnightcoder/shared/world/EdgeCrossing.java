package dev.midnightcoder.shared.world;

import java.util.Optional;

/**
 * Works out when a player has walked onto the edge of a map, and where they come out in the neighbouring
 * region. Neighbouring regions are the same size, so the player keeps their row or column.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record EdgeCrossing(Side side, int arrivalX, int arrivalY) {

    public enum Side {
        NORTH(0, -1), SOUTH(0, 1), WEST(-1, 0), EAST(1, 0);

        private final int gridDx;
        private final int gridDy;

        Side(int gridDx, int gridDy) {
            this.gridDx = gridDx;
            this.gridDy = gridDy;
        }

        public int gridDx() {
            return gridDx;
        }

        public int gridDy() {
            return gridDy;
        }
    }

    /**
     * @return the crossing when the tile is on the map's outer edge. The arrival tile is one in from the neighbour's
     * opposite edge, so the player isn't sent straight back.
     */
    public static Optional<EdgeCrossing> at(int tileX, int tileY, int width, int height) {
        if (tileX <= 0) {
            return Optional.of(new EdgeCrossing(Side.WEST, width - 2, tileY));
        }
        if (tileX >= width - 1) {
            return Optional.of(new EdgeCrossing(Side.EAST, 1, tileY));
        }
        if (tileY <= 0) {
            return Optional.of(new EdgeCrossing(Side.NORTH, tileX, height - 2));
        }
        if (tileY >= height - 1) {
            return Optional.of(new EdgeCrossing(Side.SOUTH, tileX, 1));
        }
        return Optional.empty();
    }
}
