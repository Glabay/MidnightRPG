package dev.midnightcoder.bots;

import dev.midnightcoder.server.GameServer;
import dev.midnightcoder.server.ServerConfig;
import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.net.DevCertificate;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for the load-testing bots, against a real server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Bot swarm")
class BotSwarmTest {
    private static final String PASSWORD = "correct horse";

    @TempDir
    Path folder;
    private GameServer server;

    @BeforeEach
    void start() throws Exception {
        // Every bot comes from this machine, so the server lets it log in more than a player's machine would.
        var config = TestServers.config(folder, Duration.ofSeconds(10));
        server = GameServer.start(new ServerConfig(config.host(), config.port(), config.certificate(),
            config.privateKey(), config.cache(), config.accounts(), config.timeouts(), new ServerConfig.Limits(16, 50)));
    }

    @AfterEach
    void stop() {
        server.close();
    }

    @Test
    @DisplayName("bots register, walk, and on a second run log back in to the same accounts")
    void registerWalkAndReturn() throws Exception {
        try (var swarm = new BotSwarm(settings(3))) {
            swarm.start();
            assertTrue(within(() -> swarm.stats().loggedInNow() == 3), swarm.stats().summary());
            assertTrue(within(() -> swarm.stats().walksSent() >= 3), swarm.stats().summary());
            assertEquals(3, server.sessionCount());
        }
        try (var again = new BotSwarm(settings(3))) {
            again.start();
            assertTrue(within(() -> again.stats().loggedInNow() == 3), again.stats().summary());
            assertEquals(0, again.stats().failures());
        }
    }

    @Test
    @DisplayName("a bot walks one tile at a time, diagonally first, to where it's going")
    void straightLine() {
        assertEquals(List.of(new TilePoint(1, 1), new TilePoint(2, 2), new TilePoint(3, 2)),
            Bot.straightLine(new TilePoint(0, 0), new TilePoint(3, 2)));
        assertEquals(List.of(), Bot.straightLine(new TilePoint(4, 4), new TilePoint(4, 4)));
    }

    @Test
    @DisplayName("settings need a password, and never show it")
    void password() {
        var refused = assertThrows(IllegalArgumentException.class, () -> settingsWith(null));
        assertTrue(refused.getMessage().contains(BotSettings.PASSWORD_VARIABLE), refused.getMessage());
        assertFalse(settingsWith(PASSWORD).toString().contains(PASSWORD));
    }

    private BotSettings settings(int count) {
        return new BotSettings("127.0.0.1", server.port(), folder.resolve(DevCertificate.CERTIFICATE_FILE),
            folder.resolve(TestServers.CACHE_FILE), count, "bot", PASSWORD, Duration.ofMillis(50), Duration.ofMillis(100));
    }

    private BotSettings settingsWith(String password) {
        return new BotSettings("127.0.0.1", 1, folder, folder, 1, "bot", password, Duration.ZERO, Duration.ofSeconds(1));
    }

    private static boolean within(BooleanSupplier condition) throws InterruptedException {
        var deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (System.nanoTime() < deadline) {
            if (condition.getAsBoolean()) {
                return true;
            }
            Thread.sleep(20);
        }
        return false;
    }
}
