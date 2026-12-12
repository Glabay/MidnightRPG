package dev.midnightcoder.cache.regions;

/**
 * What the region canvas draws over the maps.
 *
 * @param grid    lines between tiles
 * @param blocked a red tint on every tile players can't walk on
 * @param npcs    where the region's NPCs spawn
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record Overlays(boolean grid, boolean blocked, boolean npcs) {
    public static final Overlays DEFAULT = new Overlays(true, false, true);

    public Overlays withGrid(boolean grid) {
        return new Overlays(grid, blocked, npcs);
    }

    public Overlays withBlocked(boolean blocked) {
        return new Overlays(grid, blocked, npcs);
    }

    public Overlays withNpcs(boolean npcs) {
        return new Overlays(grid, blocked, npcs);
    }
}
