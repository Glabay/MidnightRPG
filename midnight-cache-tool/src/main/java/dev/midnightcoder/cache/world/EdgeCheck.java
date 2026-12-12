package dev.midnightcoder.cache.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.cache.regions.Cell;
import dev.midnightcoder.cache.regions.MapLayer;
import dev.midnightcoder.cache.regions.RegionDraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Finds where two neighbouring regions don't line up: a tile on one side of their shared edge players can walk on, with
 * a blocked tile across from it. Players crossing there are moved to the nearest open tile instead.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class EdgeCheck {
    /** Which edge of the region the mismatch is on. */
    public enum Side { EAST, SOUTH }

    /**
     * @param along the rows down an east edge, or the columns along a south edge, that don't line up
     */
    public record Mismatch(RegionDefinition region, Side side, List<Integer> along) {
    }

    private EdgeCheck() {
    }

    /**
     * @param drafts   the regions' maps, by region id; regions without maps are skipped
     * @param walkable the colours of ground tiles players can walk on
     */
    public static List<Mismatch> check(List<RegionDefinition> regions, Map<Integer, RegionDraft> drafts, Set<Integer> walkable) {
        var found = new ArrayList<Mismatch>();
        for (var region : regions) {
            var draft = drafts.get(region.getId());
            if (draft == null || !region.isConnected()) {
                continue;
            }
            neighbour(regions, drafts, region, 1, 0).map(east -> east(draft, east, walkable))
                .filter(rows -> !rows.isEmpty()).ifPresent(rows -> found.add(new Mismatch(region, Side.EAST, rows)));
            neighbour(regions, drafts, region, 0, 1).map(south -> south(draft, south, walkable))
                .filter(columns -> !columns.isEmpty()).ifPresent(columns -> found.add(new Mismatch(region, Side.SOUTH, columns)));
        }
        return found;
    }

    private static Optional<RegionDraft> neighbour(List<RegionDefinition> regions, Map<Integer, RegionDraft> drafts,
                                                             RegionDefinition region, int dx, int dy) {
        return regions.stream()
            .filter(other -> other.isConnected() && other.getGridX() == region.getGridX() + dx
                && other.getGridY() == region.getGridY() + dy)
            .findFirst()
            .map(other -> drafts.get(other.getId()));
    }

    static List<Integer> east(RegionDraft west, RegionDraft east, Set<Integer> walkable) {
        var rows = new ArrayList<Integer>();
        for (var y = 0; y < Math.min(west.height(), east.height()); y++) {
            if (open(west, new Cell(west.width() - 1, y), walkable) != open(east, new Cell(0, y), walkable)) {
                rows.add(y);
            }
        }
        return rows;
    }

    static List<Integer> south(RegionDraft north, RegionDraft south, Set<Integer> walkable) {
        var columns = new ArrayList<Integer>();
        for (var x = 0; x < Math.min(north.width(), south.width()); x++) {
            if (open(north, new Cell(x, north.height() - 1), walkable) != open(south, new Cell(x, 0), walkable)) {
                columns.add(x);
            }
        }
        return columns;
    }

    private static boolean open(RegionDraft draft, Cell cell, Set<Integer> walkable) {
        return walkable.contains(draft.layer(TileLayer.GROUND).get(cell))
            && draft.layer(TileLayer.OBJECT).get(cell) == MapLayer.EMPTY;
    }
}
