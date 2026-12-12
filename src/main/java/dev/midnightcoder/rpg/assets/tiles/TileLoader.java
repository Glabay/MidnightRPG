package dev.midnightcoder.rpg.assets.tiles;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;
import dev.midnightcoder.engine.renderer.graphics.Texture;
import dev.midnightcoder.engine.world.tile.CollisionFlag;
import dev.midnightcoder.engine.world.tile.TileType;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.world.tiles.GameObjectTile;
import dev.midnightcoder.rpg.world.tiles.WorldTile;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-02
 */
public class TileLoader {
    private static final Logger log = LoggerFactory.getLogger(TileLoader.class);

    private static TileLoader instance;

    /** Forgets what was read from the cache, so the next {@link #getInstance()} reads it again. */
    public static void reset() {
        instance = null;
    }

    public static TileLoader getInstance() {
        if (instance == null) {
            instance = new TileLoader();
        }
        return instance;
    }

    /**
     * Registers every tile in the cache under the colour it is painted with: ground with its picture and whether it
     * can be walked on, objects with the object they place.
     */
    public void loadTiles() {
        var registry = TileColorRegistry.getInstance();
        var images = CacheImages.getInstance();
        for (var tile : CacheReader.getInstance().getTiles()) {
            tileType(tile, images).ifPresent(type -> registry.register(tile.argb(), type));
        }
        log.info("Loaded {} tiles", registry.getRegistrySize());
    }

    private static Optional<TileType> tileType(TileDefinition tile, CacheImages images) {
        if (tile.getLayer() == TileLayer.OBJECT) {
            return Optional.of(new GameObjectTile(tile.getName(), tile.getObjectId(), null, CollisionFlag.FULL));
        }
        try {
            var picture = new Texture(images.getTextureImage(tile.getTextureId()));
            var collision = tile.isWalkable() ? CollisionFlag.NONE : CollisionFlag.FULL;
            return Optional.of(new WorldTile(tile.getName(), picture, collision));
        }
        catch (IllegalArgumentException e) {
            log.warn("Tile {} ({}) is left out: {}", tile.getId(), tile.getName(), e.getMessage());
            return Optional.empty();
        }
    }
}
