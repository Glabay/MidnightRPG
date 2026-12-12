package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.regions.Cell;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests where the world map puts each region.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("The world map's layout")
class WorldLayoutTest {
    @Test
    @DisplayName("connected regions keep their grid places inside a free ring; islands get their own column")
    void layout() {
        var island = region(0, -9, -9, false);
        var middle = region(1, 0, 0, true);
        var east = region(2, 1, 0, true);
        var layout = new WorldLayout(List.of(island, middle, east));

        assertEquals(new Cell(0, 0), slotOf(layout, island));
        assertEquals(new Cell(3, 1), slotOf(layout, middle));
        assertEquals(new Cell(4, 1), slotOf(layout, east));
        assertEquals(6, layout.columns());
        assertEquals(3, layout.rows());
    }

    @Test
    @DisplayName("a slot of the connected area, ring included, stands for a grid cell; the island column doesn't")
    void gridCells() {
        var layout = new WorldLayout(List.of(region(0, -9, -9, false), region(1, 0, 0, true)));
        assertEquals(Optional.of(new Cell(0, 0)), layout.gridCell(new Cell(3, 1)));
        assertEquals(Optional.of(new Cell(-1, -1)), layout.gridCell(new Cell(2, 0)));
        assertEquals(Optional.of(new Cell(1, 1)), layout.gridCell(new Cell(4, 2)));
        assertEquals(Optional.empty(), layout.gridCell(new Cell(0, 0)));
        assertEquals(Optional.empty(), layout.gridCell(new Cell(1, 0)));
        assertEquals(Optional.empty(), layout.gridCell(new Cell(5, 0)));
    }

    @Test
    @DisplayName("an empty world offers the middle of the grid")
    void empty() {
        var layout = new WorldLayout(List.of());
        assertEquals(Optional.of(new Cell(0, 0)), layout.gridCell(new Cell(1, 1)));
        assertTrue(layout.at(new Cell(1, 1)).isEmpty());
    }

    private static Cell slotOf(WorldLayout layout, RegionDefinition region) {
        return layout.placements().stream().filter(p -> p.region() == region).findFirst().orElseThrow().slot();
    }

    private static RegionDefinition region(int id, int x, int y, boolean connected) {
        var region = new RegionDefinition(id);
        region.setGridX(x);
        region.setGridY(y);
        region.setConnected(connected);
        return region;
    }
}
