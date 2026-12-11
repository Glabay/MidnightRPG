package dev.midnightcoder.rpg.assets;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.TileMap;
import dev.midnightcoder.engine.world.loader.MapLoader;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.tiles.TileColorRegistry;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.world.tiles.GameObjectTile;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public class PngMapLoader extends MapLoader {
    private static final Logger log = LoggerFactory.getLogger(PngMapLoader.class);

    public TileMap loadMapFile(String uuid) {
        var cacheReader = CacheReader.getInstance();
        var mapDefinition = cacheReader.getCacheManager().getMap(UUID.fromString(uuid));
        var mapBytes = mapDefinition.getPngData();
        BufferedImage image;
        try {
            image = ImageIO.read(new ByteArrayInputStream(mapBytes));
            if (image == null)
                throw new RuntimeException("Failed to load map image from bytes: " + uuid);
        }
        catch (Exception e) {
            throw new RuntimeException("Failed to load map file: " + uuid, e);
        }
        var width = image.getWidth();
        var height = image.getHeight();
        var tileMap = new TileMap(width, height);

        for (int x = 0; x < width; x++) {
            for (int y = 0; y < height; y++) {
                var pixel = image.getRGB(x, y);
                var hexStr = String.format("0x%08X", pixel);
                var tileType = TileColorRegistry.getInstance().getTileType(hexStr);
                if (tileType == null)
                    continue;
                tileMap.setTile(x, y, new Tile(x, y, tileType));
            }
        }
        return tileMap;
    }

    @Override
    public void loadObjectMapFile(GameMap currentMap, String uuid) {
        throw new UnsupportedOperationException("Use loadObjects(GameMap, String, GameScreen) instead");
    }

    /**
     * Creates a {@link GameObject} for every pixel whose colour is registered to a cache object.
     */
    public List<GameObject> loadObjects(GameMap currentMap, String uuid, GameScreen gameScreen) {
        var image = readMapImage(uuid);
        var objects = new ArrayList<GameObject>();
        for (int x = 0; x < image.getWidth(); x++) {
            for (int y = 0; y < image.getHeight(); y++) {
                var hexStr = String.format("0x%08X", image.getRGB(x, y));
                if (TileColorRegistry.getInstance().getTileType(hexStr) instanceof GameObjectTile objectTile) {
                    log.debug("Creating object {} at ({}, {})", objectTile.getObjectId(), x, y);
                    objects.add(new GameObject(objectTile.getObjectId(), currentMap, new Vec2i(x, y), gameScreen));
                }
            }
        }
        return objects;
    }

    private BufferedImage readMapImage(String uuid) {
        var mapBytes = CacheReader.getInstance().getCacheManager().getMap(UUID.fromString(uuid)).getPngData();
        try {
            var image = ImageIO.read(new ByteArrayInputStream(mapBytes));
            if (image == null)
                throw new IllegalStateException("Cached map is not a readable image: " + uuid);
            return image;
        }
        catch (IOException e) {
            throw new UncheckedIOException("Failed to read cached map: " + uuid, e);
        }
    }
}
