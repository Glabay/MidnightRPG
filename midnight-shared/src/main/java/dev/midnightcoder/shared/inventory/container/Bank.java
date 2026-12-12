package dev.midnightcoder.shared.inventory.container;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.inventory.Inventory;
import dev.midnightcoder.shared.item.Item;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * The player's bank: up to {@link #CAPACITY} different items, where every item stacks into a single slot,
 * even items that take one backpack slot each. Slots close up when a stack is emptied.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Bank {
    public static final int CAPACITY = 500;

    private final List<Item> items = new ArrayList<>();

    public List<Item> getItems() {
        return Collections.unmodifiableList(items);
    }

    /**
     * @return the stack in that slot, or {@code null} for an empty slot
     */
    public Item getItem(int slot) {
        return slot >= 0 && slot < items.size() ? items.get(slot) : null;
    }

    public int size() {
        return items.size();
    }

    public int count(int itemId) {
        var slot = findSlot(itemId);
        return slot < 0 ? 0 : items.get(slot).getQuantity();
    }

    /**
     * @return how many of the item the bank can still take: none when it is full and has no stack of it yet
     */
    public int roomFor(int itemId) {
        var slot = findSlot(itemId);
        if (slot >= 0) {
            return Integer.MAX_VALUE - items.get(slot).getQuantity();
        }
        return items.size() < CAPACITY ? Integer.MAX_VALUE : 0;
    }

    /**
     * Moves up to {@code requested} of an item from the backpack into the bank.
     *
     * @return how many were moved
     */
    public int depositFrom(Inventory backpack, ItemDefinition definition, int requested) {
        var amount = Math.min(Math.min(requested, backpack.count(definition.getId())), roomFor(definition.getId()));
        if (amount <= 0) {
            return 0;
        }
        backpack.remove(definition.getId(), amount);
        add(definition, amount);
        return amount;
    }

    /**
     * Moves up to {@code requested} of the item in a bank slot into the backpack. Items that don't stack in the
     * backpack are limited by its free slots.
     *
     * @return how many were moved
     */
    public int withdrawTo(Inventory backpack, int slot, int requested) {
        var stack = getItem(slot);
        if (stack == null) {
            return 0;
        }
        var amount = Math.min(Math.min(requested, stack.getQuantity()), backpack.roomFor(stack.getDefinition()));
        if (amount <= 0) {
            return 0;
        }
        backpack.add(new Item(stack.getDefinition(), amount));
        if (stack.decrease(amount) <= 0) {
            items.remove(slot);
        }
        return amount;
    }

    /**
     * Puts a stack straight into the bank, as when loading a save.
     *
     * @return false, leaving the bank unchanged, when there is no room for it
     */
    public boolean add(ItemDefinition definition, int amount) {
        if (amount <= 0 || roomFor(definition.getId()) < amount) {
            return false;
        }
        var slot = findSlot(definition.getId());
        if (slot >= 0) {
            items.get(slot).add(amount);
        }
        else {
            items.add(new Item(definition, amount));
        }
        return true;
    }

    /**
     * Takes some of a stack out of the bank, closing up its slot if none is left.
     *
     * @return false, leaving the bank unchanged, when it holds fewer than that
     */
    public boolean remove(int itemId, int amount) {
        var slot = findSlot(itemId);
        if (amount <= 0 || slot < 0 || items.get(slot).getQuantity() < amount) {
            return false;
        }
        if (items.get(slot).decrease(amount) <= 0) {
            items.remove(slot);
        }
        return true;
    }

    public void clear() {
        items.clear();
    }

    /**
     * @return the slot holding the item, or -1 when the bank has none
     */
    public int findSlot(int itemId) {
        for (var slot = 0; slot < items.size(); slot++) {
            if (items.get(slot).getId() == itemId) {
                return slot;
            }
        }
        return -1;
    }
}
