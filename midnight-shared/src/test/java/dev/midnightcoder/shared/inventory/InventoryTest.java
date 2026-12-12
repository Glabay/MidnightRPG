package dev.midnightcoder.shared.inventory;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the stacking and all-or-nothing rules of {@link Inventory}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Inventory Tests")
class InventoryTest {
    private static final int LOGS = 10;
    private static final int RUNES = 30;

    private Backpack backpack;

    private static Item logs(int quantity) {
        return new Item(new ItemDefinition(LOGS), quantity);
    }

    private static Item runes(int quantity) {
        var definition = new ItemDefinition(RUNES);
        definition.setStackable(true);
        return new Item(definition, quantity);
    }

    @BeforeEach
    void setUp() {
        backpack = new Backpack();
    }

    @Test
    @DisplayName("stackable items share one slot")
    void stackableItemsMerge() {
        assertTrue(backpack.add(runes(10)));
        assertTrue(backpack.add(runes(5)));
        assertEquals(15, backpack.count(RUNES));
        assertEquals(backpack.getCapacity() - 1, backpack.getFreeSlots());
    }

    @Test
    @DisplayName("non-stackable quantities take one slot each")
    void nonStackableItemsSplit() {
        assertTrue(backpack.add(logs(3)));
        assertEquals(3, backpack.count(LOGS));
        assertEquals(backpack.getCapacity() - 3, backpack.getFreeSlots());
    }

    @Test
    @DisplayName("adds nothing when not all of it fits")
    void addIsAllOrNothing() {
        assertTrue(backpack.add(logs(backpack.getCapacity() - 2)));
        assertFalse(backpack.add(logs(3)));
        assertEquals(backpack.getCapacity() - 2, backpack.count(LOGS));
    }

    @Test
    @DisplayName("a full backpack still accepts more of a stack it holds")
    void fullBackpackTopsUpStack() {
        backpack.add(runes(1));
        backpack.add(logs(backpack.getCapacity() - 1));
        assertTrue(backpack.add(runes(4)));
        assertFalse(backpack.hasRoomFor(logs(1)));
        assertEquals(5, backpack.count(RUNES));
    }

    @Test
    @DisplayName("removes across slots, or not at all")
    void removeIsAllOrNothing() {
        backpack.add(logs(3));
        assertFalse(backpack.remove(LOGS, 4));
        assertEquals(3, backpack.count(LOGS));
        assertTrue(backpack.remove(LOGS, 2));
        assertEquals(1, backpack.count(LOGS));
    }

    @Test
    @DisplayName("removing a whole stack frees its slot")
    void removingStackFreesSlot() {
        backpack.add(runes(5));
        assertTrue(backpack.remove(RUNES, 5));
        assertEquals(-1, backpack.findSlot(RUNES));
        assertEquals(backpack.getCapacity(), backpack.getFreeSlots());
    }

    @Test
    @DisplayName("rejects slot indexes outside the backpack")
    void rejectsInvalidSlot() {
        assertThrows(IllegalArgumentException.class, () -> backpack.getItemFromSlot(backpack.getCapacity()));
    }
}
