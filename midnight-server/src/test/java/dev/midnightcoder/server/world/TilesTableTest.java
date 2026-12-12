package dev.midnightcoder.server.world;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Checks the cache's tiles table against the maps, and that the server reads each tile for what it is.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("The cache's tiles")
class TilesTableTest {
    private static final Path CACHE = Path.of("../midnight_cache/cache.db");

    private record Tile(String name, int argb, String layer, boolean walkable, int textureId, int objectId) {
    }

    private record RegionMaps(String name, BufferedImage ground, BufferedImage objects) {
    }

    private static List<Tile> tiles;
    private static MapColors colours;
    private static List<RegionMaps> regions;
    private static Set<Integer> textureIds;
    private static Set<Integer> objectIds;

    @BeforeAll
    static void readCache() throws SQLException, IOException {
        var config = new SQLiteConfig();
        config.setReadOnly(true);
        try (var connection = config.createConnection("jdbc:sqlite:" + CACHE.toAbsolutePath())) {
            tiles = readTiles(connection);
            colours = MapColors.read(connection);
            regions = readRegions(connection);
            textureIds = ids(connection, "textures");
            objectIds = ids(connection, "objects");
        }
    }

    @Test
    @DisplayName("the server reads every tile's colour as open ground, blocked ground, or its object")
    void serverReadsEachTile() {
        for (var tile : tiles) {
            MapColors.Kind expected = switch (tile.layer()) {
                case "OBJECT" -> new MapColors.Kind.Object(tile.objectId());
                default -> tile.walkable() ? new MapColors.Kind.OpenGround() : new MapColors.Kind.BlockedGround();
            };
            assertEquals(expected, colours.kindOf(tile.argb()).orElse(null), tile.name());
        }
    }

    @Test
    @DisplayName("every colour a map is painted with has a tile on that map's layer; empty object pixels need none")
    void everyPaintedColourHasATile() {
        var byColour = tiles.stream().collect(Collectors.toMap(Tile::argb, Function.identity()));
        var missing = new TreeSet<String>();
        for (var region : regions) {
            missing.addAll(missingOn(region.name() + " ground", region.ground(), "GROUND", byColour));
            missing.addAll(missingOn(region.name() + " objects", region.objects(), "OBJECT", byColour));
        }
        assertEquals(Set.of(), missing);
    }

    @Test
    @DisplayName("every tile has its own colour, and its picture or object is in the cache")
    void tilesAreWhole() {
        var colours = new HashSet<Integer>();
        for (var tile : tiles) {
            assertTrue(colours.add(tile.argb()), () -> tile.name() + " shares its colour");
            if (tile.layer().equals("GROUND")) {
                assertTrue(textureIds.contains(tile.textureId()), () -> tile.name() + " has no texture");
            }
            else {
                assertTrue(objectIds.contains(tile.objectId()), () -> tile.name() + " has no object");
            }
        }
    }

    private static Set<String> missingOn(String map, BufferedImage image, String layer, Map<Integer, Tile> byColour) {
        var missing = new TreeSet<String>();
        for (var x = 0; x < image.getWidth(); x++) {
            for (var y = 0; y < image.getHeight(); y++) {
                var argb = image.getRGB(x, y);
                var tile = byColour.get(argb);
                var empty = layer.equals("OBJECT") && argb == 0;
                if (!empty && (tile == null || !tile.layer().equals(layer))) {
                    missing.add("%s: #%08X".formatted(map, argb));
                }
            }
        }
        return missing;
    }

    private static List<Tile> readTiles(Connection connection) throws SQLException {
        var list = new ArrayList<Tile>();
        try (var statement = connection.createStatement();
             var row = statement.executeQuery("SELECT * FROM tiles ORDER BY id")) {
            while (row.next()) {
                var argb = 0xFF000000 | Integer.parseInt(row.getString("color_hex").substring(1), 16);
                list.add(new Tile(row.getString("name"), argb, row.getString("layer"), row.getInt("walkable") == 1,
                    row.getInt("texture_id"), row.getInt("object_id")));
            }
        }
        assertFalse(list.isEmpty(), "The cache has no tiles");
        return list;
    }

    private static List<RegionMaps> readRegions(Connection connection) throws SQLException, IOException {
        var list = new ArrayList<RegionMaps>();
        try (var statement = connection.createStatement();
             var row = statement.executeQuery("SELECT name, landscape_map_id, object_map_id FROM regions")) {
            while (row.next()) {
                list.add(new RegionMaps(row.getString("name"), image(connection, row.getString("landscape_map_id")),
                    image(connection, row.getString("object_map_id"))));
            }
        }
        return list;
    }

    private static BufferedImage image(Connection connection, String mapId) throws SQLException, IOException {
        try (var select = connection.prepareStatement("SELECT png_data FROM maps WHERE id = ?")) {
            select.setString(1, mapId);
            try (var row = select.executeQuery()) {
                assertTrue(row.next(), "Map " + mapId + " isn't in the cache");
                return ImageIO.read(new ByteArrayInputStream(row.getBytes(1)));
            }
        }
    }

    private static Set<Integer> ids(Connection connection, String table) throws SQLException {
        var ids = new HashSet<Integer>();
        try (var statement = connection.createStatement(); var row = statement.executeQuery("SELECT id FROM " + table)) {
            while (row.next()) {
                ids.add(row.getInt(1));
            }
        }
        return ids;
    }
}
