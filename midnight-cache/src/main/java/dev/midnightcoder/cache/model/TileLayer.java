package dev.midnightcoder.cache.model;

/**
 * Which of a region's two maps a tile is painted on.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public enum TileLayer {
    /** The ground map: grass, water, paths, floors and walls. */
    GROUND,
    /** The object map: trees, rocks, fishing spots and the things players make with. */
    OBJECT
}
