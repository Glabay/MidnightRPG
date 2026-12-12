package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.shared.world.EdgeCrossing;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The regions of the world. Each is loaded the first time the player enters it and then kept, so its NPCs
 * are where the player left them on the way back.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class World {
    /** A place in a region to move the player to. */
    public record Destination(int regionId, Vec2i tile) {
    }

    private final GameContext context;
    private final GameServices gameServices;
    private final WorldGrid grid;
    private final Map<Integer, Region> loaded = new HashMap<>();

    public World(GameContext context, GameServices gameServices) {
        this.context = context;
        this.gameServices = gameServices;
        this.grid = new WorldGrid(gameServices.cacheReader().getRegions());
    }

    public Region region(int regionId) {
        return loaded.computeIfAbsent(regionId, id -> new Region(definition(id), context, gameServices));
    }

    private RegionDefinition definition(int regionId) {
        return gameServices.cacheReader().getRegion(regionId)
            .orElseThrow(() -> new IllegalStateException("Region %d isn't in the cache".formatted(regionId)));
    }

    /**
     * @return where a player arrives when brought to the region other than by walking
     */
    public Destination arrivalPoint(int regionId) {
        var definition = definition(regionId);
        return new Destination(regionId, new Vec2i(definition.getSpawnX(), definition.getSpawnY()));
    }

    /**
     * @return the neighbouring region and tile a player standing on this tile walks into, if it is on an edge
     * that leads somewhere
     */
    public Optional<Destination> crossingFrom(Region region, int tileX, int tileY) {
        return EdgeCrossing.at(tileX, tileY, region.getMapWidth(), region.getMapHeight())
            .flatMap(crossing -> grid.neighbour(region.getDefinition(), crossing.side())
                .map(neighbour -> new Destination(neighbour.getId(), new Vec2i(crossing.arrivalX(), crossing.arrivalY()))));
    }
}
