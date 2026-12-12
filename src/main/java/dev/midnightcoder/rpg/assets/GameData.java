package dev.midnightcoder.rpg.assets;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.assets.tiles.TileColorRegistry;
import dev.midnightcoder.rpg.assets.tiles.TileLoader;

/**
 * Everything the game reads from the cache before it can show a screen that uses it: the cache's definitions,
 * the images cut from it, and the tiles.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GameData {

    private GameData() {
    }

    public static void load() {
        CacheReader.getInstance();
        AssetManager.getInstance().loadAssets();
    }

    /** Forgets everything read from the cache and reads it again, after the cache file was replaced. */
    public static void reload() {
        CacheReader.reset();
        CacheImages.reset();
        TileLoader.reset();
        TileColorRegistry.reset();
        load();
    }
}
