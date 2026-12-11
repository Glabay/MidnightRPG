package dev.midnightcoder.shared.world;

import java.util.function.IntConsumer;

/**
 * Which tiles of a region can be walked on. Ground that can't be walked on, such as water and walls, is fixed
 * when the region loads; objects come and go as trees are cut down and fires are lit, so each tile counts the
 * objects standing on it.
 *
 * <p>Steps go in 8 directions. A diagonal step needs both tiles beside it to be open too, so mobs never cut a
 * corner past a wall or a tree.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CollisionMap implements StepRule {
    private final int width;
    private final int height;
    private final boolean[] blockedGround;
    private final int[] objects;

    public CollisionMap(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("A collision map needs a positive size, not %dx%d".formatted(width, height));
        }
        this.width = width;
        this.height = height;
        this.blockedGround = new boolean[width * height];
        this.objects = new int[width * height];
    }

    public int width() {
        return width;
    }

    public int height() {
        return height;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height;
    }

    public void setGroundBlocked(int x, int y, boolean blocked) {
        blockedGround[index(x, y)] = blocked;
    }

    /**
     * Marks the square of tiles an object of the given size covers, from its top-left tile, as blocked.
     */
    public void addObject(int x, int y, int size) {
        forFootprint(x, y, size, i -> objects[i]++);
    }

    /**
     * Undoes {@link #addObject} for an object that has gone.
     */
    public void removeObject(int x, int y, int size) {
        forFootprint(x, y, size, i -> objects[i] = Math.max(0, objects[i] - 1));
    }

    /**
     * @return true when the tile is inside the region, its ground can be walked on and nothing stands on it
     */
    public boolean isWalkable(int x, int y) {
        if (!inBounds(x, y)) {
            return false;
        }
        var i = index(x, y);
        return !blockedGround[i] && objects[i] == 0;
    }

    @Override
    public boolean canStep(int fromX, int fromY, int toX, int toY) {
        var dx = toX - fromX;
        var dy = toY - fromY;
        if (Math.abs(dx) > 1 || Math.abs(dy) > 1 || (dx == 0 && dy == 0) || !isWalkable(toX, toY)) {
            return false;
        }
        return dx == 0 || dy == 0 || (isWalkable(fromX + dx, fromY) && isWalkable(fromX, fromY + dy));
    }

    private void forFootprint(int x, int y, int size, IntConsumer action) {
        for (var tx = x; tx < x + Math.max(1, size); tx++) {
            for (var ty = y; ty < y + Math.max(1, size); ty++) {
                if (inBounds(tx, ty)) {
                    action.accept(index(tx, ty));
                }
            }
        }
    }

    private int index(int x, int y) {
        if (!inBounds(x, y)) {
            throw new IndexOutOfBoundsException("Tile (%d, %d) is outside the %dx%d map".formatted(x, y, width, height));
        }
        return y * width + x;
    }
}
