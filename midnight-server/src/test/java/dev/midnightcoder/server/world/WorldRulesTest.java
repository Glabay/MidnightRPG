package dev.midnightcoder.server.world;

import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Optional;
import java.util.ArrayList;
import java.util.List;

import static dev.midnightcoder.server.TestServers.EAST_REGION;
import static dev.midnightcoder.server.TestServers.ISLAND_REGION;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class WorldRulesTest {
    private static ServerWorld world;

    private WorldRules<String> rules;
    private final List<String> sentTo = new ArrayList<>();
    private final List<ServerPacket.PlayerSync> sent = new ArrayList<>();

    @BeforeAll
    static void loadWorld(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        world = ServerWorld.load(cache);
    }

    @BeforeEach
    void setUp() {
        rules = new WorldRules<>(world);
    }

    @Test
    @DisplayName("the world's collision comes from the map images and the objects' sizes")
    void collision() {
        var west = world.region(WEST_REGION).orElseThrow();
        assertFalse(west.collision().isWalkable(TestServers.POND.x(), TestServers.POND.y()), "water");
        assertFalse(west.collision().isWalkable(TestServers.ROCK.x(), TestServers.ROCK.y()), "a rock");
        assertTrue(west.collision().isWalkable(5, 5), "grass");
        assertEquals(TestServers.MAP_SIZE, west.width());
    }

    @Test
    @DisplayName("a returning player is placed where they left, and a new one, or one whose region is gone, at the island's arrival")
    void placeAtLogin() {
        rules.enter("alice", "alice");
        rules.placeAtLogin("alice", Optional.of(new StoredPlace(TestServers.EAST_REGION, new TilePoint(5, 5))));
        assertEquals(Optional.of(new StoredPlace(TestServers.EAST_REGION, new TilePoint(5, 5))), rules.place("alice"));

        rules.enter("bob", "bob");
        assertEquals(Optional.empty(), rules.place("bob"), "nobody is anywhere until placed");
        rules.placeAtLogin("bob", Optional.empty());
        // The test world's West region stands in for Tutorial Island.
        assertEquals(Optional.of(new StoredPlace(WEST_REGION, TestServers.SPAWN)), rules.place("bob"));

        rules.enter("carol", "carol");
        rules.placeAtLogin("carol", Optional.of(new StoredPlace(99, new TilePoint(5, 5))));
        assertEquals(Optional.of(new StoredPlace(WEST_REGION, TestServers.SPAWN)), rules.place("carol"));
    }

    @Test
    @DisplayName("a player walks their route one tile a tick")
    void walksOneTileATick() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5))));
        rules.tick();
        assertEquals(tile(6, 5), sync("alice").tile());
        assertTrue(sync("alice").walking());
        rules.tick();
        assertEquals(tile(7, 5), sync("alice").tile());
        assertFalse(sync("alice").walking());
        assertEquals(2, sync("alice").ack());
    }

    @Test
    @DisplayName("a step the map doesn't allow stops the player where they are")
    void blockedStep() {
        placed("alice", WEST_REGION, 2, 3);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(2, 3), List.of(tile(3, 3), tile(4, 3))));
        rules.tick();
        rules.tick();
        assertEquals(tile(2, 3), sync("alice").tile());
        assertFalse(sync("alice").walking());
    }

    @Test
    @DisplayName("a route skipping tiles isn't walked")
    void teleportStep() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(5, 5), List.of(tile(9, 5))));
        rules.tick();
        assertEquals(tile(5, 5), sync("alice").tile());
    }

    @Test
    @DisplayName("a new route that starts a step behind the server picks up where the player is")
    void routeFromBehind() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5))));
        rules.tick();
        rules.walk("alice", new ClientPacket.WalkRoute(3, WEST_REGION, tile(5, 5), List.of(tile(6, 5), tile(6, 6))));
        rules.tick();
        assertEquals(tile(6, 6), sync("alice").tile());
    }

    @Test
    @DisplayName("a new route from a tile the player has left walks back to it first")
    void routeFromElsewhere() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(4, 5), List.of(tile(4, 6))));
        rules.tick();
        assertEquals(tile(4, 5), sync("alice").tile());
        rules.tick();
        assertEquals(tile(4, 6), sync("alice").tile());
    }

    @Test
    @DisplayName("an empty route stops the player")
    void stop() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5))));
        rules.tick();
        rules.walk("alice", new ClientPacket.WalkRoute(3, WEST_REGION, tile(6, 5), List.of()));
        rules.tick();
        assertEquals(tile(6, 5), sync("alice").tile());
        assertFalse(sync("alice").walking());
    }

    @Test
    @DisplayName("an empty route the server is a step behind stops the player on its start")
    void stopAhead() {
        placed("alice", WEST_REGION, 5, 5);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(5, 5), List.of(tile(6, 5), tile(7, 5))));
        rules.walk("alice", new ClientPacket.WalkRoute(3, WEST_REGION, tile(6, 5), List.of()));
        rules.tick();
        rules.tick();
        assertEquals(tile(6, 5), sync("alice").tile());
        assertFalse(sync("alice").walking());
    }

    @Test
    @DisplayName("stopping on the edge of a joined region carries the player into the next")
    void crossesEdges() {
        placed("alice", WEST_REGION, 10, 4);
        rules.walk("alice", new ClientPacket.WalkRoute(2, WEST_REGION, tile(10, 4), List.of(tile(11, 4))));
        rules.tick();
        var sync = sync("alice");
        assertEquals(EAST_REGION, sync.regionId());
        assertEquals(tile(1, 4), sync.tile());
    }

    @Test
    @DisplayName("an island's edges lead nowhere")
    void islandEdges() {
        placed("alice", ISLAND_REGION, 10, 4);
        rules.walk("alice", new ClientPacket.WalkRoute(2, ISLAND_REGION, tile(10, 4), List.of(tile(11, 4))));
        rules.tick();
        assertEquals(ISLAND_REGION, sync("alice").regionId());
        assertEquals(tile(11, 4), sync("alice").tile());
    }

    @Test
    @DisplayName("a player placed on water is moved to the nearest grass, and off the map to the spawn")
    void placement() {
        placed("alice", WEST_REGION, TestServers.POND.x(), TestServers.POND.y());
        assertTrue(world.region(WEST_REGION).orElseThrow().collision().isWalkable(sync("alice").tile().x(), sync("alice").tile().y()));
        rules.place("alice", EAST_REGION, tile(500, 500));
        rules.sync(this::record);
        assertEquals(TestServers.SPAWN, sync("alice").tile());
    }

    @Test
    @DisplayName("players see each other only in the same region, and nobody sees a player not yet placed")
    void seeEachOther() {
        placed("alice", WEST_REGION, 5, 5);
        placed("bob", WEST_REGION, 6, 6);
        placed("carol", EAST_REGION, 5, 5);
        rules.enter("dave", "Dave");
        rules.sync(this::record);
        var others = sync("alice").others();
        assertEquals(List.of("bob"), others.stream().map(ServerPacket.OtherPlayer::username).toList());
        assertEquals(tile(6, 6), others.getFirst().tile());
        assertTrue(sync("carol").others().isEmpty());
        assertFalse(sentTo.contains("dave"));
    }

    @Test
    @DisplayName("a sync goes out only when something a player sees changed")
    void syncOnlyOnChange() {
        placed("alice", WEST_REGION, 5, 5);
        sentTo.clear();
        sent.clear();
        rules.tick();
        rules.sync(this::record);
        assertTrue(sent.isEmpty());
        placed("bob", WEST_REGION, 6, 6);
        assertTrue(sentTo.contains("alice"), "alice is told bob arrived");
        sentTo.clear();
        sent.clear();
        rules.leave("bob");
        rules.sync(this::record);
        assertEquals(List.of("alice"), sentTo);
        assertTrue(sync("alice").others().isEmpty());
    }

    private void placed(String name, int regionId, int x, int y) {
        rules.enter(name, name);
        rules.place(name, regionId, tile(x, y));
        rules.sync(this::record);
    }

    private void record(String to, ServerPacket.PlayerSync sync) {
        sentTo.add(to);
        sent.add(sync);
    }

    /** @return the last sync sent to the player, after syncing whatever changed */
    private ServerPacket.PlayerSync sync(String name) {
        rules.sync(this::record);
        for (var i = sent.size() - 1; i >= 0; i--) {
            if (sentTo.get(i).equals(name)) {
                return sent.get(i);
            }
        }
        throw new AssertionError(name + " was never synced");
    }

    private static TilePoint tile(int x, int y) {
        return new TilePoint(x, y);
    }
}
