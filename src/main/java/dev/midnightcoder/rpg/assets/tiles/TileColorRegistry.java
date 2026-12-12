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
    /** Tile kinds by the opaque ARGB colour they are painted with. */
    private final Map<Integer, TileType> tileTypeRegistry = new HashMap<>();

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

    public void register(int argb, TileType tileType) {
        tileTypeRegistry.put(argb, tileType);
    }

    /** @return the kind of tile painted with this colour, or null for a colour with none */
    public TileType getTileType(int argb) {
        return tileTypeRegistry.get(argb);
    }

    public int getRegistrySize() {
        return tileTypeRegistry.size();
    }


}
