package dev.midnightcoder.cache;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Copies tables from one database into another through their encoded bytes, as the server sends them to clients.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class CacheTableCodecTest {
    private static final String ITEMS = "CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT, value INTEGER, weight REAL, icon BLOB)";

    @TempDir
    Path folder;

    private Connection database(String name, String... statements) throws SQLException {
        var connection = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve(name + ".db"));
        try (var statement = connection.createStatement()) {
            for (var sql : statements) {
                statement.execute(sql);
            }
        }
        return connection;
    }

    @Test
    @DisplayName("a copied table has the same schema, rows and checksum as the original")
    void roundTrip() throws Exception {
        try (var server = database("server", ITEMS,
                 "INSERT INTO items VALUES (1, 'Logs', 5, 1.5, x'00ff10')",
                 "INSERT INTO items VALUES (2, 'Rune ü', NULL, NULL, NULL)");
             var client = database("client")) {
            CacheTableCodec.write(client, "items", CacheTableCodec.encode(server, "items"));
            assertEquals(CacheManifest.compute(server), CacheManifest.compute(client));
            assertEquals(2, CacheManifest.compute(client).tables().get("items").rows());
        }
    }

    @Test
    @DisplayName("an outdated table is replaced, schema and all, leaving other tables alone")
    void replaces() throws Exception {
        try (var server = database("server", ITEMS, "INSERT INTO items VALUES (1, 'Logs', 6, NULL, NULL)");
             var client = database("client", "CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT)",
                 "INSERT INTO items VALUES (1, 'Old logs')", "INSERT INTO items VALUES (9, 'Gone')",
                 "CREATE TABLE npcs (id INTEGER PRIMARY KEY)", "INSERT INTO npcs VALUES (3)")) {
            var npcsBefore = CacheManifest.compute(client).tables().get("npcs");
            CacheTableCodec.write(client, "items", CacheTableCodec.encode(server, "items"));
            assertEquals(CacheManifest.compute(server).tables().get("items"), CacheManifest.compute(client).tables().get("items"));
            assertEquals(npcsBefore, CacheManifest.compute(client).tables().get("npcs"));
        }
    }

    @Test
    @DisplayName("a failed write rolls back with the transaction, leaving the old table")
    void rollsBack() throws Exception {
        try (var server = database("server", ITEMS, "INSERT INTO items VALUES (1, 'Logs', 6, NULL, NULL)");
             var client = database("client", ITEMS, "INSERT INTO items VALUES (1, 'Old', 1, NULL, NULL)")) {
            var before = CacheManifest.compute(client);
            var encoded = CacheTableCodec.encode(server, "items");
            var cut = java.util.Arrays.copyOf(encoded, encoded.length - 4);
            client.setAutoCommit(false);
            assertThrows(IOException.class, () -> CacheTableCodec.write(client, "items", cut));
            client.rollback();
            client.setAutoCommit(true);
            assertEquals(before, CacheManifest.compute(client));
        }
    }

    @Test
    @DisplayName("a schema that isn't a CREATE TABLE for that table is refused")
    void refusesOtherStatements() throws Exception {
        try (var server = database("server", ITEMS); var client = database("client")) {
            var encoded = CacheTableCodec.encode(server, "items");
            var error = assertThrows(IOException.class, () -> CacheTableCodec.write(client, "npcs", encoded));
            assertTrue(error.getMessage().contains("npcs"));
            assertFalse(CacheManifest.compute(client).tables().containsKey("npcs"));
        }
    }

    @Test
    @DisplayName("a missing cache file has an empty manifest, and computing one doesn't create the file")
    void missingFile() throws Exception {
        var file = folder.resolve("missing.db");
        assertEquals(new CacheManifest(Map.of()), CacheManifest.compute(file));
        assertFalse(java.nio.file.Files.exists(file));
    }

    @Test
    @DisplayName("a dropped table is gone from the manifest")
    void drops() throws Exception {
        try (var client = database("client", ITEMS)) {
            CacheTableCodec.drop(client, "items");
            assertTrue(CacheManifest.compute(client).tables().isEmpty());
        }
    }
}
