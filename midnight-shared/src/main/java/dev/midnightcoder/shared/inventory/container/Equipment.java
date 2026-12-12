package dev.midnightcoder.shared.inventory.container;

import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public class Equipment {
    private final Map<EquipmentSlot, Item> equippedItems = new EnumMap<>(EquipmentSlot.class);

    /**
     * Places the item in its slot, topping up the worn stack when it is more of the same stackable item.
     *
     * @return the item previously worn in that slot, if it was replaced
     * @throws IllegalArgumentException if the item cannot be equipped
     */
    public Optional<Item> equip(Item item) {
        var slot = item.getEquipmentSlot()
            .orElseThrow(() -> new IllegalArgumentException("Item is not equippable: " + item.getDefinition().getName()));
        var worn = equippedItems.get(slot);
        if (worn != null && worn.isStackable() && worn.getId() == item.getId()) {
            worn.add(item.getQuantity());
            return Optional.empty();
        }
        return Optional.ofNullable(equippedItems.put(slot, item));
    }

    public void equipItem(EquipmentSlot slot, Item item) {
        equippedItems.put(slot, item);
    }

    public Optional<Item> unequip(EquipmentSlot slot) {
        return Optional.ofNullable(equippedItems.remove(slot));
    }

    public Item getEquippedItem(EquipmentSlot slot) {
        return equippedItems.get(slot);
    }

    public Map<EquipmentSlot, Item> getEquippedItems() {
        return Map.copyOf(equippedItems);
    }

    /**
     * Uses up stacked items worn in a slot, such as arrows in the quiver.
     *
     * @return whether the full amount was available and consumed
     */
    public boolean consume(EquipmentSlot slot, int amount) {
        var item = equippedItems.get(slot);
        if (item == null || item.getQuantity() < amount) {
            return false;
        }
        if (item.decrease(amount) <= 0) {
            equippedItems.remove(slot);
        }
        return true;
    }

    public CombatBonuses getBonuses() {
        return equippedItems.values().stream()
            .map(item -> CombatBonuses.of(item.getDefinition()))
            .reduce(CombatBonuses.NONE, CombatBonuses::plus);
    }

    public int getFreeSlots() {
        return EquipmentSlot.values().length - equippedItems.size();
    }
}
