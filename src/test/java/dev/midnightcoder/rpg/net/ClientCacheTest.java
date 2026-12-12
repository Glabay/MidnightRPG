package dev.midnightcoder.rpg.net;

import dev.midnightcoder.cache.CacheTableCodec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.concurrent.CompletionException;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Updates are written into a copy, so the cache only changes when a finished update is put in place.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class ClientCacheTest {
    @TempDir
    Path folder;
    private Path file;
    private Path copy;
    private ClientCache cache;

    @BeforeEach
    void create() throws Exception {
        file = folder.resolve("cache.db");
        copy = folder.resolve("cache.db.update");
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + file);
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT)");
            statement.execute("INSERT INTO items VALUES (1, 'Logs')");
        }
        cache = new ClientCache(file);
    }

    @AfterEach
    void close() {
        cache.close();
    }

    @Test
    @DisplayName("an update cut off part-way leaves the cache as it was")
    void interrupted() throws Exception {
        var before = Files.readAllBytes(file);
        cache.startUpdate().join();
        cache.write("items", encodedItems("Ore")).join();
        cache.abandon().join();
        assertArrayEquals(before, Files.readAllBytes(file));
        assertFalse(Files.exists(copy), "the unfinished copy is thrown away");
    }

    @Test
    @DisplayName("a finished update changes the cache only once it's put in place")
    void installs() throws Exception {
        var before = cache.checksums().join();
        cache.startUpdate().join();
        cache.write("items", encodedItems("Ore")).join();
        var updated = cache.finishUpdate(List.of()).join();
        assertNotEquals(before, updated);
        assertEquals(before, cache.checksums().join(), "the server hasn't confirmed it yet");
        cache.install().join();
        assertEquals(updated, cache.checksums().join());
        assertFalse(Files.exists(copy));
    }

    @Test
    @DisplayName("a table that can't be written fails the update without touching the cache")
    void badTable() throws Exception {
        var before = Files.readAllBytes(file);
        cache.startUpdate().join();
        var failure = assertThrows(CompletionException.class, () -> cache.write("items", new byte[] {1, 2, 3}).join());
        assertEquals(ClientCache.CacheUpdateException.class, failure.getCause().getClass());
        cache.abandon().join();
        assertArrayEquals(before, Files.readAllBytes(file));
    }

    /** The items table as a server would send it, with one item of the given name. */
    private byte[] encodedItems(String name) throws Exception {
        var source = folder.resolve("server.db");
        Files.deleteIfExists(source);
        try (var connection = DriverManager.getConnection("jdbc:sqlite:" + source)) {
            try (var statement = connection.createStatement()) {
                statement.execute("CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT)");
                statement.execute("INSERT INTO items VALUES (1, '" + name + "')");
            }
            return CacheTableCodec.encode(connection, "items");
        }
    }
}
