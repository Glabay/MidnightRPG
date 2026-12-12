package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.MapDefinition;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileLayer;

import java.io.IOException;
import java.util.List;

/**
 * A region's two maps while they are painted, written back to the cache's maps when saved.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class RegionDraft {
    private final RegionDefinition region;
    private final MapLayer ground;
    private final MapLayer objects;
    private Cell arrival;

    public RegionDraft(RegionDefinition region, MapLayer ground, MapLayer objects) {
        if (ground.width() != objects.width() || ground.height() != objects.height()) {
            throw new IllegalArgumentException("%s's ground map is %dx%d, but its object map is %dx%d".formatted(
                region.getName(), ground.width(), ground.height(), objects.width(), objects.height()));
        }
        this.region = region;
        this.ground = ground;
        this.objects = objects;
        this.arrival = new Cell(region.getSpawnX(), region.getSpawnY());
    }

    /** Reads the region's maps from the cache's maps. */
    public static RegionDraft load(RegionDefinition region, List<MapDefinition> maps) throws IOException {
        var ground = MapLayer.read(find(maps, region.getLandscapeMapId(), "ground").getPngData());
        var objects = MapLayer.read(find(maps, region.getObjectMapId(), "object").getPngData());
        return new RegionDraft(region, ground, objects);
    }

    /** Writes both maps back into the cache's maps, and the arrival tile into the region. */
    public void writeTo(List<MapDefinition> maps) throws IOException {
        find(maps, region.getLandscapeMapId(), "ground").setPngData(ground.png());
        find(maps, region.getObjectMapId(), "object").setPngData(objects.png());
        region.setSpawnX(arrival.x());
        region.setSpawnY(arrival.y());
    }

    private static MapDefinition find(List<MapDefinition> maps, String id, String which) throws IOException {
        return maps.stream()
            .filter(map -> map.getId().toString().equalsIgnoreCase(id.strip()))
            .findFirst()
            .orElseThrow(() -> new IOException("The region's %s map (%s) isn't in the cache".formatted(which, id)));
    }

    public RegionDefinition region() {
        return region;
    }

    public MapLayer layer(TileLayer layer) {
        return layer == TileLayer.GROUND ? ground : objects;
    }

    public int width() {
        return ground.width();
    }

    public int height() {
        return ground.height();
    }

    public Cell arrival() {
        return arrival;
    }

    /** Moves where players arrive, if the tile is on the map; the region takes it when the draft is written. */
    public void moveArrival(Cell cell) {
        if (ground.contains(cell)) {
            arrival = cell;
        }
    }
}
