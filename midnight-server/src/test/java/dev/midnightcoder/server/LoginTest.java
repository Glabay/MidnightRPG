package dev.midnightcoder.server;

import dev.midnightcoder.cache.CacheManifest;
import dev.midnightcoder.cache.CacheTables;
import dev.midnightcoder.server.account.LoginGuard;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.server.session.SessionRules;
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
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.Deflater;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Registers, logs in, saves and logs out against a real server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class LoginTest {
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
    @DisplayName("a new player registers and is logged straight in, with no save yet")
    void register() throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertEquals(new ServerPacket.LoginAccepted("Zezima", true, new byte[0]), client.next());
    }

    @Test
    @DisplayName("a returning player gets back the save they sent, after the server has restarted")
    void returning() throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, client.next());
        var save = save("level 99");
        client.send(new ClientPacket.SaveGame(save));
        client.close();
        server.close();

        server = GameServer.start(TestServers.config(folder, Duration.ofSeconds(10)));
        var again = atLogin();
        again.send(new ClientPacket.Login("zezima", PASSWORD));
        assertEquals(new ServerPacket.LoginAccepted("Zezima", false, save), again.next());
    }

    @Test
    @DisplayName("a player still in the game when the server shuts down is told why, and keeps their progress")
    void shutdownWhilePlaying() throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, client.next());
        var save = save("level 99");
        client.send(new ClientPacket.SaveGame(save));
        server.close();
        var disconnect = client.next(ServerPacket.Disconnect.class);
        assertTrue(disconnect.reason().contains("shutting down"), disconnect.reason());

        server = GameServer.start(TestServers.config(folder, Duration.ofSeconds(10)));
        var again = atLogin();
        again.send(new ClientPacket.Login("zezima", PASSWORD));
        assertEquals(new ServerPacket.LoginAccepted("Zezima", false, save), again.next());
    }

    @Test
    @DisplayName("a taken name, a bad name and a wrong password are refused, and the player can try again")
    void refusals() throws Exception {
        var first = atLogin();
        first.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, first.next());

        var client = atLogin();
        client.send(new ClientPacket.Register("ZEZIMA", PASSWORD));
        assertEquals(new ServerPacket.LoginRefused("That username is taken."), client.next());
        client.send(new ClientPacket.Register("Zez!ma", PASSWORD));
        assertInstanceOf(ServerPacket.LoginRefused.class, client.next());
        client.send(new ClientPacket.Login("Zezima", "wrong password"));
        assertEquals(new ServerPacket.LoginRefused("Invalid username or password."), client.next());
        client.send(new ClientPacket.Register("Woox", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, client.next());
    }

    @Test
    @DisplayName("an account can be logged in once at a time; logging out is answered, and frees it on the same connection")
    void oneSession() throws Exception {
        var first = atLogin();
        first.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, first.next());
        var second = atLogin();
        second.send(new ClientPacket.Login("Zezima", PASSWORD));
        assertEquals(new ServerPacket.LoginRefused(LoginGuard.ALREADY_ONLINE), second.next());

        first.send(new ClientPacket.Logout());
        assertEquals(new ServerPacket.LoggedOut(), first.next(ServerPacket.LoggedOut.class));
        second.send(new ClientPacket.Login("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, second.next());
        first.send(new ClientPacket.Login("Zezima", PASSWORD));
        assertEquals(new ServerPacket.LoginRefused(LoginGuard.ALREADY_ONLINE), first.next(ServerPacket.LoginRefused.class));
    }

    @Test
    @DisplayName("leaving without logging out leaves the character for the next login to take")
    void disconnectFrees() throws Exception {
        var first = atLogin();
        first.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, first.next());
        first.close();
        var deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        ServerPacket answer;
        do {
            var client = atLogin();
            client.send(new ClientPacket.Login("Zezima", PASSWORD));
            answer = client.next();
        } while (answer instanceof ServerPacket.LoginRefused && System.nanoTime() < deadline);
        assertInstanceOf(ServerPacket.LoginAccepted.class, answer);
    }

    @Test
    @DisplayName("a dropped player's token takes the character back once, with the progress kept, and a new token")
    void resume() throws Exception {
        var first = atLogin();
        first.send(new ClientPacket.Register("Zezima", PASSWORD));
        assertInstanceOf(ServerPacket.LoginAccepted.class, first.next());
        var token = first.next(ServerPacket.ResumeToken.class).token();
        var save = save("level 99");
        first.send(new ClientPacket.SaveGame(save));
        first.close();

        var deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        TestClient again;
        ServerPacket answer;
        do {
            again = atLogin();
            again.send(new ClientPacket.Resume(token));
            answer = again.next();
        } while (answer instanceof ServerPacket.LoginRefused && System.nanoTime() < deadline);
        assertEquals(new ServerPacket.LoginAccepted("Zezima", false, save), answer);
        assertFalse(Arrays.equals(token, again.next(ServerPacket.ResumeToken.class).token()));

        var third = atLogin();
        third.send(new ClientPacket.Resume(token));
        assertEquals(new ServerPacket.LoginRefused(SessionRules.CANT_RESUME), third.next());
    }

    @Test
    @DisplayName("a token no character is waiting for is refused")
    void unknownToken() throws Exception {
        var client = atLogin();
        client.send(new ClientPacket.Resume(new byte[ServerPacket.ResumeToken.TOKEN_BYTES]));
        assertEquals(new ServerPacket.LoginRefused(SessionRules.CANT_RESUME), client.next());
    }

    @Test
    @DisplayName("five refusals on one connection end it")
    void tooManyRefusals() throws Exception {
        var client = atLogin();
        for (var i = 0; i < 4; i++) {
            client.send(new ClientPacket.Login("Nobody", "wrong password"));
            assertInstanceOf(ServerPacket.LoginRefused.class, client.next());
        }
        client.send(new ClientPacket.Login("Nobody", "wrong password"));
        assertInstanceOf(ServerPacket.Disconnect.class, client.next());
        assertTrue(client.closesWithin(2000));
    }

    @Test
    @DisplayName("logging in before the cache is ready, or saving before logging in, is out of turn")
    void outOfTurn() throws Exception {
        var early = connect();
        early.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
        assertEquals(new ServerPacket.HandshakeAccepted(), early.next());
        early.send(new ClientPacket.Login("Zezima", PASSWORD));
        assertEquals(new ServerPacket.Disconnect("Unexpected Login."), early.next());

        var client = atLogin();
        client.send(new ClientPacket.SaveGame(save("sneaky")));
        assertEquals(new ServerPacket.Disconnect("Unexpected SaveGame."), client.next());
    }

    @Test
    @DisplayName("passwords never reach the server's log")
    void passwordsNotLogged() throws Exception {
        var captured = new ByteArrayOutputStream();
        var original = System.err;
        System.setErr(new PrintStream(captured, true, StandardCharsets.UTF_8));
        try {
            var client = atLogin();
            client.send(new ClientPacket.Register("Zezima", PASSWORD));
            client.next();
            client.send(new ClientPacket.Logout());
            client.send(new ClientPacket.Login("Zezima", "my secret guess"));
            client.next();
            client.send(new ClientPacket.Login("Zezima", PASSWORD));
            client.next();
            client.close();
            server.close();
        } finally {
            System.setErr(original);
        }
        var log = captured.toString(StandardCharsets.UTF_8);
        assertTrue(log.contains("Zezima"), "the log was captured: " + log);
        assertFalse(log.contains(PASSWORD), log);
        assertFalse(log.contains("my secret guess"), log);
    }

    private TestClient connect() throws Exception {
        var client = new TestClient(server.port(), folder.resolve(DevCertificate.CERTIFICATE_FILE));
        clients.add(client);
        return client;
    }

    /** Connects and goes through the handshake and cache check, leaving the client at the login screen. */
    private TestClient atLogin() throws Exception {
        var client = connect();
        client.send(new ClientPacket.Handshake(Protocol.VERSION, "test"));
        assertEquals(new ServerPacket.HandshakeAccepted(), client.next());
        client.send(new ClientPacket.CacheCheck(serverTables()));
        assertEquals(new ServerPacket.CacheReady(), client.next());
        return client;
    }

    private List<TableChecksum> serverTables() throws Exception {
        return CacheManifest.compute(folder.resolve(TestServers.CACHE_FILE)).without(CacheTables.SERVER_ONLY).tables()
            .entrySet().stream()
            .map(entry -> new TableChecksum(entry.getKey(), entry.getValue().crc(), entry.getValue().rows()))
            .toList();
    }

    private static byte[] save(String content) {
        var deflater = new Deflater();
        deflater.setInput(("SQLite format 3\0" + content).getBytes(StandardCharsets.US_ASCII));
        deflater.finish();
        var buffer = new byte[1024];
        var length = deflater.deflate(buffer);
        deflater.end();
        return java.util.Arrays.copyOf(buffer, length);
    }
}
