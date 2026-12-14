package dev.midnightcoder.server.item;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.NpcDropDefinition;
import dev.midnightcoder.shared.drop.NPCDropTable;
import dev.midnightcoder.shared.item.ItemAmount;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * What each NPC drops, and where each kind of NPC lives, so a reported kill can be checked and its drop rolled here
 * rather than by the game.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class NpcLoot {
    private static final Logger log = LoggerFactory.getLogger(NpcLoot.class);

    private final Map<Integer, NPCDropTable> tables;

    public NpcLoot(List<NpcDropDefinition> drops) {
        this.tables = Map.copyOf(NPCDropTable.fromCache(drops));
    }

    public static NpcLoot load(Path cacheFile) throws IOException, SQLException {
        var cache = DatabaseManager.readOnly(cacheFile);
        var loot = new NpcLoot(cache.loadNpcDrops());
        log.info("Loaded drop tables for {} NPCs", loot.tables.size());
        return loot;
    }

    /** @return what the NPC dropped this time; nothing for an NPC without a drop table */
    public List<ItemAmount> roll(int npcId, Random random) {
        var table = tables.get(npcId);
        return table == null
            ? List.of()
            : table.rollDrops(random);
    }
}
