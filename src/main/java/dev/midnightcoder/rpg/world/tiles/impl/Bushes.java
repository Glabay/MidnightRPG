package dev.midnightcoder.rpg.world.tiles.impl;

import dev.midnightcoder.engine.world.tile.CollisionFlag;
import dev.midnightcoder.rpg.world.tiles.GameObjectTile;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-20
 */
public class Bushes extends GameObjectTile {
    public Bushes(String id, int objectId) {
        super(id, objectId, null, CollisionFlag.FULL);
    }
}
