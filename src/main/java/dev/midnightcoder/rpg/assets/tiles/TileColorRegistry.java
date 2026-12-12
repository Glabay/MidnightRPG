package dev.midnightcoder.rpg.assets.tiles;

import dev.midnightcoder.engine.world.tile.TileType;

import java.util.HashMap;
import java.util.Map;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-01
 */
public class TileColorRegistry {
    private final Map<String, TileType> tileTypeRegistry = new HashMap<>();

    private static TileColorRegistry instance;

    /** Forgets what was read from the cache, so the next {@link #getInstance()} reads it again. */
    public static void reset() {
        instance = null;
    }

    public static TileColorRegistry getInstance() {
        if (instance == null) {
            instance = new TileColorRegistry();
        }
        return instance;
    }

    public void register(TileColor color, TileType tileType) {
        tileTypeRegistry.put(color.getColorCode(), tileType);
    }

    public TileType getTileType(String colorCode) {
        return tileTypeRegistry.get(colorCode);
    }

    public int getRegistrySize() {
        return tileTypeRegistry.size();
    }


}
