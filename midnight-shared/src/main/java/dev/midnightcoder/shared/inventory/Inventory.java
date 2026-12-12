package dev.midnightcoder.shared.inventory;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.item.Item;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public abstract class Inventory {
    private final Item[] items;
    private final int capacity;

    public Inventory(int capacity) {
        this.capacity = capacity;
        this.items = new Item[capacity];
    }

    /**
     * Adds the item, merging stackable items into an existing stack and splitting
     * non-stackable quantities into one slot each. Nothing is added unless all of it fits.
     *
     * @return whether the item was added
     */
    public boolean add(Item item) {
        if (!hasRoomFor(item)) {
            return false;
        }
        if (item.isStackable()) {
            var existing = findSlot(item.getId());
            if (existing >= 0) {
                items[existing].add(item.getQuantity());
                return true;
            }
            items[getFirstAvailableSlot()] = item;
            return true;
        }
        items[getFirstAvailableSlot()] = new Item(item.getDefinition(), 1);
        for (var extra = 1; extra < item.getQuantity(); extra++) {
            items[getFirstAvailableSlot()] = new Item(item.getDefinition(), 1);
        }
        return true;
    }

    public boolean hasRoomFor(Item item) {
        if (item.isStackable()) {
            return findSlot(item.getId()) >= 0 || getFreeSlots() > 0;
        }
        return getFreeSlots() >= item.getQuantity();
    }

    /**
     * @return how many of the item fit in the backpack: free slots for items that don't stack, otherwise as many as
     * the existing stack, or a free slot, can still take
     */
    public int roomFor(ItemDefinition definition) {
        if (!definition.isStackable()) {
            return getFreeSlots();
        }
        var existing = findSlot(definition.getId());
        if (existing >= 0) {
            return Integer.MAX_VALUE - items[existing].getQuantity();
        }
        return getFreeSlots() > 0 ? Integer.MAX_VALUE : 0;
    }

    public int count(int itemId) {
        var total = 0;
        for (var item : items) {
            if (item != null && item.getId() == itemId) {
                total += item.getQuantity();
            }
        }
        return total;
    }

    public boolean contains(int itemId, int amount) {
        return count(itemId) >= amount;
    }

    /**
     * Removes the amount across as many slots as needed. Nothing is removed unless the full amount is present.
     *
     * @return whether the amount was removed
     */
    public boolean remove(int itemId, int amount) {
        if (!contains(itemId, amount)) {
            return false;
        }
        var remaining = amount;
        for (var slot = 0; slot < capacity && remaining > 0; slot++) {
            var item = items[slot];
            if (item == null || item.getId() != itemId) {
                continue;
            }
            var taken = Math.min(remaining, item.getQuantity());
            remaining -= taken;
            if (item.decrease(taken) <= 0) {
                items[slot] = null;
            }
        }
        return true;
    }

    public Item removeFromSlot(int slot) {
        var item = getItemFromSlot(slot);
        items[slot] = null;
        return item;
    }

    public void setSlot(int slot, Item item) {
        getItemFromSlot(slot);
        items[slot] = item;
    }

    public Item getItemFromSlot(int slot) {
        if (slot < 0 || slot >= capacity)
            throw new IllegalArgumentException("Invalid slot index: " + slot);

        return items[slot];
    }

    public int findSlot(int itemId) {
        for (var slot = 0; slot < capacity; slot++) {
            if (items[slot] != null && items[slot].getId() == itemId) {
                return slot;
            }
        }
        return -1;
    }

    public int getFirstAvailableSlot() {
        for (var index = 0; index < capacity; index++) {
            if (items[index] == null) {
                return index;
            }
        }
        return -1;
    }

    public int getFreeSlots() {
        var free = 0;
        for (var item : items) {
            if (item == null) {
                free++;
            }
        }
        return free;
    }

    public int getCapacity() {
        return capacity;
    }

    /**
     * @return the live slot array; callers must not modify it, use the mutators instead
     */
    public Item[] getItems() {
        return items;
    }
}
