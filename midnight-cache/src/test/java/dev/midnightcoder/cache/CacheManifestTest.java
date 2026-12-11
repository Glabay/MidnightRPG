package dev.midnightcoder.cache;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the per-table cache checksums used to tell which tables a client must update.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Cache manifest")
class CacheManifestTest {
    @TempDir
    Path tempDir;

    private String database(String name, String... statements) throws SQLException {
        var url = "jdbc:sqlite:" + tempDir.resolve(name + ".db");
        try (var connection = DriverManager.getConnection(url); var statement = connection.createStatement()) {
            for (var sql : statements) {
                statement.execute(sql);
            }
        }
        return url;
    }

    private static final String ITEMS = "CREATE TABLE items (id INTEGER PRIMARY KEY, name TEXT, value INTEGER, icon BLOB)";
    private static final String NPCS = "CREATE TABLE npcs (id INTEGER PRIMARY KEY, name TEXT)";

    @Test
    @DisplayName("is the same for the same rows, whatever order they were added in")
    void orderIndependent() throws SQLException {
        var first = database("a", ITEMS, "INSERT INTO items VALUES (1, 'Logs', 5, x'0102')", "INSERT INTO items VALUES (2, 'Ore', 10, NULL)");
        var second = database("b", ITEMS, "INSERT INTO items VALUES (2, 'Ore', 10, NULL)", "INSERT INTO items VALUES (1, 'Logs', 5, x'0102')");

        assertEquals(CacheManifest.compute(first), CacheManifest.compute(second));
        assertEquals(2, CacheManifest.compute(first).tables().get("items").rows());
    }

    @Test
    @DisplayName("names only the table whose rows changed")
    void changedRow() throws SQLException {
        var before = database("a", ITEMS, NPCS, "INSERT INTO items VALUES (1, 'Logs', 5, NULL)", "INSERT INTO npcs VALUES (1, 'Cow')");
        var after = database("b", ITEMS, NPCS, "INSERT INTO items VALUES (1, 'Logs', 6, NULL)", "INSERT INTO npcs VALUES (1, 'Cow')");

        assertEquals(Set.of("items"), CacheManifest.compute(before).tablesDifferentFrom(CacheManifest.compute(after)));
    }

    @Test
    @DisplayName("tells a number from the same digits stored as text, and a blob byte from another")
    void valueTypesMatter() throws SQLException {
        // An untyped column keeps whatever type it is given; a TEXT column would turn 7 into '7' itself.
        var number = database("a", "CREATE TABLE settings (id INTEGER PRIMARY KEY, value)", "INSERT INTO settings VALUES (1, 7)");
        var text = database("b", "CREATE TABLE settings (id INTEGER PRIMARY KEY, value)", "INSERT INTO settings VALUES (1, '7')");
        var blobA = database("c", ITEMS, "INSERT INTO items VALUES (1, 'Logs', 5, x'01')");
        var blobB = database("d", ITEMS, "INSERT INTO items VALUES (1, 'Logs', 5, x'02')");

        assertNotEquals(CacheManifest.compute(number), CacheManifest.compute(text));
        assertNotEquals(CacheManifest.compute(blobA), CacheManifest.compute(blobB));
    }

    @Test
    @DisplayName("notices a changed schema, even with no rows")
    void schemaChange() throws SQLException {
        var narrow = database("a", NPCS);
        var wide = database("b", "CREATE TABLE npcs (id INTEGER PRIMARY KEY, name TEXT, level INTEGER)");

        assertEquals(Set.of("npcs"), CacheManifest.compute(narrow).tablesDifferentFrom(CacheManifest.compute(wide)));
    }

    @Test
    @DisplayName("lists tables that only one side has")
    void missingTables() throws SQLException {
        var small = CacheManifest.compute(database("a", ITEMS));
        var large = CacheManifest.compute(database("b", ITEMS, NPCS));

        assertEquals(Set.of("npcs"), small.tablesDifferentFrom(large));
        assertEquals(Set.of("npcs"), large.tablesDifferentFrom(small));
    }

    @Test
    @DisplayName("can leave out tables only the server needs")
    void without() throws SQLException {
        var manifest = CacheManifest.compute(database("a", ITEMS, NPCS));

        assertEquals(Set.of("items"), manifest.without(Set.of("npcs")).tables().keySet());
        assertEquals(manifest, CacheManifest.compute(database("a")), "computing again over the same file gives the same result");
    }
}
