package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.MapDefinition;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests reading a region's maps from the cache's maps and writing them back.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("A region being painted")
class RegionDraftTest {
    private static final int GRASS = 0xFF00FF00;
    private static final int TREE = 0xFF4A883A;

    @Test
    @DisplayName("painted maps are written back as pictures the server can read, transparent where empty")
    void roundTrip() throws IOException {
        var groundMap = new MapDefinition(UUID.randomUUID(), MapLayer.filled(4, 3, GRASS).png());
        var objectMap = new MapDefinition(UUID.randomUUID(), MapLayer.filled(4, 3, MapLayer.EMPTY).png());
        var maps = List.of(groundMap, objectMap);
        var region = region(groundMap.getId(), objectMap.getId());

        var draft = RegionDraft.load(region, maps);
        draft.layer(TileLayer.OBJECT).set(new Cell(3, 2), TREE);
        draft.moveArrival(new Cell(1, 2));
        assertEquals(0, region.getSpawnX(), "The region keeps its arrival tile until the draft is written");
        draft.writeTo(maps);

        var again = RegionDraft.load(region, maps);
        assertEquals(4, again.width());
        assertEquals(3, again.height());
        assertEquals(TREE, again.layer(TileLayer.OBJECT).get(new Cell(3, 2)));
        assertEquals(MapLayer.EMPTY, again.layer(TileLayer.OBJECT).get(new Cell(0, 0)));
        assertEquals(GRASS, again.layer(TileLayer.GROUND).get(new Cell(1, 1)));
        assertEquals(new Cell(1, 2), again.arrival());
    }

    @Test
    @DisplayName("a region whose map isn't in the cache can't be opened")
    void missingMap() throws IOException {
        var groundMap = new MapDefinition(UUID.randomUUID(), MapLayer.filled(2, 2, GRASS).png());
        var region = region(groundMap.getId(), UUID.randomUUID());
        assertThrows(IOException.class, () -> RegionDraft.load(region, List.of(groundMap)));
    }

    @Test
    @DisplayName("maps of different sizes are refused")
    void sizesMustMatch() {
        var region = new RegionDefinition(0);
        assertThrows(IllegalArgumentException.class,
            () -> new RegionDraft(region, MapLayer.filled(2, 2, GRASS), MapLayer.filled(3, 2, MapLayer.EMPTY)));
    }

    @Test
    @DisplayName("the arrival tile moves only to a tile on the map")
    void arrival() {
        var draft = new RegionDraft(new RegionDefinition(0), MapLayer.filled(5, 5, GRASS), MapLayer.filled(5, 5, 0));
        draft.moveArrival(new Cell(2, 3));
        draft.moveArrival(new Cell(5, 0));
        assertEquals(new Cell(2, 3), draft.arrival());
    }

    private static RegionDefinition region(UUID ground, UUID objects) {
        var region = new RegionDefinition(0);
        region.setLandscapeMapId(ground.toString());
        region.setObjectMapId(objects.toString());
        return region;
    }
}
