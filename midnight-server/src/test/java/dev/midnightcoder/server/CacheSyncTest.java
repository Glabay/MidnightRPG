package dev.midnightcoder.server;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTableCodec;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayOutputStream;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A client checks its cache against a real server's and downloads what differs.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class CacheSyncTest {
    @TempDir
    Path folder;
    private GameServer server;
    private TestClient client;

    @BeforeEach
    void start() throws Exception {
        server = GameServer.start(TestServers.config(folder, Duration.ofSeconds(10)));
        client = new TestClient(server.port(), folder.resolve(DevCertificate.CERTIFICATE_FILE));
        client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
        assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
    }

    @AfterEach
    void stop() {
        client.close();
        server.close();
    }

    @Test
    @DisplayName("a client with the server's cache goes straight on")
    void currentCache() throws Exception {
        client.send(new ClientPacket.CacheCheck(clientTables(folder.resolve(TestServers.CACHE_FILE))));
        assertEquals(new ServerPacket.CacheReady(), client.next());
    }

    @Test
    @DisplayName("a client with no cache is sent every table but the server's own, and is ready once it confirms")
    void emptyCache() throws Exception {
        client.send(new ClientPacket.CacheCheck(List.of()));
        var plan = assertInstanceOf(ServerPacket.CacheUpdatePlan.class, client.next());
        assertEquals(List.of("ammunition", "dialogues", "fire_logs", "items", "maps", "npcs", "objects", "regions", "skill_recipes",
            "skill_resources", "skill_tools", "spells", "tiles", "weapons"), plan.replace());
        assertEquals(List.of(), plan.drop());

        var copy = folder.resolve("client.db");
        var received = download(plan, copy);
        assertEquals(plan.totalBytes(), received);
        client.send(new ClientPacket.CacheVerified(clientTables(copy)));
        assertEquals(new ServerPacket.CacheReady(), client.next());
    }

    @Test
    @DisplayName("only the changed table is sent, and a table the server doesn't have is dropped")
    void partialUpdate() throws Exception {
        var tables = new ArrayList<>(clientTables(folder.resolve(TestServers.CACHE_FILE)));
        tables.replaceAll(table -> table.table().equals("npcs") ? new TableChecksum("npcs", 1, 1) : table);
        tables.add(new TableChecksum("retired", 5, 2));
        tables.add(new TableChecksum("npc_drops", 9, 9));
        client.send(new ClientPacket.CacheCheck(tables));
        var plan = assertInstanceOf(ServerPacket.CacheUpdatePlan.class, client.next());
        assertEquals(List.of("npcs"), plan.replace());
        assertEquals(List.of("retired"), plan.drop(), "the server's own tables are never touched");
    }

    @Test
    @DisplayName("a client whose cache still differs after the update is disconnected")
    void badVerification() throws Exception {
        client.send(new ClientPacket.CacheCheck(List.of()));
        var plan = assertInstanceOf(ServerPacket.CacheUpdatePlan.class, client.next());
        download(plan, folder.resolve("client.db"));
        client.send(new ClientPacket.CacheVerified(List.of(new TableChecksum("items", 1, 1))));
        var disconnect = assertInstanceOf(ServerPacket.Disconnect.class, client.next());
        assertTrue(disconnect.reason().contains("didn't update"), disconnect.reason());
        assertTrue(client.closesWithin(2000));
    }

    @Test
    @DisplayName("confirming before every chunk has been sent is out of turn")
    void earlyVerification() throws Exception {
        client.send(new ClientPacket.CacheCheck(List.of()));
        client.send(new ClientPacket.CacheVerified(List.of()));
        ServerPacket packet;
        do {
            packet = client.next();
        } while (!(packet instanceof ServerPacket.Disconnect));
        assertTrue(client.closesWithin(2000));
    }

    @Test
    @DisplayName("checking the cache before the handshake is out of turn")
    void checkBeforeHandshake() throws Exception {
        try (var early = new TestClient(server.port(), folder.resolve(DevCertificate.CERTIFICATE_FILE))) {
            early.send(new ClientPacket.CacheCheck(List.of()));
            assertEquals(new ServerPacket.Disconnect("Unexpected CacheCheck."), early.next());
        }
    }

    /** Receives every chunk of the plan, writes the tables into the file, and returns the bytes received. */
    private long download(ServerPacket.CacheUpdatePlan plan, Path file) throws Exception {
        var received = 0L;
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file)) {
            connection.setAutoCommit(false);
            var tables = 0;
            var bytes = new ByteArrayOutputStream();
            while (tables < plan.replace().size()) {
                var chunk = assertInstanceOf(ServerPacket.CacheChunk.class, client.next());
                assertEquals(plan.replace().get(tables), chunk.table(), "tables arrive one after another, in order");
                bytes.write(chunk.data());
                received += chunk.data().length;
                if (chunk.last()) {
                    CacheTableCodec.write(connection, chunk.table(), bytes.toByteArray());
                    bytes.reset();
                    tables++;
                }
            }
            connection.commit();
        }
        return received;
    }

    private static List<TableChecksum> clientTables(Path file) throws Exception {
        return CacheManifest.compute(file).without(dev.midnightcoder.cache.CacheTables.SERVER_ONLY).tables().entrySet().stream()
            .map(entry -> new TableChecksum(entry.getKey(), entry.getValue().crc(), entry.getValue().rows()))
            .toList();
    }
}
