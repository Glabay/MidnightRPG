package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.MapLayer;
import dev.midnightcoder.cache.regions.RegionDraft;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests finding edges where neighbouring regions don't line up.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Checking region edges")
class EdgeCheckTest {
    private static final int GRASS = 0xFF00FF00;
    private static final int WATER = 0xFF0000FF;
    private static final int TREE = 0xFF4A883A;

    @Test
    @DisplayName("open beside open, or blocked beside blocked, lines up; open beside blocked, water or an object, doesn't")
    void mismatches() {
        var west = region(0, 0, 0);
        var east = region(1, 1, 0);
        var south = region(2, 0, 1);
        var westMaps = draft(west);
        var eastMaps = draft(east);
        var southMaps = draft(south);
        westMaps.layer(TileLayer.GROUND).set(new Cell(3, 0), WATER);
        eastMaps.layer(TileLayer.GROUND).set(new Cell(0, 0), WATER);
        eastMaps.layer(TileLayer.GROUND).set(new Cell(0, 2), WATER);
        westMaps.layer(TileLayer.OBJECT).set(new Cell(3, 1), TREE);
        southMaps.layer(TileLayer.OBJECT).set(new Cell(2, 0), TREE);

        var found = EdgeCheck.check(List.of(west, east, south), Map.of(0, westMaps, 1, eastMaps, 2, southMaps), Set.of(GRASS));

        assertEquals(List.of(new EdgeCheck.Mismatch(west, EdgeCheck.Side.EAST, List.of(1, 2)),
            new EdgeCheck.Mismatch(west, EdgeCheck.Side.SOUTH, List.of(2))), found);
    }

    @Test
    @DisplayName("regions that aren't connected, or have no maps, are left out")
    void skipped() {
        var west = region(0, 0, 0);
        var east = region(1, 1, 0);
        east.setConnected(false);
        var eastMaps = draft(east);
        eastMaps.layer(TileLayer.GROUND).set(new Cell(0, 0), WATER);
        assertEquals(List.of(), EdgeCheck.check(List.of(west, east), Map.of(0, draft(west), 1, eastMaps), Set.of(GRASS)));
        assertEquals(List.of(), EdgeCheck.check(List.of(west, region(1, 1, 0)), Map.of(0, draft(west)), Set.of(GRASS)));
    }

    private static RegionDraft draft(RegionDefinition region) {
        return new RegionDraft(region, MapLayer.filled(4, 3, GRASS), MapLayer.filled(4, 3, MapLayer.EMPTY));
    }

    private static RegionDefinition region(int id, int x, int y) {
        var region = new RegionDefinition(id);
        region.setGridX(x);
        region.setGridY(y);
        return region;
    }
}
