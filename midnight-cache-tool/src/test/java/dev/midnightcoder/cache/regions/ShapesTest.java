package dev.midnightcoder.cache.regions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the tiles the line, rectangle and fill tools cover.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Painting shapes")
class ShapesTest {
    @Test
    @DisplayName("a line runs from one tile to the other with no gaps, either way round")
    void line() {
        var line = Shapes.line(new Cell(0, 0), new Cell(4, 2));
        assertEquals(new Cell(0, 0), line.getFirst());
        assertEquals(new Cell(4, 2), line.getLast());
        assertEquals(5, line.size());
        for (var i = 1; i < line.size(); i++) {
            assertTrue(Math.abs(line.get(i).x() - line.get(i - 1).x()) <= 1);
            assertTrue(Math.abs(line.get(i).y() - line.get(i - 1).y()) <= 1);
        }
        var backwards = Shapes.line(new Cell(4, 2), new Cell(0, 0));
        assertEquals(new Cell(4, 2), backwards.getFirst());
        assertEquals(new Cell(0, 0), backwards.getLast());
        assertEquals(line.size(), backwards.size());
        assertEquals(List.of(new Cell(3, 3)), Shapes.line(new Cell(3, 3), new Cell(3, 3)));
    }

    @Test
    @DisplayName("a rectangle covers every tile between its corners, whichever corners are given")
    void rectangle() {
        var cells = Shapes.rectangle(new Cell(3, 1), new Cell(1, 2));
        assertEquals(Set.of(new Cell(1, 1), new Cell(2, 1), new Cell(3, 1), new Cell(1, 2), new Cell(2, 2), new Cell(3, 2)),
            new HashSet<>(cells));
        assertEquals(6, cells.size());
    }

    @Test
    @DisplayName("a fill spreads through the same colour by the sides, not the corners")
    void fill() {
        var layer = MapLayer.filled(4, 4, 1);
        // A wall down column 2 splits the map; it touches (3, 0) only at a corner through (2, 1).
        for (var y = 0; y < 4; y++) {
            layer.set(new Cell(2, y), 2);
        }
        var cells = new HashSet<>(Shapes.fill(layer, new Cell(0, 0)));
        assertEquals(8, cells.size());
        assertTrue(cells.stream().allMatch(cell -> cell.x() < 2));
        assertEquals(List.of(), Shapes.fill(layer, new Cell(9, 9)));
    }
}
