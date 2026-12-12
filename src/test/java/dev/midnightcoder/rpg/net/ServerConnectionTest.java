package dev.midnightcoder.rpg.net;

import dev.midnightcoder.server.GameServer;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.tutorial.TutorialStep;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.net.Protocol;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.net.TableChecksum;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.ServerSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.List;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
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
    private Path cacheFile;
    private ClientCache cache;

    @BeforeEach
    void start() throws Exception {
        server = GameServer.start(TestServers.config(folder, Duration.ofSeconds(10)));
        certificate = folder.resolve(DevCertificate.CERTIFICATE_FILE);
        cacheFile = Files.createDirectory(folder.resolve("client")).resolve("cache.db");
        Files.copy(folder.resolve(TestServers.CACHE_FILE), cacheFile);
        cache = new ClientCache(cacheFile);
    }

    @AfterEach
    void stop() {
        if (connection != null) {
            connection.close();
        }
        cache.close();
        server.close();
    }

    @Test
    @DisplayName("a game with the server's data is ready without an update")
    void connects() throws Exception {
        var before = Files.readAllBytes(cacheFile);
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        assertInstanceOf(ConnectionStatus.Connecting.class, connection.status());
        await(ConnectionStatus.CheckingCache.class::isInstance);
        assertEquals(new ConnectionStatus.Connected(false), await(ConnectionStatus.Connected.class::isInstance));
        assertArrayEquals(before, Files.readAllBytes(cacheFile), "the cache isn't touched");
    }

    @Test
    @DisplayName("a game with no data downloads the server's")
    void missingCache() throws Exception {
        Files.delete(cacheFile);
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        assertInstanceOf(ConnectionStatus.UpdatingCache.class, await(ConnectionStatus.UpdatingCache.class::isInstance));
        assertEquals(new ConnectionStatus.Connected(true), await(ConnectionStatus.Connected.class::isInstance));
        assertEquals(serverTables(), cache.checksums().join());
        assertFalse(Files.exists(cacheFile.resolveSibling("cache.db.update")), "the copy was moved into place");
    }

    @Test
    @DisplayName("a game with outdated data gets the changed table and loses the one the server dropped")
    void outdatedCache() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + cacheFile);
             var statement = connection.createStatement()) {
            statement.execute("UPDATE npcs SET name = 'Bull' WHERE id = 1");
            statement.execute("CREATE TABLE retired (id INTEGER)");
        }
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        var updating = assertInstanceOf(ConnectionStatus.UpdatingCache.class,
            await(ConnectionStatus.UpdatingCache.class::isInstance));
        assertEquals(1, updating.tables(), "only the changed table is sent");
        assertEquals(new ConnectionStatus.Connected(true), await(ConnectionStatus.Connected.class::isInstance));
        assertEquals(serverTables(), cache.checksums().join());
    }

    @Test
    @DisplayName("an out-of-date game is told so, and doesn't try again")
    void outOfDate() {
        connection = ServerConnection.open(config(server.port(), certificate),
            new ClientPacket.Handshake(Protocol.VERSION - 1, "old"), cache);
        var rejected = assertInstanceOf(ConnectionStatus.Rejected.class, await(ConnectionStatus.Rejected.class::isInstance));
        assertTrue(rejected.message().contains("out of date"), rejected.message());
        settle();
        assertInstanceOf(ConnectionStatus.Rejected.class, connection.status(), "the server closing afterwards doesn't hide the reason");
    }

    @Test
    @DisplayName("losing the server leaves the game offline, ready to try again")
    void serverGoes() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        server.close();
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, await(ConnectionStatus.Offline.class::isInstance));
        assertTrue(offline.worthRetrying());
    }

    @Test
    @DisplayName("a server without the trusted certificate is refused")
    void untrustedServer(@TempDir Path other) throws Exception {
        DevCertificate.write(other);
        connection = ServerConnection.open(config(server.port(), other.resolve(DevCertificate.CERTIFICATE_FILE)), CURRENT, cache);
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
        connection = ServerConnection.open(config(port, certificate), CURRENT, cache);
        var offline = assertInstanceOf(ConnectionStatus.Offline.class, await(ConnectionStatus.Offline.class::isInstance));
        assertEquals("Can't reach the server.", offline.message());
        assertTrue(offline.worthRetrying());
    }

    @Test
    @DisplayName("missing settings leave the game offline without retrying")
    void missingSettings() {
        connection = ServerConnection.open(folder.resolve("missing.properties"), CURRENT, cache);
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
        connection = ServerConnection.open(file, CURRENT, cache);
        assertInstanceOf(ConnectionStatus.Connected.class, await(ConnectionStatus.Connected.class::isInstance));
    }

    @Test
    @DisplayName("settings built into a jar are read from inside it, with the certificate beside them")
    void settingsInsideAJar() throws Exception {
        var jar = folder.resolve("beta.jar");
        try (var out = new java.util.zip.ZipOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new java.util.zip.ZipEntry("beta/client.properties"));
            out.write("server.host=127.0.0.1\nserver.port=%d\nserver.trustedCertificate=server-cert.pem\n"
                .formatted(server.port()).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            out.putNextEntry(new java.util.zip.ZipEntry("beta/server-cert.pem"));
            out.write(Files.readAllBytes(certificate));
        }
        var settings = ClientSettingsFile.inside(java.net.URI.create("jar:" + jar.toUri() + "!" + ClientSettingsFile.BUILT_IN));
        connection = ServerConnection.open(settings, CURRENT, cache);
        assertInstanceOf(ConnectionStatus.Connected.class, await(ConnectionStatus.Connected.class::isInstance));
        settings.getFileSystem().close();
    }

    @Test
    @DisplayName("a player registers, saves, logs out and logs back in to the same save on one connection")
    void accounts() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        connection.register("Zezima", "correct horse");
        assertEquals(new ConnectionStatus.LoggingIn(), connection.status());
        await(ConnectionStatus.LoggedIn.class::isInstance);
        assertEquals(new ServerPacket.LoginAccepted("Zezima", true, new byte[0]), connection.takeLoginResult().orElseThrow());
        assertTrue(connection.takeLoginResult().isEmpty(), "each answer is taken once");

        var save = deflate("SQLite format 3\0player data");
        connection.save(save);
        connection.askToLogout();
        assertEquals(new ConnectionStatus.LoggedIn("Zezima"), connection.status(), "logged in until the server agrees");
        assertEquals(new ConnectionStatus.Connected(false), await(ConnectionStatus.Connected.class::isInstance));

        connection.login("zezima", "wrong horse");
        await(ConnectionStatus.Connected.class::isInstance);
        assertEquals(new ServerPacket.LoginRefused("Invalid username or password."), connection.takeLoginResult().orElseThrow());
        connection.login("zezima", "correct horse");
        assertEquals(new ConnectionStatus.LoggedIn("Zezima"), await(ConnectionStatus.LoggedIn.class::isInstance));
        assertEquals(new ServerPacket.LoginAccepted("Zezima", false, save), connection.takeLoginResult().orElseThrow());
    }

    @Test
    @DisplayName("a game whose connection went takes its character back on a new one with the token from its login")
    void resume() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        connection.register("Zezima", "correct horse");
        await(status -> connection.resumeToken().isPresent());
        var token = connection.resumeToken().orElseThrow();
        connection.close();

        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        ServerPacket answer = null;
        // The server may not have seen the first connection go yet, and turns the token down until it has.
        for (var attempt = 0; attempt < 4 && !(answer instanceof ServerPacket.LoginAccepted); attempt++) {
            await(ConnectionStatus.Connected.class::isInstance);
            connection.resume(token);
            await(status -> !(status instanceof ConnectionStatus.LoggingIn));
            answer = connection.takeLoginResult().orElseThrow();
        }
        assertEquals(new ServerPacket.LoginAccepted("Zezima", false, new byte[0]), answer);
        assertEquals(new ConnectionStatus.LoggedIn("Zezima"), connection.status());
        await(status -> connection.resumeToken().isPresent());
        assertFalse(java.util.Arrays.equals(token, connection.resumeToken().orElseThrow()), "a new token comes with it");
    }

    @Test
    @DisplayName("a new player is sent their starter items, and what they drop lies at their feet")
    void items() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        connection.register("Zezima", "correct horse");
        await(ConnectionStatus.LoggedIn.class::isInstance);
        var backpack = awaitItems(ServerPacket.ContainerUpdate.class,
            update -> update.container() == ContainerKind.BACKPACK);
        var coins = backpack.slots().getFirst();
        assertEquals(new SlotContents(0, ItemId.COINS, 25), coins);

        connection.requestItems(new ClientPacket.DropItem(0, ItemId.COINS));
        var ground = awaitItems(ServerPacket.GroundItemUpdate.class, update -> !update.shown().isEmpty());
        var dropped = ground.shown().getFirst();
        assertEquals(new ServerPacket.GroundStack(dropped.uid(), ItemId.COINS, 25, TestServers.SPAWN), dropped);
    }

    @Test
    @DisplayName("choosing Bank beside the banker opens the bank, and the window's requests reach the server")
    void bank() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        connection.register("Zezima", "correct horse");
        await(ConnectionStatus.LoggedIn.class::isInstance);
        var banker = awaitItems(ServerPacket.NpcUpdate.class, update -> !update.npcs().isEmpty()).npcs().stream()
            .filter(npc -> npc.npcId() == TestServers.BANKER).findFirst().orElseThrow();

        connection.requestItems(new ClientPacket.NpcOption(banker.index(), "Bank"));
        var opened = awaitItems(ServerPacket.WindowOpened.class, _ -> true);
        assertEquals(new ServerPacket.WindowOpened(ServerPacket.WindowKind.BANK, banker.index(), "", false), opened);

        connection.requestItems(new ClientPacket.BankTransfer(ClientPacket.BankMove.DEPOSIT, 0, ItemId.COINS, 5));
        var bank = awaitItems(ServerPacket.ContainerUpdate.class,
            update -> update.container() == ContainerKind.BANK && !update.slots().isEmpty());
        assertEquals(new SlotContents(0, ItemId.COINS, 5), bank.slots().getFirst());
        connection.requestItems(new ClientPacket.DepositBackpack());
        connection.requestItems(new ClientPacket.ShopTrade(ClientPacket.ShopMove.SELL, 0, ItemId.COINS, 1));
        connection.requestItems(new ClientPacket.CloseWindow());
    }

    @Test
    @DisplayName("a new player hears where their tutorial starts, and talking to an NPC and reading on reach the server")
    void talk() {
        connection = ServerConnection.open(config(server.port(), certificate), CURRENT, cache);
        await(ConnectionStatus.Connected.class::isInstance);
        connection.register("Zezima", "correct horse");
        await(ConnectionStatus.LoggedIn.class::isInstance);
        assertEquals(new ServerPacket.TutorialUpdate(TutorialStep.MEET_POKEY, false, false),
            awaitItems(ServerPacket.TutorialUpdate.class, _ -> true));
        var banker = awaitItems(ServerPacket.NpcUpdate.class, update -> !update.npcs().isEmpty()).npcs().stream()
            .filter(npc -> npc.npcId() == TestServers.BANKER).findFirst().orElseThrow();

        connection.requestItems(new ClientPacket.NpcOption(banker.index(), "Talk-to"));
        // The test cache has no conversations, so the banker has none to start.
        assertEquals(new ServerPacket.GameMessage("They don't have time to chat."),
            awaitItems(ServerPacket.GameMessage.class, _ -> true));
        connection.requestItems(new ClientPacket.DialogueContinue(1));
        connection.requestItems(new ClientPacket.DialogueChoose(1, 0));
    }

    /** Updates the connection until the server says something of the player's items that matches. */
    private <P extends ServerPacket> P awaitItems(Class<P> type, Predicate<P> wanted) {
        var deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            connection.update();
            var match = connection.takeItemUpdates().stream().filter(type::isInstance).map(type::cast)
                .filter(wanted).findFirst();
            if (match.isPresent()) {
                return match.get();
            }
            Thread.onSpinWait();
        }
        throw new AssertionError("The server never sent a matching " + type.getSimpleName());
    }

    private static byte[] deflate(String text) {
        var deflater = new java.util.zip.Deflater();
        deflater.setInput(text.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        deflater.finish();
        var buffer = new byte[1024];
        var length = deflater.deflate(buffer);
        deflater.end();
        return java.util.Arrays.copyOf(buffer, length);
    }

    private List<TableChecksum> serverTables() {
        return new ClientCache(folder.resolve(TestServers.CACHE_FILE)).checksums().join();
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
