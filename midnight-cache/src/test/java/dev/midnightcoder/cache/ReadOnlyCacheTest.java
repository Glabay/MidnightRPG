package dev.midnightcoder.cache;

import dev.midnightcoder.cache.model.ItemDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("A cache opened read-only")
class ReadOnlyCacheTest {
    @TempDir
    Path folder;

    @Test
    @DisplayName("reads what is there, and refuses to write")
    void readsButWontWrite() throws Exception {
        var file = folder.resolve("cache.db");
        var logs = new ItemDefinition(1);
        logs.setName("Logs");
        new DatabaseManager("jdbc:sqlite:" + file).saveItems(List.of(logs));

        var cache = DatabaseManager.readOnly(file);
        assertEquals("Logs", cache.loadItems().getFirst().getName());
        assertThrows(SQLException.class, () -> cache.saveItems(List.of(new ItemDefinition(2))));
    }

    @Test
    @DisplayName("isn't made when the file is missing")
    void missing() {
        var file = folder.resolve("missing.db");
        assertThrows(NoSuchFileException.class, () -> DatabaseManager.readOnly(file));
        assertFalse(Files.exists(file));
    }
}
