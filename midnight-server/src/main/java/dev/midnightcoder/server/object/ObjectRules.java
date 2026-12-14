package dev.midnightcoder.server.object;

import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiConsumer;

/**
 * The objects that come and go in every region: rocks and trees that ran out and grow back, and fires that burn
 * down. They change the region's collision map as they come and go, and each player is told how their region
 * differs from its map whenever that changed. Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ObjectRules<K> {
    /** Five minutes: however many logs are added, a fire never holds more burn time than this. */
    public static final int MAX_BURN_TICKS = 500;

    private final ServerWorld world;
    private final Map<ServerRegion, Map<TilePoint, TimedObject>> changed = new HashMap<>();
    private final Map<K, ServerPacket.ObjectUpdate> sent = new HashMap<>();

    public ObjectRules(ServerWorld world) {
        this.world = world;
    }

    /** @return the id of what stands with its top-left on this tile now, if anything */
    public Optional<Integer> objectAt(ServerRegion region, TilePoint tile) {
        var timed = in(region).get(tile);
        if (timed != null) {
            return timed.objectId() == ServerPacket.ObjectChange.NONE
                ? Optional.empty()
                : Optional.of(timed.objectId());
        }
        return world.mapObject(region, tile);
    }

    /**
     * Swaps the map's object on the tile for another, or for nothing, until it grows back.
     *
     * @param replacementId what stands there meanwhile, or {@code ServerPacket.ObjectChange.NONE}
     */
    public void deplete(ServerRegion region, TilePoint tile, int replacementId, int respawnTicks) {
        var original = world.mapObject(region, tile);
        if (original.isEmpty() || in(region).containsKey(tile)) {
            return;
        }
        unblock(region, tile, original.get());
        block(region, tile, replacementId);
        changed.computeIfAbsent(region, _ -> new LinkedHashMap<>())
            .put(tile, new TimedObject(replacementId, Math.max(1, respawnTicks), Integer.MAX_VALUE));
    }

    /**
     * Lights a fire on a tile with nothing on it, not even a rock or tree that ran out.
     *
     * @return whether it was lit
     */
    public boolean light(ServerRegion region, TilePoint tile, int fireObjectId, int burnTicks) {
        if (world.mapObject(region, tile)
                .isPresent() || in(region).containsKey(tile)) {
            return false;
        }
        block(region, tile, fireObjectId);
        changed.computeIfAbsent(region, _ -> new LinkedHashMap<>())
            .put(tile, new TimedObject(fireObjectId, Math.max(1, burnTicks), MAX_BURN_TICKS));
        return true;
    }

    /** @return the fire burning on the tile, if one is */
    public Optional<TimedObject> fire(ServerRegion region, TilePoint tile) {
        return world.mapObject(region, tile)
            .isPresent()
            ? Optional.empty()
            : Optional.ofNullable(in(region).get(tile));
    }

    /** Burns fires down, and grows back what ran out, one tick on. */
    public void tick() {
        changed.forEach((region, objects) -> objects.entrySet()
            .removeIf(entry -> {
                if (! entry.getValue()
                    .tick()) {
                    return false;
                }
                unblock(region, entry.getKey(), entry.getValue()
                    .objectId()
                );
                world.mapObject(region, entry.getKey())
                    .ifPresent(original -> block(region, entry.getKey(), original));
                return true;
            }));
    }

    /** Tells the player how their region differs from its map, if that changed since they were last told. */
    public void sync(K key, Presence presence, BiConsumer<K, ServerPacket> send) {
        var region = presence.region();
        var changes = in(region).entrySet()
            .stream()
            .limit(ServerPacket.ObjectUpdate.MAX_CHANGES)
            .map(entry -> new ServerPacket.ObjectChange(
                entry.getKey(), entry.getValue()
                .objectId()
            ))
            .toList();
        var update = new ServerPacket.ObjectUpdate(region.id(), changes);
        if (! update.equals(sent.get(key))) {
            sent.put(key, update);
            send.accept(key, update);
        }
    }

    /** Forgets what a player who left was told. */
    public void leave(K key) {
        sent.remove(key);
    }

    private Map<TilePoint, TimedObject> in(ServerRegion region) {
        return changed.getOrDefault(region, Map.of());
    }

    private void block(ServerRegion region, TilePoint tile, int objectId) {
        if (objectId != ServerPacket.ObjectChange.NONE) {
            region.collision()
                .addObject(tile.x(), tile.y(), world.objectSize(objectId));
        }
    }

    private void unblock(ServerRegion region, TilePoint tile, int objectId) {
        if (objectId != ServerPacket.ObjectChange.NONE) {
            region.collision()
                .removeObject(tile.x(), tile.y(), world.objectSize(objectId));
        }
    }
}
