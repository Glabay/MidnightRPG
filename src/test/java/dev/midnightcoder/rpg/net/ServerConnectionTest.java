package dev.midnightcoder.rpg.net;

import dev.midnightcoder.server.GameServer;
import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Connects the game to a real server, started on a free port with a fresh certificate.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class ServerConnectionTest {
    private static final ClientPacket.Handshake CURRENT = new ClientPacket.Handshake(Protocol.VERSION, "test");

    @TempDir
    Path folder;
    private GameServer server;
    private Path certificate;
    private ServerConnection connection;

    @BeforeEach
    void start() throws Exception {
        DevCertificate.write(folder);
        certificate = folder.resolve(DevCertificate.CERTIFICATE_FILE);
        server = GameServer.start(new ServerConfig("127.0.0.1", 0, certificate, folder.resolve(DevCertificate.KEY_FILE),
            Duration.ofSeconds(10), Duration.ofSeconds(30), Duration.ofSeconds(10)));
    }

    @AfterEach
    void stop() {
        if (connection != null) {
            connection.close();
        }
        server.close();
    }

    @Test
    @DisplayName("the server accepts the game's handshake")
    void connects() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT);
        assertInstanceOf(ConnectionStatus.Connecting.class, connection.status());
        assertInstanceOf(ConnectionStatus.Connected.class, await(ConnectionStatus.Connected.class::isInstance));
    }

    @Test
    @DisplayName("an out-of-date game is told so, and doesn't try again")
    void outOfDate() {
        connection = ServerConnection.open(config(server.port(), certificate),
            new ClientPacket.Handshake(Protocol.VERSION - 1, "old"));
        var rejected = assertInstanceOf(ConnectionStatus.Rejected.class, await(ConnectionStatus.Rejected.class::isInstance));
        assertTrue(rejected.message().contains("out of date"), rejected.message());
        settle();
        assertInstanceOf(ConnectionStatus.Rejected.class, connection.status(), "the server closing afterwards doesn't hide the reason");
    }

    @Test
    @DisplayName("losing the server leaves the game offline, ready to try again")
    void serverGoes() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT);
        await(ConnectionStatus.Connected.class::isInstance);
        server.close();
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, await(ConnectionStatus.Offline.class::isInstance));
        assertTrue(offline.worthRetrying());
    }

    @Test
    @DisplayName("a server without the trusted certificate is refused")
    void untrustedServer(@TempDir Path other) throws Exception {
        DevCertificate.write(other);
        connection = ServerConnection.open(config(server.port(), other.resolve(DevCertificate.CERTIFICATE_FILE)), CURRENT);
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, await(ConnectionStatus.Offline.class::isInstance));
        assertEquals("The server isn't the one this game trusts.", offline.message());
    }

    @Test
    @DisplayName("nothing listening means the server can't be reached")
    void unreachable() throws Exception {
        int port;
        try (var socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        connection = ServerConnection.open(config(port, certificate), CURRENT);
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, await(ConnectionStatus.Offline.class::isInstance));
        assertEquals("Can't reach the server.", offline.message());
        assertTrue(offline.worthRetrying());
    }

    @Test
    @DisplayName("missing settings leave the game offline without retrying")
    void missingSettings() {
        connection = ServerConnection.open(folder.resolve("missing.properties"), CURRENT);
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, connection.status());
        assertFalse(offline.worthRetrying());
    }

    @Test
    @DisplayName("the settings file is read, with the certificate beside it")
    void loadsSettings() throws Exception {
        var file = folder.resolve("client.properties");
        Files.writeString(file, "server.host=127.0.0.1\nserver.port=%d\nserver.trustedCertificate=%s\n"
            .formatted(server.port(), DevCertificate.CERTIFICATE_FILE));
        assertEquals(new ClientConfig("127.0.0.1", server.port(), certificate), ClientConfig.load(file));
        connection = ServerConnection.open(file, CURRENT);
        assertInstanceOf(ConnectionStatus.Connected.class, await(ConnectionStatus.Connected.class::isInstance));
    }

    private static ClientConfig config(int port, Path trusted) {
        return new ClientConfig("127.0.0.1", port, trusted);
    }

    /** Updates the connection, as the game loop would, until its status matches or five seconds pass. */
    private ConnectionStatus await(Predicate<ConnectionStatus> wanted) {
        var deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            connection.update();
            if (wanted.test(connection.status())) {
                return connection.status();
            }
            Thread.onSpinWait();
        }
        return connection.status();
    }

    private void settle() {
        var deadline = System.nanoTime() + Duration.ofMillis(300).toNanos();
        while (System.nanoTime() < deadline) {
            connection.update();
            Thread.onSpinWait();
        }
    }
}
