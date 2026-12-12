package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.cache.model.ObjectDefinition;
import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.rpg.world.EntityRef;

import java.awt.image.BufferedImage;
import java.util.List;

/**
 * An object as the screen draws it: its texture over the tiles it covers.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ObjectView implements SceneView {
    private final int x;
    private final int y;
    private final ObjectDefinition definition;
    private final BufferedImage image;
    private final int size;

    public ObjectView(int x, int y, ObjectDefinition definition) {
        this.x = x;
        this.y = y;
        this.definition = definition;
        this.image = CacheImages.getInstance().getTextureImage(definition.getTextureId());
        this.size = definition.getSize() * Tile.TILE_SIZE;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.ObjectRef(x, y);
    }

    @Override
    public String name() {
        return definition.getName();
    }

    @Override
    public List<String> options() {
        return SceneView.optionsOf(definition.getActions());
    }

    @Override
    public boolean contains(int worldX, int worldY) {
        var left = x * Tile.TILE_SIZE;
        var top = y * Tile.TILE_SIZE;
        return worldX >= left && worldX <= left + size && worldY >= top && worldY <= top + size;
    }

    @Override
    public void update(double delta) {
    }

    @Override
    public void render(Renderer renderer, Camera2D camera) {
        renderer.renderImage(image, x * Tile.TILE_SIZE - (int) camera.getX(), y * Tile.TILE_SIZE - (int) camera.getY(), size, size);
    }

    public ObjectDefinition getDefinition() {
        return definition;
    }

    public int getX() {
        return x;
    }

    public int getY() {
        return y;
    }
}
