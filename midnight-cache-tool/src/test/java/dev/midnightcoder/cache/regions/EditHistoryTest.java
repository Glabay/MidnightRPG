package dev.midnightcoder.cache.regions;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests painting, undoing and redoing on a map.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Undo and redo")
class EditHistoryTest {
    private static final int GRASS = 0xFF00FF00;
    private static final int WATER = 0xFF0000FF;

    @Test
    @DisplayName("undo puts back what a stroke covered, redo paints it again")
    void undoRedo() {
        var layer = MapLayer.filled(3, 3, GRASS);
        var history = new EditHistory();
        var stroke = new Stroke(layer);
        stroke.paint(new Cell(0, 0), WATER);
        stroke.paint(new Cell(1, 0), WATER);
        history.record(stroke);

        assertTrue(history.undo());
        assertEquals(GRASS, layer.get(new Cell(0, 0)));
        assertEquals(GRASS, layer.get(new Cell(1, 0)));
        assertFalse(history.undo());

        assertTrue(history.redo());
        assertEquals(WATER, layer.get(new Cell(1, 0)));
        assertFalse(history.redo());
    }

    @Test
    @DisplayName("a tile painted twice in one stroke goes back to how it was before the stroke")
    void paintedTwice() {
        var layer = MapLayer.filled(1, 1, GRASS);
        var stroke = new Stroke(layer);
        stroke.paint(new Cell(0, 0), WATER);
        stroke.paint(new Cell(0, 0), 0xFF7F7F7F);
        var history = new EditHistory();
        history.record(stroke);
        history.undo();
        assertEquals(GRASS, layer.get(new Cell(0, 0)));
    }

    @Test
    @DisplayName("a stroke that changes nothing, or paints off the map, isn't kept")
    void nothingChanged() {
        var layer = MapLayer.filled(2, 2, GRASS);
        var stroke = new Stroke(layer);
        stroke.paint(new Cell(0, 0), GRASS);
        stroke.paint(new Cell(5, 5), WATER);
        var history = new EditHistory();
        history.record(stroke);
        assertFalse(history.undo());
    }

    @Test
    @DisplayName("painting after an undo drops what could have been redone")
    void newStrokeDropsRedo() {
        var layer = MapLayer.filled(2, 1, GRASS);
        var history = new EditHistory();
        history.record(painted(layer, new Cell(0, 0)));
        history.undo();
        history.record(painted(layer, new Cell(1, 0)));
        assertFalse(history.redo());
        assertEquals(GRASS, layer.get(new Cell(0, 0)));
    }

    @Test
    @DisplayName("only the newest strokes are kept")
    void limit() {
        var layer = MapLayer.filled(EditHistory.LIMIT + 5, 1, GRASS);
        var history = new EditHistory();
        for (var x = 0; x < EditHistory.LIMIT + 5; x++) {
            history.record(painted(layer, new Cell(x, 0)));
        }
        var undone = 0;
        while (history.undo()) {
            undone++;
        }
        assertEquals(EditHistory.LIMIT, undone);
        assertEquals(WATER, layer.get(new Cell(0, 0)));
    }

    private static Stroke painted(MapLayer layer, Cell cell) {
        var stroke = new Stroke(layer);
        stroke.paint(cell, WATER);
        return stroke;
    }
}
