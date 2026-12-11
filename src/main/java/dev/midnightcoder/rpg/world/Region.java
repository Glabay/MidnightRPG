package dev.midnightcoder.rpg.world;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.CollisionFlag;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.GameServices;
import dev.midnightcoder.rpg.assets.PngMapLoader;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.shared.world.CollisionMap;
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
    private final CollisionMap collisionMap;
    private final GameContext context;

    public Region(RegionDefinition definition, GameContext context, GameServices gameServices) {
        this.definition = definition;
        this.context = context;
        log.info("Loading region {} ({})", definition.getId(), definition.getName());
        var mapLoader = new PngMapLoader();
        tileMap = mapLoader.loadMapFile(definition.getLandscapeMapId());
        gameObjects.addAll(mapLoader.loadObjects(this, definition.getObjectMapId(), context));
        mapWidth = tileMap.width;
        mapHeight = tileMap.height;
        collisionMap = buildCollisionMap();
        camera = new Camera2D(WindowConfig.getWindowWidth(), WindowConfig.getWindowHeight(),
            mapWidth * Tile.TILE_SIZE, mapHeight * Tile.TILE_SIZE);

        var factory = new NpcFactory(context, gameServices);
        for (var spawn : gameServices.cacheReader().getNpcSpawns(definition.getId())) {
            npcs.add(factory.create(spawn, this));
        }
    }

    /**
     * Ground that isn't open, or has no tile at all, can't be walked on; every object blocks its tiles too.
     */
    private CollisionMap buildCollisionMap() {
        var map = new CollisionMap(mapWidth, mapHeight);
        for (var x = 0; x < mapWidth; x++) {
            for (var y = 0; y < mapHeight; y++) {
                var tile = tileMap.getTile(x, y);
                map.setGroundBlocked(x, y, tile == null || tile.type().getCollisionFlags() != CollisionFlag.NONE.getMask());
            }
        }
        gameObjects.forEach(object -> block(map, object));
        return map;
    }

    private static void block(CollisionMap map, GameObject object) {
        map.addObject(object.getPosition().getX(), object.getPosition().getY(), object.getDefinition().getSize());
    }

    /** Puts an object in the region, blocking the tiles it stands on. */
    public void addObject(GameObject object) {
        gameObjects.add(object);
        block(collisionMap, object);
    }

    /**
     * Takes an object out of the region, freeing its tiles.
     *
     * @param object the object to remove; one that isn't in the region is ignored
     */
    public void removeObject(GameObject object) {
        if (gameObjects.remove(object)) {
            collisionMap.removeObject(object.getPosition().getX(), object.getPosition().getY(), object.getDefinition().getSize());
        }
    }

    /** Tells whoever can see this region about something that happened in it. */
    public void announce(RegionEvent event) {
        context.announce(this, event);
    }

    public boolean isObjectAt(Vec2i tile) {
        return gameObjects.stream().anyMatch(object -> object.getPosition().equals(tile));
    }

    public CollisionMap getCollisionMap() {
        return collisionMap;
    }

    public RegionDefinition getDefinition() {
        return definition;
    }

    public int getId() {
        return definition.getId();
    }

    /**
     * @return true when the ground at the tile can be walked on and no object stands there
     */
    public boolean isWalkable(int tileX, int tileY) {
        return collisionMap.isWalkable(tileX, tileY);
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

    /**
     * @return the region's objects; add and remove them through {@link #addObject} and {@link #removeObject}, which
     * keep the collision map in step
     */
    @Override
    public List<GameObject> getGameObjects() {
        return gameObjects;
    }
}
