package dev.midnightcoder.server;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.NPCDefinition;
import dev.midnightcoder.cache.model.NpcSpawnDefinition;
import dev.midnightcoder.server.combat.CombatDefinitions;
import dev.midnightcoder.server.dialogue.ServerDialogues;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.item.NpcLoot;
import dev.midnightcoder.server.skill.SkillingDefinitions;
import dev.midnightcoder.server.window.ServerShops;
import dev.midnightcoder.server.world.ServerWorld;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * What the game's rules on the server read from the cache, loaded once at startup.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record GameData(
    ServerWorld world,
    ItemDefinitions items,
    NpcLoot loot,
    List<NPCDefinition> npcs,
    List<NpcSpawnDefinition> npcSpawns,
    CombatDefinitions combat,
    SkillingDefinitions skilling,
    ServerShops shops,
    ServerDialogues dialogues
) {

    public GameData {
        npcs = List.copyOf(npcs);
        npcSpawns = List.copyOf(npcSpawns);
    }

    /** @return each NPC's name, by NPC id */
    public Map<Integer, String> npcNames() {
        return npcs.stream()
            .collect(Collectors.toMap(NPCDefinition::getId, NPCDefinition::getName, (first, _) -> first));
    }

    public static GameData load(Path cacheFile) throws IOException, SQLException {
        var cache = DatabaseManager.readOnly(cacheFile);
        var items = ItemDefinitions.load(cacheFile);
        return new GameData(
            ServerWorld.load(cacheFile), items, NpcLoot.load(cacheFile), cache.loadNpcs(), cache.loadNpcSpawns(),
            CombatDefinitions.load(cacheFile, items), SkillingDefinitions.load(cacheFile), new ServerShops(cache.loadShops(), items),
            new ServerDialogues(cache.loadDialogues())
        );
    }
}
