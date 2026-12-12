package dev.midnightcoder.cache;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests the tiles table and how a tile's colour is read and written.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Tiles table")
class TilesTableTest {
    @TempDir
    Path tempDir;

    @Test
    @DisplayName("tiles keep every field through a save and load")
    void roundTrip() throws SQLException {
        var database = new DatabaseManager("jdbc:sqlite:" + tempDir.resolve("cache.db"));
        var water = new TileDefinition(0);
        water.setName("Water");
        water.setColorHex("#0000ff");
        water.setWalkable(false);
        water.setTextureId(7);
        var tree = new TileDefinition(1);
        tree.setName("Tree");
        tree.setColorHex("#4A883A");
        tree.setLayer(TileLayer.OBJECT);
        tree.setObjectId(14);
        database.saveTiles(List.of(water, tree));

        var loaded = database.loadTiles();
        assertAll(
            () -> assertEquals(2, loaded.size()),
            () -> assertEquals("Water", loaded.get(0).getName()),
            () -> assertEquals("#0000FF", loaded.get(0).getColorHex()),
            () -> assertEquals(TileLayer.GROUND, loaded.get(0).getLayer()),
            () -> assertFalse(loaded.get(0).isWalkable()),
            () -> assertEquals(7, loaded.get(0).getTextureId()),
            () -> assertEquals(TileLayer.OBJECT, loaded.get(1).getLayer()),
            () -> assertEquals(14, loaded.get(1).getObjectId()),
            () -> assertEquals(0xFF4A883A, loaded.get(1).argb())
        );
    }

    @Test
    @DisplayName("a colour must be #RRGGBB, and is kept opaque")
    void colours() {
        assertAll(
            () -> assertEquals(Optional.of(0xFF00FF00), TileDefinition.argbOf("#00ff00")),
            () -> assertEquals(Optional.empty(), TileDefinition.argbOf("00FF00")),
            () -> assertEquals(Optional.empty(), TileDefinition.argbOf("#00FF0")),
            () -> assertEquals(Optional.empty(), TileDefinition.argbOf(null)),
            () -> assertEquals("#7F7F40", TileDefinition.hexOf(0xFF7F7F40)),
            () -> assertEquals("#7F7F40", TileDefinition.hexOf(0x007F7F40))
        );
    }

    @Test
    @DisplayName("a colour that isn't #RRGGBB is ignored")
    void badColourIgnored() {
        var tile = new TileDefinition(0);
        tile.setColorHex("#123456");
        tile.setColorHex("green");
        assertEquals("#123456", tile.getColorHex());
    }
}
