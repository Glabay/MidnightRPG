package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.tiles.TileImages;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests which tiles the canvas shows as blocked, the same rule the server walks by.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Blocked tiles on the canvas")
class RegionRendererTest {
    private static final int GRASS = 0xFF00FF00;
    private static final int WATER = 0xFF0000FF;
    private static final int TREE = 0xFF4A883A;

    @Test
    @DisplayName("ground that can't be walked on, ground with no tile, and any object block the way")
    void blocked() {
        var renderer = new RegionRenderer(new TileImages(null), List.of(
            tile(0, GRASS, TileLayer.GROUND, true), tile(1, WATER, TileLayer.GROUND, false), tile(2, TREE, TileLayer.OBJECT, false)));
        var draft = new RegionDraft(new RegionDefinition(0), MapLayer.filled(4, 1, GRASS), MapLayer.filled(4, 1, MapLayer.EMPTY));
        draft.layer(TileLayer.GROUND).set(new Cell(1, 0), WATER);
        draft.layer(TileLayer.GROUND).set(new Cell(2, 0), 0xFF123456);
        draft.layer(TileLayer.OBJECT).set(new Cell(3, 0), TREE);

        assertFalse(renderer.isBlocked(draft, new Cell(0, 0)));
        assertTrue(renderer.isBlocked(draft, new Cell(1, 0)));
        assertTrue(renderer.isBlocked(draft, new Cell(2, 0)));
        assertTrue(renderer.isBlocked(draft, new Cell(3, 0)));
        assertEquals("Tree", renderer.tileAt(draft.layer(TileLayer.OBJECT), new Cell(3, 0)).orElseThrow().getName());
        assertTrue(renderer.tileAt(draft.layer(TileLayer.GROUND), new Cell(9, 0)).isEmpty());
    }

    private static TileDefinition tile(int id, int argb, TileLayer layer, boolean walkable) {
        var tile = new TileDefinition(id);
        tile.setName(argb == TREE ? "Tree" : "Ground " + id);
        tile.setColorHex(TileDefinition.hexOf(argb));
        tile.setLayer(layer);
        tile.setWalkable(walkable);
        return tile;
    }
}
