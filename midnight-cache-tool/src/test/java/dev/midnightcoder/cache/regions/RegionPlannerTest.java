package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.MapDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests making and removing regions.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Making and removing regions")
class RegionPlannerTest {
    @Test
    @DisplayName("a new region is grass with no objects, the usual size, arriving in its middle, on its cell")
    void create() throws IOException {
        var regions = new ArrayList<RegionDefinition>();
        var maps = new ArrayList<MapDefinition>();
        var region = RegionPlanner.create(regions, maps, "  Misty Vale ", new Cell(3, 1));

        assertEquals(List.of(region), regions);
        assertEquals(0, region.getId());
        assertEquals("Misty Vale", region.getName());
        assertEquals(new Cell(3, 1), new Cell(region.getGridX(), region.getGridY()));
        assertTrue(region.isConnected());
        assertEquals(2, maps.size());
        assertEquals("misty_vale_landscape.png", maps.get(0).getFileName());

        var draft = RegionDraft.load(region, maps);
        assertEquals(RegionPlanner.WIDTH, draft.width());
        assertEquals(RegionPlanner.HEIGHT, draft.height());
        assertEquals(RegionPlanner.GRASS, draft.layer(TileLayer.GROUND).get(new Cell(95, 113)));
        assertEquals(MapLayer.EMPTY, draft.layer(TileLayer.OBJECT).get(new Cell(0, 0)));
        assertEquals(new Cell(48, 57), draft.arrival());
    }

    @Test
    @DisplayName("a taken cell or a blank name is refused, and nothing is added")
    void refused() throws IOException {
        var regions = new ArrayList<RegionDefinition>();
        var maps = new ArrayList<MapDefinition>();
        RegionPlanner.create(regions, maps, "First", new Cell(0, 0));
        assertThrows(IllegalArgumentException.class, () -> RegionPlanner.create(regions, maps, "Second", new Cell(0, 0)));
        assertThrows(IllegalArgumentException.class, () -> RegionPlanner.create(regions, maps, " ", new Cell(1, 0)));
        assertEquals(1, regions.size());
        assertEquals(2, maps.size());
    }

    @Test
    @DisplayName("the suggested cell is free, beside a connected region, and nearest the middle")
    void suggest() {
        assertEquals(new Cell(0, 0), RegionPlanner.suggest(List.of()));
        var island = region(0, -9, -9);
        island.setConnected(false);
        var regions = List.of(island, region(1, 0, 0), region(2, 1, 0));
        assertEquals(new Cell(0, -1), RegionPlanner.suggest(regions));
    }

    @Test
    @DisplayName("only the newest region, with no NPC spawns, that the code doesn't name, can be removed")
    void whyNotDelete() {
        var regions = new ArrayList<RegionDefinition>();
        for (var id = 0; id < 7; id++) {
            regions.add(region(id, id, 0));
        }
        var spawn = new NpcSpawnDefinition(0);
        spawn.setRegionId(6);

        assertTrue(RegionPlanner.whyNotDelete(regions, List.of(), regions.get(3)).isPresent());
        assertTrue(RegionPlanner.whyNotDelete(regions, List.of(spawn), regions.get(6)).isPresent());
        assertEquals(Optional.empty(), RegionPlanner.whyNotDelete(regions, List.of(), regions.get(6)));
        assertTrue(RegionPlanner.whyNotDelete(regions.subList(0, 6), List.of(), regions.get(5)).isPresent());
    }

    @Test
    @DisplayName("removing a region removes its maps too")
    void delete() throws IOException {
        var regions = new ArrayList<RegionDefinition>();
        var maps = new ArrayList<MapDefinition>();
        RegionPlanner.create(regions, maps, "Kept", new Cell(0, 0));
        var gone = RegionPlanner.create(regions, maps, "Gone", new Cell(1, 0));

        RegionPlanner.delete(regions, maps, gone);
        assertEquals(1, regions.size());
        assertEquals(2, maps.size());
        assertDoesNotThrow(() -> RegionDraft.load(regions.getFirst(), maps));
    }

    private static RegionDefinition region(int id, int x, int y) {
        var region = new RegionDefinition(id);
        region.setName("Region " + id);
        region.setGridX(x);
        region.setGridY(y);
        return region;
    }
}
