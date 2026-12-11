package dev.midnightcoder.rpg.drop;

import dev.midnightcoder.cache.model.NpcDropDefinition;
import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.entity.ground.GroundItemManager;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-09-06
 */
public class DropManager {
    private static final Logger log = LoggerFactory.getLogger(DropManager.class);

    private final Map<Integer, NPCDropTable> dropTables = new ConcurrentHashMap<>();
    private final GroundItemManager groundItemManager;

    /**
     * @param drops every NPC drop row from the cache
     */
    public DropManager(GroundItemManager groundItemManager, List<NpcDropDefinition> drops) {
        this.groundItemManager = groundItemManager;
        buildTables(drops).values().forEach(this::register);
    }

    /**
     * Groups the cache's drop rows into one drop table per NPC.
     */
    static Map<Integer, NPCDropTable> buildTables(List<NpcDropDefinition> drops) {
        var tables = new HashMap<Integer, NPCDropTable>();
        for (var drop : drops) {
            var rarity = DropRarity.fromCache(drop.getRarity());
            var item = DropItem.of(drop.getItemId(), drop.getMinAmount(), drop.getMaxAmount(), drop.getWeight());
            tables.computeIfAbsent(drop.getNpcId(), NPCDropTable::new).addDrop(rarity, item);
        }
        return tables;
    }

    public void register(NPCDropTable dropTable) {
        if (dropTable != null) {
            dropTables.put(dropTable.getNpcId(), dropTable);
        }
    }

    public void register(int npcId, NPCDropTable dropTable) {
        if (dropTable != null) {
            dropTables.put(npcId, dropTable);
        }
    }

    public NPCDropTable getDropTable(int npcId) {
        return dropTables.get(npcId);
    }

    public boolean hasDropTable(int npcId) {
        return dropTables.containsKey(npcId);
    }

    public List<Item> rollDrops(int npcId) {
        NPCDropTable table = getDropTable(npcId);
        if (table == null) {
            return Collections.emptyList();
        }
        return table.rollDrops();
    }

    public List<Item> rollDrops(int npcId, Random random) {
        NPCDropTable table = getDropTable(npcId);
        if (table == null) {
            return Collections.emptyList();
        }
        return table.rollDrops(random);
    }

    /**
     * Spawns ground items for the killed NPC at its tile location.
     */
    public List<GroundItem> dropItems(NPC npc, Player killer) {
        if (npc == null) return Collections.emptyList();

        var table = npc.getDropTable();
        if (table == null)
            table = getDropTable(npc.getId());

        // Redundancy check
        if (table == null)
            return Collections.emptyList();

        var items = table.rollDrops();
        var groundItems = new ArrayList<GroundItem>();
        var tilePos = new Vec2i(npc.getX() >> 5, npc.getY() >> 5);

        for (var item : items) {
            GroundItem groundItem = GroundItem.of(item)
                    .at(tilePos)
                    .onMap(npc.getCurrentMap())
                    .withOwner(killer);
            groundItemManager
                .addGroundItem(groundItem);

            groundItems.add(groundItem);
            log.info("Dropped {} ({}) at {} for killer {}", item.getDefinition().getName(), item.getQuantity(), tilePos, killer != null ? killer.getProfile().getUsername() : "none");
        }

        return groundItems;
    }
}
