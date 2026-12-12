package dev.midnightcoder.rpg.drop;

import dev.midnightcoder.shared.drop.DropRarity;
import dev.midnightcoder.cache.model.NpcDropDefinition;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for how {@link DropManager} turns the cache's drop rows into drop tables.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("DropManager Tests")
class DropManagerTest {

    private static NpcDropDefinition drop(int npcId, int itemId, String rarity, int weight) {
        var drop = new NpcDropDefinition(0);
        drop.setNpcId(npcId);
        drop.setItemId(itemId);
        drop.setRarity(rarity);
        drop.setWeight(weight);
        return drop;
    }

    @Test
    @DisplayName("groups rows into one table per NPC")
    void groupsByNpc() {
        var tables = DropManager.buildTables(List.of(
            drop(1, 10, "COMMON", 10),
            drop(2, 14, "ALWAYS", 1),
            drop(1, 3, "ULTRA", 1)
        ));
        assertEquals(2, tables.size());
        assertEquals(1, tables.get(1).getTable(DropRarity.COMMON).size());
        assertEquals(1, tables.get(1).getTable(DropRarity.ULTRA).size());
        assertEquals(1, tables.get(2).getTable(DropRarity.ALWAYS).size());
    }

    @Test
    @DisplayName("keeps each item's weight within its rarity")
    void keepsWeights() {
        var tables = DropManager.buildTables(List.of(
            drop(1, 10, "COMMON", 10),
            drop(1, 1, "common", 5)
        ));
        assertEquals(15, tables.get(1).getTable(DropRarity.COMMON).getTotalItemWeight());
    }

    @Test
    @DisplayName("an NPC with no rows has no table")
    void noRowsNoTable() {
        assertTrue(DropManager.buildTables(List.of()).isEmpty());
    }

    @Test
    @DisplayName("rejects a rarity the game doesn't know instead of treating it as common")
    void rejectsUnknownRarity() {
        var drops = List.of(drop(1, 10, "LEGENDARY", 1));
        assertThrows(IllegalStateException.class, () -> DropManager.buildTables(drops));
    }
}
