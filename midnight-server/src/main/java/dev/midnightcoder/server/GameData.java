package dev.midnightcoder.server;

import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.NpcLoot;
import dev.midnightcoder.server.skill.ExperienceLimits;
import dev.midnightcoder.server.world.ServerWorld;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;

/**
 * What the game's rules on the server read from the cache, loaded once at startup.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record GameData(ServerWorld world, ItemDefinitions items, NpcLoot loot, ExperienceLimits experience) {

    public static GameData load(Path cacheFile) throws IOException, SQLException {
        return new GameData(ServerWorld.load(cacheFile), ItemDefinitions.load(cacheFile), NpcLoot.load(cacheFile),
            ExperienceLimits.load(cacheFile));
    }
}
