package dev.midnightcoder.rpg.client.scene;

import dev.midnightcoder.cache.model.RegionDefinition;
import dev.midnightcoder.engine.entity.EngineEntity;
import dev.midnightcoder.engine.renderer.camera.Camera2D;
import dev.midnightcoder.engine.window.WindowConfig;
import dev.midnightcoder.engine.world.GameMap;
import dev.midnightcoder.engine.world.tile.Tile;
import dev.midnightcoder.rpg.assets.PngMapLoader;

import java.util.List;

/**
 * A region's landscape as the screen draws it, with the camera that looks at it. What stands on it comes from the
 * game, in the {@link ClientScene}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ClientMap extends GameMap {
    private final int regionId;

    public ClientMap(RegionDefinition definition) {
        this.regionId = definition.getId();
        tileMap = new PngMapLoader().loadMapFile(definition.getLandscapeMapId());
        mapWidth = tileMap.width;
        mapHeight = tileMap.height;
        camera = new Camera2D(WindowConfig.getWindowWidth(), WindowConfig.getWindowHeight(),
            mapWidth * Tile.TILE_SIZE, mapHeight * Tile.TILE_SIZE);
    }

    public int getRegionId() {
        return regionId;
    }

    @Override
    public List<?> getEntities() {
        return List.of();
    }

    @Override
    public List<? extends EngineEntity> getGameObjects() {
        return List.of();
    }
}
