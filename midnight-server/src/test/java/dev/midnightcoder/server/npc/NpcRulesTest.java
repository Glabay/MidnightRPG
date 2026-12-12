package dev.midnightcoder.server.npc;

import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static dev.midnightcoder.server.TestServers.EAST_REGION;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for {@link NpcRules}: spawning, wandering, and telling players of the NPCs around them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class NpcRulesTest {
    private static final int CITIZEN = 17;
    private static final int GUARD = 18;
    private static final TilePoint HOME = new TilePoint(5, 5);

    private static ServerWorld world;

    private final ScriptedRandom random = new ScriptedRandom();
    private final List<ServerPacket.NpcUpdate> sent = new ArrayList<>();
    private final List<ServerNpc> gone = new ArrayList<>();
    private NpcRules<String> rules;

    @BeforeAll
    static void loadWorld(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        world = ServerWorld.load(cache);
    }

    @Test
    @DisplayName("NPCs spawn at home with full health; a spawn naming an unknown NPC or region is left out")
    void spawns() {
        spawn();
        var west = rules.in(world.region(WEST_REGION).orElseThrow());
        assertEquals(List.of(new ServerPacket.NpcState(1, CITIZEN, HOME, 10, 10, "citizen_market"),
            new ServerPacket.NpcState(2, GUARD, new TilePoint(8, 6), 20, 20, "")), west.stream().map(ServerNpc::state).toList());
        assertTrue(rules.in(world.region(EAST_REGION).orElseThrow()).isEmpty());
    }

    @Test
    @DisplayName("a wandering NPC walks a tile a tick to a tile near home; one that doesn't wander stays put")
    void wanders() {
        spawn();
        var west = world.region(WEST_REGION).orElseThrow();
        random.script(0, 6, 4);
        rules.tick(Set.of(west), gone::add);
        rules.tick(Set.of(west), gone::add);
        assertEquals(new TilePoint(6, 5), citizen().tile());
        rules.tick(Set.of(west), gone::add);
        assertEquals(new TilePoint(7, 5), citizen().tile());
        assertFalse(citizen().isWalking());
        assertEquals(new TilePoint(8, 6), rules.in(west).get(1).tile(), "the guard doesn't wander");
    }

    @Test
    @DisplayName("NPCs in a region with nobody in it wait")
    void emptyRegionsWait() {
        spawn();
        random.script(0, 6, 4);
        rules.tick(Set.of(), gone::add);
        assertEquals(HOME, citizen().tile());
        assertEquals(3, random.left(), "nothing was rolled for them");
    }

    @Test
    @DisplayName("a killed NPC lies dying for its death delay, is gone for its respawn time, then is back at home")
    void deathAndRespawn() {
        spawn();
        var west = world.region(WEST_REGION).orElseThrow();
        var guard = rules.in(west).get(1);
        guard.hit(20);
        assertFalse(guard.isAlive());
        assertTrue(guard.isShown(), "still shown while dying");
        rules.tick(Set.of(), gone::add);
        assertTrue(guard.isShown());
        rules.tick(Set.of(), gone::add);
        assertEquals(List.of(guard), gone, "gone after its two ticks of dying");
        assertFalse(guard.isShown());
        for (var tick = 0; tick < 3; tick++) {
            rules.tick(Set.of(), gone::add);
        }
        assertTrue(guard.isAlive());
        assertEquals(20, guard.health());
        assertEquals(new TilePoint(8, 6), guard.tile());
    }

    @Test
    @DisplayName("a player is told of the NPCs in their region when they change, and again after coming back")
    void sync() {
        spawn();
        var players = new WorldRules<String>(world);
        players.enter("alice", "alice");
        players.place("alice", new ClientPacket.Place(1, WEST_REGION, new TilePoint(6, 6)));
        var alice = players.presence("alice").orElseThrow();
        rules.sync("alice", alice, this::record);
        rules.sync("alice", alice, this::record);
        assertEquals(1, sent.size(), "nothing changed the second time");
        assertEquals(WEST_REGION, sent.getFirst().regionId());
        assertEquals(2, sent.getFirst().npcs().size());

        random.script(0, 6, 4);
        rules.tick(Set.of(alice.region()), gone::add);
        rules.tick(Set.of(alice.region()), gone::add);
        rules.sync("alice", alice, this::record);
        assertEquals(new TilePoint(6, 5), sent.getLast().npcs().getFirst().tile());

        rules.leave("alice");
        rules.sync("alice", alice, this::record);
        assertEquals(3, sent.size());
    }

    private void record(String key, ServerPacket packet) {
        sent.add((ServerPacket.NpcUpdate) packet);
    }

    private ServerNpc citizen() {
        return rules.in(world.region(WEST_REGION).orElseThrow()).getFirst();
    }

    private void spawn() {
        var spawns = List.of(spawn(1, WEST_REGION, CITIZEN, HOME, true, "citizen_market"),
            spawn(2, WEST_REGION, GUARD, new TilePoint(8, 6), false, ""),
            spawn(3, WEST_REGION, 99, HOME, false, ""),
            spawn(4, 99, CITIZEN, HOME, false, ""));
        rules = new NpcRules<>(world, spawns, List.of(definition(CITIZEN, 10), definition(GUARD, 20)), random);
    }

    private static NpcSpawnDefinition spawn(int id, int regionId, int npcId, TilePoint tile, boolean wander, String dialogue) {
        var spawn = new NpcSpawnDefinition(id);
        spawn.setRegionId(regionId);
        spawn.setNpcId(npcId);
        spawn.setTileX(tile.x());
        spawn.setTileY(tile.y());
        spawn.setWander(wander);
        spawn.setDialogueId(dialogue);
        return spawn;
    }

    private static NPCDefinition definition(int id, int health) {
        var definition = new NPCDefinition(id);
        definition.setHealth(health);
        definition.setDeathDelay(2);
        definition.setRespawnTicks(3);
        return definition;
    }

    /** Hands out the numbers it was given, then the most a roll can be, which never sets an NPC off. */
    private static final class ScriptedRandom extends Random {
        private final Deque<Integer> values = new ArrayDeque<>();

        void script(Integer... next) {
            values.addAll(List.of(next));
        }

        int left() {
            return values.size();
        }

        @Override
        public int nextInt(int bound) {
            var next = values.poll();
            return next == null ? bound - 1 : next;
        }
    }
}
