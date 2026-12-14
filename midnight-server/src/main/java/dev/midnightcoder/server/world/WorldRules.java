package dev.midnightcoder.server.world;

import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.PathFinder;
import dev.midnightcoder.shared.world.RegionId;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.BiConsumer;

/**
 * Who is in the world and where: places players, takes routes, steps everyone a tile each tick, carries them across
 * region edges, and tells each player where they and everyone around them stand. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class WorldRules<K> {
    private static final Logger log = LoggerFactory.getLogger(WorldRules.class);

    /** A rule a player's step must keep besides the collision map, such as the tutorial's locked areas. */
    @FunctionalInterface
    public interface StepRule<K> {
        boolean allows(K key, ServerRegion region, TilePoint from, TilePoint to);
    }

    private final ServerWorld world;
    private final StepRule<K> stepRule;
    private final Map<K, Presence> players = new LinkedHashMap<>();
    private int nextIndex = 1;

    public WorldRules(ServerWorld world) {
        this(world, (_, _, _, _) -> true);
    }

    public WorldRules(ServerWorld world, StepRule<K> stepRule) {
        this.world = world;
        this.stepRule = stepRule;
    }

    /** Adds a player who has just logged in; nobody sees them until the game places them. */
    public Presence enter(K key, String username) {
        var presence = new Presence(nextIndex++, username);
        players.put(key, presence);
        return presence;
    }

    public void leave(K key) {
        players.remove(key);
    }

    /** @return every player in the world, placed or not yet */
    public List<K> players() {
        return List.copyOf(players.keySet());
    }

    /** @return where the player is, if they are in the world */
    public Optional<Presence> presence(K key) {
        return Optional.ofNullable(players.get(key));
    }

    /** Puts the player on the tile, or the nearest they can stand on; a region that doesn't exist is ignored. */
    public void place(K key, int regionId, TilePoint tile) {
        var presence = players.get(key);
        if (presence == null) {
            return;
        }
        world.region(regionId)
            .ifPresentOrElse(
                region -> presence.placeAt(region, inside(region, tile)),
                () -> log.debug("{} was to be placed in region {}, which doesn't exist", presence.username(), regionId)
            );
    }

    /**
     * Puts a player who just logged in where they last stood, or, for a new player or a place that no longer
     * exists, at Tutorial Island's arrival point.
     */
    public void placeAtLogin(K key, Optional<StoredPlace> stored) {
        var presence = players.get(key);
        if (presence == null) {
            return;
        }
        var region = stored.flatMap(place -> world.region(place.regionId()));
        if (region.isPresent()) {
            presence.placeAt(
                region.get(), inside(
                    region.get(), stored.get()
                        .tile()
                )
            );
            return;
        }
        world.region(RegionId.TUTORIAL_ISLAND)
            .ifPresentOrElse(
                island -> presence.placeAt(island, island.nearestWalkable(island.spawn())),
                () -> log.error("There is no Tutorial Island to start {} on", presence.username())
            );
    }

    /** @return where the player stands, to be kept; nothing before they are placed */
    public Optional<StoredPlace> place(K key) {
        return presence(key).filter(Presence::isPlaced)
            .map(presence -> new StoredPlace(
                presence.region()
                    .id(), presence.tile()
            ));
    }

    private static TilePoint inside(ServerRegion region, TilePoint tile) {
        return region.collision()
            .inBounds(tile.x(), tile.y())
            ? region.nearestWalkable(tile)
            : region.spawn();
    }

    /**
     * Sets the player off along the route. A route starting where the server doesn't have them yet, because a step
     * crossed it on the way, picks up from their tile; the steps are checked as they are taken. A route with no
     * steps stops the player on its start, which the game may already be stepping onto.
     */
    public void walk(K key, ClientPacket.WalkRoute walk) {
        var presence = players.get(key);
        if (presence == null || ! presence.isPlaced()) {
            return;
        }
        presence.acknowledge(walk.seq());
        if (walk.regionId() != presence.region()
            .id()) {
            // Sent before the game heard the server had moved the player on; the game follows the server's place.
            log.debug(
                "Ignored {}'s walk in region {}: they are in {}", presence.username(), walk.regionId(), presence.region()
                    .id()
            );
            return;
        }
        var steps = walk.steps();
        var route = new ArrayList<TilePoint>();
        if (! walk.start()
            .equals(presence.tile())) {
            var at = steps.indexOf(presence.tile());
            if (at >= 0) {
                steps = steps.subList(at + 1, steps.size());
            }
            else {
                var region = presence.region();
                route.addAll(PathFinder.find(region.collision(), region.width(), region.height(), presence.tile(), WalkGoal.tile(walk.start())));
            }
        }
        route.addAll(steps);
        presence.walk(route);
    }

    /** Sends a placed player to the region's arrival point, as by boat; a region that doesn't exist is ignored. */
    public void sendTo(K key, int regionId) {
        var presence = players.get(key);
        var region = world.region(regionId);
        if (presence != null && presence.isPlaced() && region.isPresent()) {
            presence.placeAt(
                region.get(), region.get()
                    .nearestWalkable(region.get()
                                         .spawn())
            );
        }
    }

    /** Steps every walking player one tile, then carries those who stopped on a region's edge across it. */
    public void tick() {
        for (var entry : players.entrySet()) {
            var presence = entry.getValue();
            if (! presence.isPlaced()) {
                continue;
            }
            var next = presence.nextStep();
            if (next != null) {
                step(entry.getKey(), presence, next);
            }
            if (! presence.isWalking()) {
                world.crossingFrom(presence.region(), presence.tile())
                    .ifPresent(place -> presence.placeAt(place.region(), place.tile()));
            }
        }
    }

    private void step(K key, Presence presence, TilePoint next) {
        var tile = presence.tile();
        if (presence.region()
                .collision()
                .canStep(tile.x(), tile.y(), next.x(), next.y()) && stepRule.allows(key, presence.region(), tile, next)) {
            presence.stepTo(next);
        }
        else {
            log.debug("Stopped {} at {}: can't step to {}", presence.username(), tile, next);
            presence.stop();
        }
    }

    /** Tells each placed player where they and the others in their region stand, when that has changed. */
    public void sync(BiConsumer<K, ServerPacket.PlayerSync> send) {
        for (var entry : players.entrySet()) {
            var presence = entry.getValue();
            if (! presence.isPlaced()) {
                continue;
            }
            var sync = new ServerPacket.PlayerSync(
                presence.ack(), presence.region()
                .id(), presence.tile(), presence.isWalking(), presence.skilling(), othersAround(presence)
            );
            if (! sync.equals(presence.lastSync())) {
                presence.synced(sync);
                send.accept(entry.getKey(), sync);
            }
        }
    }

    /** @return the other players in the region, nearest first, as many as one sync can carry */
    private List<ServerPacket.OtherPlayer> othersAround(Presence presence) {
        return players.values()
            .stream()
            .filter(other -> other != presence && other.isPlaced() && other.region() == presence.region())
            .sorted(Comparator.comparingInt((Presence other) -> other.tile()
                    .chebyshevDistance(presence.tile()))
                        .thenComparingInt(Presence::index))
            .limit(ServerPacket.PlayerSync.MAX_OTHERS)
            .map(Presence::asOther)
            .toList();
    }

    /** @return the regions with at least one player placed in them */
    public Set<ServerRegion> occupiedRegions() {
        var occupied = new HashSet<ServerRegion>();
        players.values()
            .stream()
            .filter(Presence::isPlaced)
            .forEach(presence -> occupied.add(presence.region()));
        return occupied;
    }

    /** Hands over each player placed in the world, with where they are. */
    public void forEachPlaced(BiConsumer<K, Presence> action) {
        players.forEach((key, presence) -> {
            if (presence.isPlaced()) {
                action.accept(key, presence);
            }
        });
    }

    public int count() {
        return players.size();
    }
}
