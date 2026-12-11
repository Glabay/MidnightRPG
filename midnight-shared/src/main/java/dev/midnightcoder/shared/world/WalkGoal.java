package dev.midnightcoder.shared.world;

/**
 * Where a walk is trying to get to: a tile, the side of something, or within range of it.
 *
 * <p>When the goal can't be reached, the walk goes as close as it can instead, so {@link #distance} ranks the
 * tiles that were reached.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface WalkGoal {

    /** @return true when standing on this tile completes the walk */
    boolean isReachedAt(int x, int y);

    /** @return how far the tile is from the goal, for picking the closest tile when the goal can't be reached */
    int distance(int x, int y);

    /** Walking onto one tile, as for the ground or a ground item. */
    static WalkGoal tile(TilePoint tile) {
        return new Tile(tile);
    }

    /** Standing beside something that covers a square of tiles, as for talking to an NPC or cutting a tree. */
    static WalkGoal beside(TilePoint corner, int size) {
        return new WithinRange(corner, Math.max(1, size), 1);
    }

    /** Standing within reach of something, as for an attack with a bow or a spell. */
    static WalkGoal withinRange(TilePoint corner, int size, int range) {
        return new WithinRange(corner, Math.max(1, size), Math.max(1, range));
    }

    record Tile(TilePoint tile) implements WalkGoal {
        @Override
        public boolean isReachedAt(int x, int y) {
            return tile.x() == x && tile.y() == y;
        }

        @Override
        public int distance(int x, int y) {
            var dx = tile.x() - x;
            var dy = tile.y() - y;
            return dx * dx + dy * dy;
        }
    }

    /**
     * Reached anywhere within {@code range} tiles of the square, but not on the square itself.
     */
    record WithinRange(TilePoint corner, int size, int range) implements WalkGoal {
        @Override
        public boolean isReachedAt(int x, int y) {
            var gap = gap(x, y);
            return gap >= 1 && gap <= range;
        }

        @Override
        public int distance(int x, int y) {
            var dx = axisGap(x, corner.x());
            var dy = axisGap(y, corner.y());
            return dx * dx + dy * dy;
        }

        private int gap(int x, int y) {
            return Math.max(axisGap(x, corner.x()), axisGap(y, corner.y()));
        }

        private int axisGap(int value, int start) {
            if (value < start) {
                return start - value;
            }
            return Math.max(0, value - (start + size - 1));
        }
    }
}
