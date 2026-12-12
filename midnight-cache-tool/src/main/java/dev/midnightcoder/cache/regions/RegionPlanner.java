package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.MapDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.cache.model.RegionDefinition;

import java.io.IOException;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Making and removing regions. Every region is the same size, so walking off one edge leads onto the next, and each
 * sits on its own cell of the world grid.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class RegionPlanner {
    /** Every region's size in tiles. */
    public static final int WIDTH = 96;
    public static final int HEIGHT = 114;
    /** The grass tile a new region's ground is covered with. */
    public static final int GRASS = 0xFF00FF00;
    /** Tutorial Island and Highmoor, which the game and server refer to by id. */
    static final Set<Integer> NAMED_IN_CODE = Set.of(0, 5);

    private RegionPlanner() {
    }

    /** @return the region on that cell of the world grid, if any */
    public static Optional<RegionDefinition> at(List<RegionDefinition> regions, Cell grid) {
        return regions.stream().filter(region -> region.getGridX() == grid.x() && region.getGridY() == grid.y()).findFirst();
    }

    /** @return a free cell beside a connected region, nearest the middle of the world, or the middle if there are none */
    public static Cell suggest(List<RegionDefinition> regions) {
        return regions.stream()
            .filter(RegionDefinition::isConnected)
            .flatMap(region -> Stream.of(new Cell(region.getGridX() + 1, region.getGridY()),
                new Cell(region.getGridX() - 1, region.getGridY()), new Cell(region.getGridX(), region.getGridY() + 1),
                new Cell(region.getGridX(), region.getGridY() - 1)))
            .filter(cell -> at(regions, cell).isEmpty())
            .min(Comparator.comparingInt((Cell cell) -> Math.abs(cell.x()) + Math.abs(cell.y()))
                .thenComparingInt(Cell::y).thenComparingInt(Cell::x))
            .orElse(new Cell(0, 0));
    }

    /**
     * Adds a region on the cell, covered in grass with no objects, players arriving in its middle, and its two maps.
     *
     * @return the new region
     * @throws IllegalArgumentException when the name is blank or the cell is taken
     */
    public static RegionDefinition create(List<RegionDefinition> regions, List<MapDefinition> maps, String name, Cell grid)
        throws IOException {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("A region needs a name");
        }
        var taken = at(regions, grid);
        if (taken.isPresent()) {
            throw new IllegalArgumentException("%s is already at %d, %d".formatted(taken.get().getName(), grid.x(), grid.y()));
        }
        var file = name.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_");
        var ground = map(file + "_landscape.png", MapLayer.filled(WIDTH, HEIGHT, GRASS));
        var objects = map(file + "_objects.png", MapLayer.filled(WIDTH, HEIGHT, MapLayer.EMPTY));
        var region = new RegionDefinition(regions.size());
        region.setName(name.strip());
        region.setLandscapeMapId(ground.getId().toString());
        region.setObjectMapId(objects.getId().toString());
        region.setGridX(grid.x());
        region.setGridY(grid.y());
        region.setConnected(true);
        region.setSpawnX(WIDTH / 2);
        region.setSpawnY(HEIGHT / 2);
        maps.add(ground);
        maps.add(objects);
        regions.add(region);
        return region;
    }

    private static MapDefinition map(String fileName, MapLayer layer) throws IOException {
        var map = new MapDefinition(UUID.randomUUID(), layer.png());
        map.setFileName(fileName);
        return map;
    }

    /** @return why the region can't be removed, or nothing when it can */
    public static Optional<String> whyNotDelete(List<RegionDefinition> regions, List<NpcSpawnDefinition> spawns,
                                                RegionDefinition region) {
        if (NAMED_IN_CODE.contains(region.getId())) {
            return Optional.of(region.getName() + " is named in the game's code, so it must stay.");
        }
        if (regions.isEmpty() || regions.getLast() != region) {
            return Optional.of("Only the newest region (%s) can be removed: a region's id is its place in the list, and NPC"
                .formatted(regions.isEmpty() ? "none" : regions.getLast().getName())
                + " spawns and players' saves refer to regions by id.");
        }
        var count = spawns.stream().filter(spawn -> spawn.getRegionId() == region.getId()).count();
        if (count > 0) {
            return Optional.of("%d NPC spawns are in %s. Remove them first.".formatted(count, region.getName()));
        }
        return Optional.empty();
    }

    /** Removes the region, and its maps unless another region uses them. Check {@link #whyNotDelete} first. */
    public static void delete(List<RegionDefinition> regions, List<MapDefinition> maps, RegionDefinition region) {
        regions.remove(region);
        for (var mapId : List.of(region.getLandscapeMapId(), region.getObjectMapId())) {
            var shared = regions.stream()
                .anyMatch(other -> other.getLandscapeMapId().equals(mapId) || other.getObjectMapId().equals(mapId));
            if (!shared) {
                maps.removeIf(map -> map.getId().toString().equalsIgnoreCase(mapId));
            }
        }
    }
}
