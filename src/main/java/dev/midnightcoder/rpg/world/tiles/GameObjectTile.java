package dev.midnightcoder.rpg.world.tiles;

import dev.midnightcoder.engine.renderer.graphics.Texture;
import dev.midnightcoder.engine.world.tile.CollisionFlag;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-20
 */
public class GameObjectTile extends WorldTile {
    private final int objectId;

    public GameObjectTile(String id, int objectId, Texture texture, CollisionFlag flag) {
        super(id, texture, flag);
        this.objectId = objectId;
    }

    /**
     * The cache object definition placed wherever this colour appears on an object map.
     */
    public int getObjectId() {
        return objectId;
    }
}
