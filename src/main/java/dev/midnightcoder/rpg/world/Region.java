package dev.midnightcoder.rpg.world;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.CollisionFlag;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.PngMapLoader;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.scene.impl.GameScreen;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * A region of the world, built from its cache definition: the ground and object maps, and the NPCs that
 * spawn in it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Region extends GameMap {
    private static final Logger log = LoggerFactory.getLogger(Region.class);
    private static final int SEARCH_RADIUS = 6;

    private final RegionDefinition definition;
    private final List<NPC> npcs = new ArrayList<>();
    private final List<GameObject> gameObjects = new ArrayList<>();

    public Region(RegionDefinition definition, GameScreen gameScreen, GameServices gameServices) {
        this.definition = definition;
        log.info("Loading region {} ({})", definition.getId(), definition.getName());
        var mapLoader = new PngMapLoader();
        tileMap = mapLoader.loadMapFile(definition.getLandscapeMapId());
        gameObjects.addAll(mapLoader.loadObjects(this, definition.getObjectMapId(), gameScreen));
        mapWidth = tileMap.width;
        mapHeight = tileMap.height;
        camera = new Camera2D(WindowConfig.getWindowWidth(), WindowConfig.getWindowHeight(),
            mapWidth * Tile.TILE_SIZE, mapHeight * Tile.TILE_SIZE);

        var factory = new NpcFactory(gameScreen, gameServices);
        for (var spawn : gameServices.cacheReader().getNpcSpawns(definition.getId())) {
            npcs.add(factory.create(spawn, this));
        }
    }

    public RegionDefinition getDefinition() {
        return definition;
    }

    public int getId() {
        return definition.getId();
    }

    /**
     * @return true when the ground at the tile can be walked on
     */
    public boolean isWalkable(int tileX, int tileY) {
        var tile = tileMap.getTile(tileX, tileY);
        return tile != null && tile.type().getCollisionFlags() == CollisionFlag.NONE.getMask();
    }

    /**
     * @return the tile itself when it can be walked on, otherwise the closest one that can, or the region's arrival
     * point when there is none nearby
     */
    public Vec2i nearestWalkable(Vec2i tile) {
        for (var radius = 0; radius <= SEARCH_RADIUS; radius++) {
            for (var dx = -radius; dx <= radius; dx++) {
                for (var dy = -radius; dy <= radius; dy++) {
                    var onRing = Math.abs(dx) == radius || Math.abs(dy) == radius;
                    if (onRing && isWalkable(tile.getX() + dx, tile.getY() + dy)) {
                        return new Vec2i(tile.getX() + dx, tile.getY() + dy);
                    }
                }
            }
        }
        return new Vec2i(definition.getSpawnX(), definition.getSpawnY());
    }

    @Override
    public List<NPC> getEntities() {
        return npcs;
    }

    @Override
    public List<GameObject> getGameObjects() {
        return gameObjects;
    }
}
