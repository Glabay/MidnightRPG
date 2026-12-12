package dev.midnightcoder.server;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTables;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Two players on a real server: placing, walking and seeing each other.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class MovementTest {
    private static final String PASSWORD = "correct horse battery";

    @TempDir
    Path folder;
    private GameServer server;
    private final List<TestClient> clients = new ArrayList<>();

    @BeforeEach
    void start() throws Exception {
        server = GameServer.start(TestServers.config(folder, Duration.ofSeconds(10)));
    }

    @AfterEach
    void stop() {
        clients.forEach(TestClient::close);
        server.close();
    }

    @Test
    @DisplayName("new players start at the island's arrival, see each other, and one sees the other walk a tile each tick")
    void seeEachOtherWalk() throws Exception {
        var alice = inGame("Alice");
        var arrived = syncWhere(alice, sync -> true);
        assertEquals(TestServers.WEST_REGION, arrived.regionId());
        assertEquals(TestServers.SPAWN, arrived.tile());
        var bob = inGame("Bob");
        var seen = syncWhere(bob, sync -> sync.others().size() == 1);
        assertEquals(new ServerPacket.OtherPlayer(1, "Alice", TestServers.SPAWN, 10, 10, ServerPacket.Skilling.NONE), seen.others().getFirst());

        alice.send(new ClientPacket.WalkRoute(1, TestServers.WEST_REGION, TestServers.SPAWN,
            List.of(new TilePoint(7, 6), new TilePoint(7, 5))));
        var started = System.nanoTime();
        syncWhere(bob, sync -> sync.others().getFirst().tile().equals(new TilePoint(7, 6)));
        syncWhere(bob, sync -> sync.others().getFirst().tile().equals(new TilePoint(7, 5)));
        var took = Duration.ofNanos(System.nanoTime() - started);
        assertTrue(took.toMillis() >= 600, "two steps take at least a tick between them, took " + took);
        var done = syncWhere(alice, sync -> sync.tile().equals(new TilePoint(7, 5)) && !sync.walking());
        assertEquals(1, done.ack());
    }

    @Test
    @DisplayName("a walk sent for another region than the player's is ignored")
    void walkInAnotherRegion() throws Exception {
        var alice = inGame("Alice");
        alice.send(new ClientPacket.WalkRoute(1, TestServers.EAST_REGION, TestServers.SPAWN, List.of(new TilePoint(7, 6))));
        var acted = syncWhere(alice, sync -> sync.ack() == 1);
        assertEquals(TestServers.SPAWN, acted.tile());
        assertFalse(acted.walking());
    }

    @Test
    @DisplayName("a player who logs out leaves everyone's view")
    void logOutLeaves() throws Exception {
        var alice = inGame("Alice");
        var bob = inGame("Bob");
        syncWhere(bob, sync -> sync.others().size() == 1);
        alice.send(new ClientPacket.Logout());
        syncWhere(bob, sync -> sync.others().isEmpty());
    }

    @Test
    @DisplayName("walking before logging in ends the connection")
    void walkBeforeLogin() throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.WalkRoute(1, TestServers.WEST_REGION, new TilePoint(1, 1), List.of(new TilePoint(1, 2))));
        assertInstanceOf(ServerPacket.Disconnect.class, client.next());
    }

    private ServerPacket.PlayerSync syncWhere(TestClient client, Predicate<ServerPacket.PlayerSync> wanted)
        throws InterruptedException {
        while (true) {
            if (client.next() instanceof ServerPacket.PlayerSync sync && wanted.test(sync)) {
                return sync;
            }
        }
    }

    private TestClient inGame(String username) throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.Register(username, PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, client.next());
        return client;
    }

    private TestClient atLogin() throws Exception {
        var client = new TestClient(server.port(), folder.resolve(DevCertificate.CERTIFICATE_FILE));
        clients.add(client);
        client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
        assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
        var tables = CacheManifest.compute(folder.resolve(TestServers.CACHE_FILE)).without(CacheTables.SERVER_ONLY)
            .tables().entrySet().stream()
            .map(entry -> new TableChecksum(entry.getKey(), entry.getValue().crc(), entry.getValue().rows()))
            .toList();
        client.send(new ClientPacket.CacheCheck(tables));
        assertEquals(new ServerPacket.CacheReady(), client.next());
        return client;
    }
}
