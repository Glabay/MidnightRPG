package dev.midnightcoder.cache.tiles;

import dev.midnightcoder.cache.CacheManager;
import dev.midnightcoder.cache.model.TileDefinition;
import javafx.scene.image.Image;
import javafx.scene.image.WritableImage;

import java.io.ByteArrayInputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * The pictures of tiles, textures and objects, cut from the cache's sprites and sprite sheets. Each is made once and
 * kept, so make a new one after the sprites or textures change.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class TileImages {
    private final CacheManager cache;
    private final Map<Integer, Optional<Image>> sprites = new HashMap<>();
    private final Map<Integer, Optional<Image>> textures = new HashMap<>();

    public TileImages(CacheManager cache) {
        this.cache = cache;
    }

    /** @return the tile's picture: a ground tile's texture, or the texture of the object an object tile places */
    public Optional<Image> of(TileDefinition tile) {
        return switch (tile.getLayer()) {
            case GROUND -> texture(tile.getTextureId());
            case OBJECT -> object(tile.getObjectId());
        };
    }

    public Optional<Image> object(int objectId) {
        return cache.getObjects().stream()
            .filter(object -> object.getId() == objectId)
            .findFirst()
            .flatMap(object -> texture(object.getTextureId()));
    }

    public Optional<Image> texture(int textureId) {
        return textures.computeIfAbsent(textureId, this::cutTexture);
    }

    private Optional<Image> cutTexture(int textureId) {
        var found = cache.getTextures().stream().filter(texture -> texture.getId() == textureId).findFirst();
        if (found.isEmpty()) {
            return Optional.empty();
        }
        var texture = found.get();
        if (texture.getSpriteId() >= 0) {
            return sprite(texture.getSpriteId());
        }
        return cache.getSpriteSheets().stream()
            .filter(sheet -> sheet.getId() == texture.getSpriteSheetId())
            .findFirst()
            .flatMap(sheet -> sprite(sheet.getSpriteId()).flatMap(image -> {
                var x = (texture.getFrameIndex() % sheet.getCols()) * sheet.getFrameWidth();
                var y = (texture.getFrameIndex() / sheet.getCols()) * sheet.getFrameHeight();
                var fits = texture.getFrameIndex() >= 0 && x + sheet.getFrameWidth() <= image.getWidth()
                    && y + sheet.getFrameHeight() <= image.getHeight();
                return fits
                    ? Optional.of(new WritableImage(image.getPixelReader(), x, y, sheet.getFrameWidth(), sheet.getFrameHeight()))
                    : Optional.empty();
            }));
    }

    private Optional<Image> sprite(int spriteId) {
        return sprites.computeIfAbsent(spriteId, id -> cache.getSprites().stream()
            .filter(sprite -> sprite.getId() == id)
            .findFirst()
            .filter(sprite -> sprite.getPngData() != null && sprite.getPngData().length > 0)
            .map(sprite -> new Image(new ByteArrayInputStream(sprite.getPngData())))
            .filter(image -> !image.isError()));
    }
}
