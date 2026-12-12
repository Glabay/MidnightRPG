package dev.midnightcoder.server.item;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.item.StarterPack;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
class PlayerItemsTest {
    private static final int LOGS = 10;
    private static final int SWORD = 15;
    private static final int UNKNOWN = 999;

    private final ItemDefinitions definitions = new ItemDefinitions(List.of(item(LOGS, false), item(SWORD, false),
        item(ItemId.COINS, true)));

    @Test
    @DisplayName("a new character gets the starter pack's items that the cache has")
    void starter() {
        var items = PlayerItems.starter(definitions);
        assertEquals(25, items.backpack().count(ItemId.COINS));
        var known = StarterPack.ITEMS.stream().filter(entry -> definitions.definition(entry.itemId()).isPresent()).count();
        assertEquals(known, items.stored().size());
    }

    @Test
    @DisplayName("stored items come back in their slots, and store the same again")
    void roundTrip() {
        var stored = List.of(
            new StoredItem(ContainerKind.BACKPACK, 4, LOGS, 1),
            new StoredItem(ContainerKind.BACKPACK, 0, ItemId.COINS, 500),
            new StoredItem(ContainerKind.EQUIPMENT, EquipmentSlot.WEAPON.ordinal(), SWORD, 1),
            new StoredItem(ContainerKind.BANK, 0, LOGS, 40),
            new StoredItem(ContainerKind.BANK, 1, SWORD, 2));
        var items = PlayerItems.restore(definitions, stored);
        assertEquals(new SlotContents(4, LOGS, 1), items.contents(ContainerKind.BACKPACK).get(4));
        assertEquals(SWORD, items.equipment().getEquippedItem(EquipmentSlot.WEAPON).getId());
        assertEquals(40, items.bank().count(LOGS));
        assertEquals(Set.copyOf(stored), Set.copyOf(items.stored()));
    }

    @Test
    @DisplayName("items the cache no longer has, and slots that don't exist or are taken, are left out")
    void leftOut() {
        var items = PlayerItems.restore(definitions, List.of(
            new StoredItem(ContainerKind.BACKPACK, 0, UNKNOWN, 1),
            new StoredItem(ContainerKind.BACKPACK, 20, LOGS, 1),
            new StoredItem(ContainerKind.BACKPACK, 1, LOGS, 1),
            new StoredItem(ContainerKind.BACKPACK, 1, SWORD, 1),
            new StoredItem(ContainerKind.EQUIPMENT, 99, SWORD, 1),
            new StoredItem(ContainerKind.SHOP, 0, LOGS, 1)));
        assertEquals(List.of(new StoredItem(ContainerKind.BACKPACK, 1, LOGS, 1)), items.stored());
        assertTrue(items.contents(ContainerKind.SHOP).isEmpty());
    }

    private static ItemDefinition item(int id, boolean stackable) {
        var definition = new ItemDefinition(id);
        definition.setStackable(stackable);
        return definition;
    }
}
