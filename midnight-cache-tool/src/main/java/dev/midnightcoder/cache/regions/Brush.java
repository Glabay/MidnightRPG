package dev.midnightcoder.cache.regions;

import dev.midnightcoder.cache.model.TileDefinition;
import dev.midnightcoder.cache.model.TileLayer;

/**
 * What the region canvas paints with: a tile, or nothing on the object map to clear it.
 *
 * @param tileId the tile, or -1 for the eraser
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record Brush(TileLayer layer, int argb, String name, int tileId) {
    /** Clears objects from the object map. */
    public static final Brush ERASER = new Brush(TileLayer.OBJECT, MapLayer.EMPTY, "Empty (removes objects)", -1);

    public static Brush of(TileDefinition tile) {
        return new Brush(tile.getLayer(), tile.argb(), tile.getName(), tile.getId());
    }
}
