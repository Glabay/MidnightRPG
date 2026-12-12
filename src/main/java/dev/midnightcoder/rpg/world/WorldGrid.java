package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.shared.world.EdgeCrossing;

import java.util.List;
import java.util.Optional;

/**
 * How the connected regions are laid out on the world grid.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class WorldGrid {
    private final List<RegionDefinition> regions;

    public WorldGrid(List<RegionDefinition> regions) {
        this.regions = List.copyOf(regions);
    }

    /**
     * @return the connected region next to this one on that side; none for an unconnected region or the world's edge
     */
    public Optional<RegionDefinition> neighbour(RegionDefinition region, EdgeCrossing.Side side) {
        if (!region.isConnected()) {
            return Optional.empty();
        }
        var x = region.getGridX() + side.gridDx();
        var y = region.getGridY() + side.gridDy();
        return regions.stream()
            .filter(other -> other.isConnected() && other.getGridX() == x && other.getGridY() == y)
            .findFirst();
    }
}
