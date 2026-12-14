package dev.midnightcoder.server.npc;

import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.PathFinder;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Every NPC in the world, spawned where the cache puts them. NPCs that wander walk about near home, but only in
 * regions with a player in them; the others wait until someone comes. Each player is told of the NPCs in their
 * region whenever any of them changed. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class NpcRules<K> {
    private static final Logger log = LoggerFactory.getLogger(NpcRules.class);
    /** An idle wandering NPC sets off about once every four seconds. */
    static final int WANDER_CHANCE = 7;
    static final int WANDER_RADIUS = 4;

    private final Map<ServerRegion, List<ServerNpc>> byRegion = new HashMap<>();
    private final Map<K, ServerPacket.NpcUpdate> sent = new HashMap<>();
    private final Random random;

    public NpcRules(ServerWorld world, List<NpcSpawnDefinition> spawns, List<NPCDefinition> definitions, Random random) {
        this.random = random;
        var byId = definitions.stream()
            .collect(Collectors.toMap(NPCDefinition::getId, Function.identity()));
        for (var spawn : spawns) {
            var definition = byId.get(spawn.getNpcId());
            var region = world.region(spawn.getRegionId());
            if (definition == null || region.isEmpty()) {
                log.warn(
                    "NPC spawn {} names NPC {} in region {}, one of which doesn't exist; left out", spawn.getId(), spawn.getNpcId(),
                    spawn.getRegionId()
                );
                continue;
            }
            // Monsters walk about when not fighting, as the game's own did.
            var wanders = spawn.isWander() || definition.getCombatLevel() > 0;
            var npc = new ServerNpc(
                spawn.getId(), definition, region.get(), new TilePoint(spawn.getTileX(), spawn.getTileY()), wanders,
                                    spawn.getDialogueId()
            );
            byRegion.computeIfAbsent(region.get(), _ -> new ArrayList<>())
                .add(npc);
        }
    }

    /** @return the NPCs in the region, in spawn order, gone ones too */
    public List<ServerNpc> in(ServerRegion region) {
        return byRegion.getOrDefault(region, List.of());
    }

    /** @return the NPC with that number in the region, if it is there to be fought */
    public Optional<ServerNpc> alive(ServerRegion region, int index) {
        return in(region).stream()
            .filter(npc -> npc.index() == index && npc.isAlive())
            .findFirst();
    }

    /**
     * Counts dying and gone NPCs on everywhere, then moves on the NPCs of every region a player is in by one tick.
     *
     * @param died told of each NPC on the tick it goes, so its drop can be rolled
     */
    public void tick(Set<ServerRegion> occupied, Consumer<ServerNpc> died) {
        byRegion.values()
            .forEach(npcs -> npcs.forEach(npc -> {
                if (npc.tickDeath()) {
                    died.accept(npc);
                }
            }));
        occupied.forEach(region -> in(region).stream()
            .filter(ServerNpc::isAlive)
            .forEach(this::tick));
    }

    private void tick(ServerNpc npc) {
        if (npc.isWalking()) {
            npc.step();
        }
        else if (npc.wanders() && ! npc.isFighting() && random.nextInt(WANDER_CHANCE) == 0) {
            wander(npc);
        }
    }

    /** Sets off for a random tile near home, the way the game's own NPCs did. */
    private void wander(ServerNpc npc) {
        var region = npc.region();
        var destination = npc.home()
            .step(random.nextInt(2 * WANDER_RADIUS + 1) - WANDER_RADIUS, random.nextInt(2 * WANDER_RADIUS + 1) - WANDER_RADIUS);
        if (! region.collision()
            .inBounds(destination.x(), destination.y())) {
            return;
        }
        npc.walk(PathFinder.find(region.collision(), region.width(), region.height(), npc.tile(), WalkGoal.tile(destination)));
    }

    /** Tells the player of the NPCs in their region, if any of them changed since they were last told. */
    public void sync(K key, Presence presence, BiConsumer<K, ServerPacket> send) {
        var region = presence.region();
        var update = new ServerPacket.NpcUpdate(
            region.id(), in(region).stream()
            .filter(ServerNpc::isShown)
            .map(ServerNpc::state)
            .toList()
        );
        if (! update.equals(sent.get(key))) {
            sent.put(key, update);
            send.accept(key, update);
        }
    }

    /** Forgets what a player who left was told. */
    public void leave(K key) {
        sent.remove(key);
    }
}
