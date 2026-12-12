package dev.midnightcoder.rpg.assets;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.cache.model.SpriteSheet;
import dev.midnightcoder.engine.entity.Direction;
import dev.midnightcoder.engine.renderer.graphics.Texture;
import dev.midnightcoder.shared.item.Item;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * Turns the cache's sprite bytes into images for drawing, and keeps each one so it is decoded only once. The
 * cache itself holds only data, so the server can use it without a screen.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CacheImages {
    /** The order NPC and player sprite sheets lay out their walking rows. */
    private static final Direction[] WALKING_ROWS = {Direction.SOUTH, Direction.NORTH, Direction.WEST, Direction.EAST};

    private static CacheImages instance;

    private final CacheReader cacheReader;
    private final Map<Integer, Texture> sprites = new HashMap<>();
    private final Map<Integer, BufferedImage> textures = new HashMap<>();
    private final Map<Integer, Map<Direction, BufferedImage[]>> walkingFrames = new HashMap<>();

    public CacheImages(CacheReader cacheReader) {
        this.cacheReader = cacheReader;
    }

    /** Forgets what was read from the cache, so the next {@link #getInstance()} reads it again. */
    public static void reset() {
        instance = null;
    }

    public static CacheImages getInstance() {
        if (instance == null) {
            instance = new CacheImages(CacheReader.getInstance());
        }
        return instance;
    }

    /**
     * @return the whole sprite
     * @throws IllegalArgumentException when the cache has no such sprite
     * @throws IllegalStateException when its bytes aren't a readable image
     */
    public Texture getTexture(int spriteId) {
        return sprites.computeIfAbsent(spriteId, id -> new Texture(decode(id)));
    }

    /** @return the picture of the item drawn in slots and on the ground */
    public Texture itemIcon(Item item) {
        return getTexture(item.getDefinition().getSpriteId());
    }

    /**
     * Resolves a texture entry to its image, whether it points at a whole sprite or at one frame of a sprite sheet.
     */
    public BufferedImage getTextureImage(int textureId) {
        return textures.computeIfAbsent(textureId, this::resolveTexture);
    }

    /**
     * @return the walking frames of a sprite sheet by facing, or an empty map when the sheet doesn't exist
     */
    public Map<Direction, BufferedImage[]> walkingFrames(int spriteSheetId) {
        return walkingFrames.computeIfAbsent(spriteSheetId, id -> cacheReader.getSpriteSheet(id)
            .map(this::sliceWalkingRows)
            .orElse(Map.of()));
    }

    private Map<Direction, BufferedImage[]> sliceWalkingRows(SpriteSheet sheet) {
        var image = getTexture(sheet.getSpriteId()).image();
        var frames = new EnumMap<Direction, BufferedImage[]>(Direction.class);
        for (var row = 0; row < sheet.getRows(); row++) {
            frames.put(WALKING_ROWS[Math.min(row, WALKING_ROWS.length - 1)], sliceRow(image, sheet, row));
        }
        return frames;
    }

    private static BufferedImage[] sliceRow(BufferedImage image, SpriteSheet sheet, int row) {
        var frames = new BufferedImage[sheet.getCols()];
        for (var col = 0; col < sheet.getCols(); col++) {
            frames[col] = image.getSubimage(col * sheet.getFrameWidth(), row * sheet.getFrameHeight(),
                sheet.getFrameWidth(), sheet.getFrameHeight());
        }
        return frames;
    }

    private BufferedImage resolveTexture(int textureId) {
        var texture = cacheReader.getTextureDefinition(textureId)
            .orElseThrow(() -> new IllegalArgumentException("Texture not found in cache: " + textureId));
        if (texture.getSpriteSheetId() < 0) {
            return getTexture(texture.getSpriteId()).image();
        }
        var sheet = cacheReader.getSpriteSheet(texture.getSpriteSheetId())
            .orElseThrow(() -> new IllegalArgumentException("Sprite sheet not found in cache: " + texture.getSpriteSheetId()));
        var frame = texture.getFrameIndex();
        return getTexture(sheet.getSpriteId()).image().getSubimage(
            (frame % sheet.getCols()) * sheet.getFrameWidth(),
            (frame / sheet.getCols()) * sheet.getFrameHeight(),
            sheet.getFrameWidth(),
            sheet.getFrameHeight());
    }

    private BufferedImage decode(int spriteId) {
        var png = cacheReader.getSpritePng(spriteId)
            .orElseThrow(() -> new IllegalArgumentException("Sprite not found in cache: " + spriteId));
        if (png == null || png.length == 0) {
            throw new IllegalStateException("Sprite data is empty for ID: " + spriteId);
        }
        try {
            var image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null) {
                throw new IllegalStateException("Failed to decode PNG data for sprite ID: " + spriteId);
            }
            return image;
        }
        catch (IOException e) {
            throw new IllegalStateException("Failed to load texture from sprite cache ID: " + spriteId, e);
        }
    }
}
