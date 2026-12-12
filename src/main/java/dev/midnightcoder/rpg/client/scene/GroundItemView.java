package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.engine.renderer.Renderer;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.CacheImages;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.world.EntityRef;

import java.util.List;
import java.util.Optional;

/**
 * An item lying on the ground, drawn as its icon. A left click picks it up.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GroundItemView implements SceneView {
    private final int uid;
    private final Item item;
    private final int x;
    private final int y;

    public GroundItemView(int uid, Item item, int x, int y) {
        this.uid = uid;
        this.item = item;
        this.x = x;
        this.y = y;
    }

    @Override
    public EntityRef ref() {
        return new EntityRef.GroundItemRef(uid);
    }

    @Override
    public String name() {
        return item.getDefinition().getName();
    }

    @Override
    public List<String> options() {
        return SceneView.optionsOf(item.getDefinition().getGroundActions());
    }

    @Override
    public Optional<String> defaultOption() {
        return options().stream().findFirst();
    }

    @Override
    public boolean contains(int worldX, int worldY) {
        var left = x * Tile.TILE_SIZE;
        var top = y * Tile.TILE_SIZE;
        return worldX >= left && worldX <= left + Tile.TILE_SIZE && worldY >= top && worldY <= top + Tile.TILE_SIZE;
    }

    @Override
    public void update(double delta) {
    }

    @Override
    public void render(Renderer renderer, Camera2D camera) {
        renderer.renderImage(CacheImages.getInstance().itemIcon(item).image(), x * Tile.TILE_SIZE - (int) camera.getX(), y * Tile.TILE_SIZE - (int) camera.getY());
    }

    public int getWorldX() {
        return x * Tile.TILE_SIZE;
    }

    public int getWorldY() {
        return y * Tile.TILE_SIZE;
    }

    public Item getItem() {
        return item;
    }
}
