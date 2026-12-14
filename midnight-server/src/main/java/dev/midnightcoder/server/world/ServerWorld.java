package dev.midnightcoder.server.world;

import dev.midnightcoder.shared.world.CollisionMap;
import dev.midnightcoder.shared.world.EdgeCrossing;
import dev.midnightcoder.shared.world.TilePoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sqlite.SQLiteConfig;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.*;

/**
 * Every region in the cache, with the objects its map puts in it and the collision map the server checks steps
 * against. Built once at start-up from the regions' map images, the same way the game builds them. Objects that come
 * and go, such as fires, change the collision map; what stands where is kept by the object rules.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerWorld {
    private static final Logger log = LoggerFactory.getLogger(ServerWorld.class);

    /** A region and a tile in it. */
    public record Place(
        ServerRegion region,
        TilePoint tile
    ) {}

    private final Map<Integer, ServerRegion> regions = new HashMap<>();
    private final Map<Integer, Map<TilePoint, Integer>> mapObjects;
    private final Map<Integer, Integer> objectSizes;

    public ServerWorld(List<ServerRegion> regions) {
        this(regions, Map.of(), Map.of());
    }

    /**
     * @param mapObjects  for each region id, the object its map puts on each tile, by the object's top-left tile
     * @param objectSizes how many tiles across each object is, for those bigger than one
     */
    public ServerWorld(List<ServerRegion> regions, Map<Integer, Map<TilePoint, Integer>> mapObjects, Map<Integer, Integer> objectSizes) {
        regions.forEach(region -> this.regions.put(region.id(), region));
        this.mapObjects = Map.copyOf(mapObjects);
        this.objectSizes = Map.copyOf(objectSizes);
    }

    public static ServerWorld load(Path cacheFile) throws IOException, SQLException {
        var config = new SQLiteConfig();
        config.setReadOnly(true);
        try (var connection = config.createConnection("jdbc:sqlite:" + cacheFile.toAbsolutePath())) {
            var sizes = objectSizes(connection);
            var colours = MapColors.read(connection);
            var regions = new ArrayList<ServerRegion>();
            var objects = new HashMap<Integer, Map<TilePoint, Integer>>();
            try (
                var statement = connection.createStatement(); var row = statement.executeQuery("""
                                                                                               SELECT id, name, landscape_map_id, object_map_id, grid_x, grid_y, connected, spawn_x, spawn_y
                                                                                               FROM regions ORDER BY id""")
            ) {
                while (row.next()) {
                    var placed = mapObjects(image(connection, row.getString("object_map_id")), colours);
                    var collision = collision(image(connection, row.getString("landscape_map_id")), placed, sizes, colours);
                    objects.put(row.getInt("id"), placed);
                    regions.add(
                        new ServerRegion(
                            row.getInt("id"), row.getString("name"), row.getInt("grid_x"), row.getInt("grid_y"), row.getBoolean("connected"),
                            new TilePoint(row.getInt("spawn_x"), row.getInt("spawn_y")), collision
                        ));
                }
            }
            log.info("Loaded {} regions", regions.size());
            return new ServerWorld(regions, objects, sizes);
        }
    }

    /** @return the id of the object the region's map puts with its top-left on this tile, if any */
    public Optional<Integer> mapObject(ServerRegion region, TilePoint tile) {
        return Optional.ofNullable(mapObjects.getOrDefault(region.id(), Map.of())
                                       .get(tile));
    }

    /** @return how many tiles across the object is */
    public int objectSize(int objectId) {
        return objectSizes.getOrDefault(objectId, 1);
    }

    public Optional<ServerRegion> region(int id) {
        return Optional.ofNullable(regions.get(id));
    }

    public List<ServerRegion> regions() {
        return List.copyOf(regions.values());
    }

    /**
     * @return where a player standing on this tile crosses to, if it is on an edge that leads to a neighbour; the
     * same rule the game uses
     */
    public Optional<Place> crossingFrom(ServerRegion region, TilePoint tile) {
        return EdgeCrossing.at(tile.x(), tile.y(), region.width(), region.height())
            .flatMap(crossing -> neighbour(region, crossing.side()).map(
                next -> new Place(next, next.nearestWalkable(new TilePoint(crossing.arrivalX(), crossing.arrivalY())))));
    }

    private Optional<ServerRegion> neighbour(ServerRegion region, EdgeCrossing.Side side) {
        if (! region.connected()) {
            return Optional.empty();
        }
        var x = region.gridX() + side.gridDx();
        var y = region.gridY() + side.gridDy();
        return regions.values()
            .stream()
            .filter(other -> other.connected() && other.gridX() == x && other.gridY() == y)
            .findFirst();
    }

    /**
     * Open ground can be walked on; anything else, or no ground at all, can't. Every object in the object map blocks
     * the tiles it covers, as the game's regions do.
     */
    static CollisionMap collision(BufferedImage landscape, Map<TilePoint, Integer> objects, Map<Integer, Integer> objectSizes, MapColors colours) {
        var map = new CollisionMap(landscape.getWidth(), landscape.getHeight());
        for (var x = 0; x < landscape.getWidth(); x++) {
            for (var y = 0; y < landscape.getHeight(); y++) {
                var open = colours.kindOf(landscape.getRGB(x, y))
                    .orElse(null) instanceof MapColors.Kind.OpenGround;
                map.setGroundBlocked(x, y, ! open);
            }
        }
        objects.forEach((tile, id) -> map.addObject(tile.x(), tile.y(), objectSizes.getOrDefault(id, 1)));
        return map;
    }

    /** @return the object each tile of the object map stands for, by tile */
    static Map<TilePoint, Integer> mapObjects(BufferedImage objects, MapColors colours) {
        var placed = new HashMap<TilePoint, Integer>();
        for (var x = 0; x < objects.getWidth(); x++) {
            for (var y = 0; y < objects.getHeight(); y++) {
                if (colours.kindOf(objects.getRGB(x, y))
                    .orElse(null) instanceof MapColors.Kind.Object(var id)) {
                    placed.put(new TilePoint(x, y), id);
                }
            }
        }
        return Map.copyOf(placed);
    }

    private static Map<Integer, Integer> objectSizes(Connection connection) throws SQLException {
        var sizes = new HashMap<Integer, Integer>();
        try (
            var statement = connection.createStatement(); var row = statement.executeQuery("SELECT id, size FROM objects")
        ) {
            while (row.next()) {
                sizes.put(row.getInt("id"), Math.max(1, row.getInt("size")));
            }
        }
        return sizes;
    }

    private static BufferedImage image(Connection connection, String mapId) throws SQLException, IOException {
        try (var select = connection.prepareStatement("SELECT png_data FROM maps WHERE id = ?")) {
            select.setString(1, mapId);
            try (var row = select.executeQuery()) {
                if (! row.next()) {
                    throw new IOException("Map %s isn't in the cache".formatted(mapId));
                }
                var image = ImageIO.read(new ByteArrayInputStream(row.getBytes(1)));
                if (image == null) {
                    throw new IOException("Map %s isn't an image".formatted(mapId));
                }
                return image;
            }
        }
    }
}
