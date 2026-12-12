package dev.midnightcoder.server;

import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Runs a real server on a free port with a fresh certificate, and connects to it over TLS.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class GameServerTest {
    private static final Duration HANDSHAKE_TIMEOUT = Duration.ofMillis(600);

    @TempDir
    Path folder;
    private GameServer server;
    private Path certificate;

    @BeforeEach
    void start() throws Exception {
        server = GameServer.start(TestServers.config(folder, HANDSHAKE_TIMEOUT));
        certificate = folder.resolve(DevCertificate.CERTIFICATE_FILE);
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    @DisplayName("a server without its cache refuses to start")
    void needsItsCache(@TempDir Path empty) throws Exception {
        var config = TestServers.config(empty, HANDSHAKE_TIMEOUT);
        java.nio.file.Files.delete(config.cache());
        assertThrows(java.nio.file.NoSuchFileException.class, () -> GameServer.start(config));
    }

    @Test
    @DisplayName("a client on the server's protocol is accepted and stays connected")
    void acceptsCurrentVersion() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
            client.send(new ClientPacket.Heartbeat());
            assertFalse(client.closesWithin(HANDSHAKE_TIMEOUT.toMillis() * 2), "past the handshake, its deadline no longer applies");
        }
    }

    @Test
    @DisplayName("an older client is told it's out of date, and disconnected")
    void rejectsOlderVersion() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION - 1, "old"));
            var rejected = assertInstanceOf(ServerPacket.HandshakeRejected.class, client.next());
            assertEquals(Protocol.VERSION, rejected.serverVersion());
            assertTrue(rejected.reason().contains("out of date"), rejected.reason());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("a newer client is told the server hasn't caught up")
    void rejectsNewerVersion() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION + 1, "new"));
            var rejected = assertInstanceOf(ServerPacket.HandshakeRejected.class, client.next());
            assertTrue(rejected.reason().contains("try again later"), rejected.reason());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("a second handshake is out of turn and closes the connection")
    void refusesPacketsOutOfTurn() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            assertEquals(new ServerPacket.Disconnect("Unexpected Handshake."), client.next());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("an address past its connection limit is closed before TLS, until one of its connections closes")
    void connectionLimit() throws Exception {
        server.close();
        var config = TestServers.config(folder, HANDSHAKE_TIMEOUT);
        server = GameServer.start(new ServerConfig(config.host(), config.port(), config.certificate(),
            config.privateKey(), config.cache(), config.accounts(), config.timeouts(),
            new ServerConfig.Limits(2, TestServers.LOGIN_ATTEMPTS_PER_MINUTE)));
        try (var first = new TestClient(server.port(), certificate);
             var _ = new TestClient(server.port(), certificate)) {
            assertThrows(Exception.class, () -> new TestClient(server.port(), certificate).close());
            first.close();
            assertTrue(connectsWithin(2000), "the closed connection's place is free again");
        }
    }

    /** @return whether a new connection got through the limit within the time */
    private boolean connectsWithin(long millis) throws InterruptedException {
        var deadline = System.currentTimeMillis() + millis;
        while (System.currentTimeMillis() < deadline) {
            try (var _ = new TestClient(server.port(), certificate)) {
                return true;
            } catch (Exception refused) {
                Thread.sleep(50);
            }
        }
        return false;
    }

    @Test
    @DisplayName("a client that sends far more packets than a player could is disconnected with the reason")
    void packetFlood() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
            client.flood(new ClientPacket.Heartbeat(), 200);
            var disconnect = assertInstanceOf(ServerPacket.Disconnect.class, client.next(ServerPacket.Disconnect.class));
            assertTrue(disconnect.reason().contains("too much too fast"), disconnect.reason());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("shutting down tells each connection why before closing it")
    void shutdownReason() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
            server.close();
            var disconnect = assertInstanceOf(ServerPacket.Disconnect.class, client.next(ServerPacket.Disconnect.class));
            assertTrue(disconnect.reason().contains("shutting down"), disconnect.reason());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("a client that never says hello is disconnected after the deadline")
    void handshakeDeadline() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Heartbeat());
            assertInstanceOf(ServerPacket.Disconnect.class, client.next());
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("a frame over the size limit closes the connection")
    void oversizedFrame() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.sendRaw(Unpooled.buffer().writeInt(Protocol.MAX_FRAME_BYTES + 1).writeByte(1));
            assertTrue(client.closesWithin(2000));
        }
    }

    @Test
    @DisplayName("a client that doesn't trust the server's certificate can't connect")
    void untrustedCertificate(@TempDir Path other) throws Exception {
        DevCertificate.write(other);
        assertThrows(Exception.class, () -> new TestClient(server.port(), other.resolve(DevCertificate.CERTIFICATE_FILE)).close());
    }

    @Test
    @DisplayName("closed connections are forgotten")
    void forgetsClosedSessions() throws Exception {
        try (var client = new TestClient(server.port(), certificate)) {
            client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
            client.next();
            assertEquals(1, server.sessionCount());
        }
        var deadline = System.nanoTime() + Duration.ofSeconds(2).toNanos();
        while (server.sessionCount() > 0 && System.nanoTime() < deadline) {
            Thread.onSpinWait();
        }
        assertEquals(0, server.sessionCount());
    }

    @Test
    @DisplayName("the configuration file is read, with TLS paths beside it")
    void loadsConfiguration() throws Exception {
        var properties = new Properties();
        properties.setProperty("host", "127.0.0.1");
        properties.setProperty("port", "43594");
        properties.setProperty("tls.certificate", "tls/cert.pem");
        properties.setProperty("tls.privateKey", "tls/key.pem");
        properties.setProperty("cache.path", "../midnight_cache/cache.db");
        properties.setProperty("accounts.path", "../data/accounts.db");
        properties.setProperty("password.iterations", "600000");
        properties.setProperty("connections.perAddress", "4");
        properties.setProperty("login.attemptsPerMinute", "10");
        properties.setProperty("login.timeoutSeconds", "900");
        properties.setProperty("handshake.timeoutSeconds", "10");
        properties.setProperty("cacheCheck.timeoutSeconds", "60");
        properties.setProperty("cacheUpdate.timeoutSeconds", "900");
        properties.setProperty("idle.timeoutSeconds", "30");
        properties.setProperty("heartbeat.intervalSeconds", "5");
        var file = folder.resolve("server.properties");
        try (var writer = java.nio.file.Files.newBufferedWriter(file)) {
            properties.store(writer, null);
        }
        var config = ServerConfig.load(file);
        assertEquals(43594, config.port());
        assertEquals(folder.resolve("tls/key.pem"), config.privateKey());
        assertEquals(Duration.ofSeconds(5), config.timeouts().heartbeatInterval());
        assertEquals(folder.getParent().resolve("midnight_cache/cache.db"), config.cache());
        assertEquals(new ServerConfig.Accounts(folder.getParent().resolve("data/accounts.db"), 600_000), config.accounts());
        assertEquals(Duration.ofSeconds(900), config.timeouts().login());

        properties.remove("port");
        try (var writer = java.nio.file.Files.newBufferedWriter(file)) {
            properties.store(writer, null);
        }
        var error = assertThrows(IllegalArgumentException.class, () -> ServerConfig.load(file));
        assertTrue(error.getMessage().contains("'port'"));
    }
}
