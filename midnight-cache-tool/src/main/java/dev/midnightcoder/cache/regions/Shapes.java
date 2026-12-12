package dev.midnightcoder.cache.regions;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/**
 * The tiles the region canvas's tools cover.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Shapes {
    private Shapes() {
    }

    /** @return every tile on a straight line from one tile to the other, both included */
    public static List<Cell> line(Cell from, Cell to) {
        var cells = new ArrayList<Cell>();
        int x = from.x(), y = from.y();
        int dx = Math.abs(to.x() - x), dy = -Math.abs(to.y() - y);
        int stepX = x < to.x() ? 1 : -1, stepY = y < to.y() ? 1 : -1;
        var error = dx + dy;
        while (true) {
            cells.add(new Cell(x, y));
            if (x == to.x() && y == to.y()) {
                return cells;
            }
            var doubled = 2 * error;
            if (doubled >= dy) {
                error += dy;
                x += stepX;
            }
            if (doubled <= dx) {
                error += dx;
                y += stepY;
            }
        }
    }

    /** @return every tile of the rectangle with these two corners */
    public static List<Cell> rectangle(Cell corner, Cell opposite) {
        var cells = new ArrayList<Cell>();
        for (var y = Math.min(corner.y(), opposite.y()); y <= Math.max(corner.y(), opposite.y()); y++) {
            for (var x = Math.min(corner.x(), opposite.x()); x <= Math.max(corner.x(), opposite.x()); x++) {
                cells.add(new Cell(x, y));
            }
        }
        return cells;
    }

    /** @return the tile and every tile of its colour joined to it through their sides */
    public static List<Cell> fill(MapLayer layer, Cell start) {
        if (!layer.contains(start)) {
            return List.of();
        }
        var colour = layer.get(start);
        var found = new HashSet<Cell>();
        var waiting = new ArrayDeque<Cell>();
        waiting.add(start);
        while (!waiting.isEmpty()) {
            var cell = waiting.poll();
            if (!layer.contains(cell) || layer.get(cell) != colour || !found.add(cell)) {
                continue;
            }
            waiting.add(new Cell(cell.x() + 1, cell.y()));
            waiting.add(new Cell(cell.x() - 1, cell.y()));
            waiting.add(new Cell(cell.x(), cell.y() + 1));
            waiting.add(new Cell(cell.x(), cell.y() - 1));
        }
        return List.copyOf(found);
    }
}
