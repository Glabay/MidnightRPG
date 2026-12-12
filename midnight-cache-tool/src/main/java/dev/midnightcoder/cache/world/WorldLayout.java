package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.regions.Cell;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where the world map puts each region, in slots one region across. Connected regions keep their places on the world
 * grid, with a free ring around them where new regions can go. Regions reached some other way, such as by boat, sit in a
 * column of their own on the left, as their grid place means nothing.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class WorldLayout {
    /** A region and the slot it is drawn in. */
    public record Placement(RegionDefinition region, Cell slot) {
    }

    private final List<Placement> placements = new ArrayList<>();
    /** The first column of the connected area, after the islands' column and a gap. */
    private final int gridStart;
    /** Added to a grid cell to give its slot. */
    private final int shiftX;
    private final int shiftY;
    private final int columns;
    private final int rows;

    public WorldLayout(List<RegionDefinition> regions) {
        var connected = regions.stream().filter(RegionDefinition::isConnected).toList();
        var islands = regions.stream().filter(region -> !region.isConnected()).toList();
        var minX = connected.stream().mapToInt(RegionDefinition::getGridX).min().orElse(0);
        var maxX = connected.stream().mapToInt(RegionDefinition::getGridX).max().orElse(0);
        var minY = connected.stream().mapToInt(RegionDefinition::getGridY).min().orElse(0);
        var maxY = connected.stream().mapToInt(RegionDefinition::getGridY).max().orElse(0);
        gridStart = islands.isEmpty() ? 0 : 2;
        shiftX = gridStart - (minX - 1);
        shiftY = 1 - minY;
        columns = gridStart + (maxX - minX + 3);
        rows = Math.max(maxY - minY + 3, islands.size());
        connected.forEach(region -> placements.add(new Placement(region,
            new Cell(region.getGridX() + shiftX, region.getGridY() + shiftY))));
        for (var i = 0; i < islands.size(); i++) {
            placements.add(new Placement(islands.get(i), new Cell(0, i)));
        }
    }

    public List<Placement> placements() {
        return List.copyOf(placements);
    }

    public int columns() {
        return columns;
    }

    public int rows() {
        return rows;
    }

    public Optional<Placement> at(Cell slot) {
        return placements.stream().filter(placement -> placement.slot().equals(slot)).findFirst();
    }

    /** @return the world grid cell a slot of the connected area stands for, or nothing for any other slot */
    public Optional<Cell> gridCell(Cell slot) {
        if (slot.x() < gridStart || slot.x() >= columns || slot.y() < 0 || slot.y() >= rows) {
            return Optional.empty();
        }
        return Optional.of(new Cell(slot.x() - shiftX, slot.y() - shiftY));
    }
}
