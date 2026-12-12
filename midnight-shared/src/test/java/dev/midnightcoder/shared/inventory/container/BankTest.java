package dev.midnightcoder.shared.inventory.container;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for storing items in the {@link Bank}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Bank Tests")
class BankTest {
    private static final ItemDefinition LOGS = definition(10, false);
    private static final ItemDefinition FEATHER = definition(41, true);

    private static ItemDefinition definition(int id, boolean stackable) {
        var definition = new ItemDefinition(id);
        definition.setStackable(stackable);
        return definition;
    }

    private static Backpack backpackWith(ItemDefinition definition, int count) {
        var backpack = new Backpack();
        backpack.add(new Item(definition, count));
        return backpack;
    }

    @Test
    @DisplayName("removes no more than it holds, and closes up a stack that runs out")
    void removes() {
        var bank = new Bank();
        bank.add(LOGS, 5);
        bank.add(FEATHER, 3);
        assertFalse(bank.remove(10, 6));
        assertFalse(bank.remove(99, 1));
        assertTrue(bank.remove(10, 2));
        assertEquals(3, bank.count(10));
        assertTrue(bank.remove(10, 3));
        assertEquals(1, bank.size());
        assertEquals(41, bank.getItem(0).getId());
    }

    @Test
    @DisplayName("items that take a backpack slot each share one stack in the bank")
    void stacksEverything() {
        var bank = new Bank();
        var backpack = backpackWith(LOGS, 5);
        assertEquals(5, bank.depositFrom(backpack, LOGS, Integer.MAX_VALUE));
        assertEquals(1, bank.size());
        assertEquals(5, bank.count(10));
        assertEquals(0, backpack.count(10));
    }

    @Test
    @DisplayName("deposits no more than asked for or carried")
    void depositsRequestedAmount() {
        var bank = new Bank();
        var backpack = backpackWith(LOGS, 5);
        assertEquals(3, bank.depositFrom(backpack, LOGS, 3));
        assertEquals(2, bank.depositFrom(backpack, LOGS, 10));
        assertEquals(0, bank.depositFrom(backpack, LOGS, 1));
    }

    @Test
    @DisplayName("a full bank takes more of an item it holds but no new items")
    void capacity() {
        var bank = new Bank();
        for (var id = 1000; id < 1000 + Bank.CAPACITY; id++) {
            assertTrue(bank.add(definition(id, false), 1));
        }
        assertFalse(bank.add(LOGS, 1));
        assertEquals(0, bank.depositFrom(backpackWith(LOGS, 1), LOGS, 1));
        assertTrue(bank.add(definition(1000, false), 4));
        assertEquals(5, bank.count(1000));
    }

    @Test
    @DisplayName("withdrawing unstackable items is limited by free backpack slots")
    void withdrawLimitedBySpace() {
        var bank = new Bank();
        bank.add(LOGS, 50);
        var backpack = new Backpack();
        var free = backpack.getFreeSlots();
        assertEquals(free, bank.withdrawTo(backpack, 0, Integer.MAX_VALUE));
        assertEquals(50 - free, bank.count(10));
        assertEquals(0, bank.withdrawTo(backpack, 0, 1));
    }

    @Test
    @DisplayName("withdrawing stackable items fills one backpack slot")
    void withdrawStackable() {
        var bank = new Bank();
        bank.add(FEATHER, 500);
        var backpack = new Backpack();
        assertEquals(200, bank.withdrawTo(backpack, 0, 200));
        assertEquals(1, backpack.getCapacity() - backpack.getFreeSlots());
        assertEquals(300, bank.count(41));
    }

    @Test
    @DisplayName("emptying a stack closes up its slot")
    void emptySlotCloses() {
        var bank = new Bank();
        bank.add(LOGS, 1);
        bank.add(FEATHER, 10);
        bank.withdrawTo(new Backpack(), 0, 1);
        assertEquals(1, bank.size());
        assertEquals(41, bank.getItem(0).getId());
        assertNull(bank.getItem(1));
    }
}
