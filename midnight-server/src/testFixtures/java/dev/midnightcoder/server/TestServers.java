package dev.midnightcoder.server;

import dev.midnightcoder.server.net.DevCertificate;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.Duration;
import java.util.Random;

/**
 * Makes what a test server needs in a folder: a certificate, a small cache with one table larger than a chunk and
 * one table only the server keeps, and room for an accounts database.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class TestServers {
    public static final String CACHE_FILE = "cache.db";
    public static final String ACCOUNTS_FILE = "accounts.db";
    /** Far fewer rounds than a real server uses, so tests don't wait on hashing. */
    public static final int PASSWORD_ITERATIONS = 1000;

    private TestServers() {
    }

    public static ServerConfig config(Path folder, Duration handshakeTimeout) throws Exception {
        // A server restarted on the same folder keeps its certificate, cache and accounts.
        if (!Files.exists(folder.resolve(CACHE_FILE))) {
            DevCertificate.write(folder);
            writeCache(folder.resolve(CACHE_FILE));
        }
        return new ServerConfig("127.0.0.1", 0, folder.resolve(DevCertificate.CERTIFICATE_FILE),
            folder.resolve(DevCertificate.KEY_FILE), folder.resolve(CACHE_FILE),
            new ServerConfig.Accounts(folder.resolve(ACCOUNTS_FILE), PASSWORD_ITERATIONS),
            new ServerConfig.Timeouts(handshakeTimeout, Duration.ofSeconds(10), Duration.ofSeconds(30),
                Duration.ofSeconds(60), Duration.ofSeconds(30), Duration.ofSeconds(10)));
    }

    public static void writeCache(Path file) throws Exception {
        var blob = new byte[200_000];
        new Random(7).nextBytes(blob);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT, value INTEGER)");
            statement.execute("INSERT INTO items VALUES (1, 'Logs', 5), (2, 'Ore', 10)");
            statement.execute("CREATE TABLE npcs (id INTEGER PRIMARY KEY, name TEXT)");
            statement.execute("INSERT INTO npcs VALUES (1, 'Cow')");
            statement.execute("CREATE TABLE npc_drops (id INTEGER PRIMARY KEY, npc_id INTEGER, item_id INTEGER)");
            statement.execute("INSERT INTO npc_drops VALUES (1, 1, 1)");
            statement.execute("CREATE TABLE maps (id TEXT PRIMARY KEY, png_data BLOB)");
            try (var insert = connection.prepareStatement("INSERT INTO maps VALUES ('island', ?)")) {
                insert.setBytes(1, blob);
                insert.executeUpdate();
            }
        }
    }
}
