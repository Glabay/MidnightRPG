package dev.midnightcoder.rpg.client;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.combat.CombatBonuses;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * The screen's copy of the player's backpack, equipment and bank, kept from the changes the game sends. The screens
 * draw from this, never from the player itself, so they work the same when the game runs on a server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ClientContainers {
    private final Map<ContainerKind, List<Item>> containers = new EnumMap<>(ContainerKind.class);

    public void apply(ClientEvent.ContainerChanged change) {
        var items = containers.computeIfAbsent(change.container(), _ -> new ArrayList<>());
        while (items.size() < change.size()) {
            items.add(null);
        }
        while (items.size() > change.size()) {
            items.removeLast();
        }
        for (var slot : change.slots()) {
            items.set(slot.slot(), slot.isEmpty() ? null : Item.of(slot.itemId(), slot.amount()));
        }
    }

    /**
     * @return the item in the slot, or {@code null} when it is empty or out of range
     */
    public Item get(ContainerKind kind, int slot) {
        var items = containers.getOrDefault(kind, List.of());
        return slot >= 0 && slot < items.size() ? items.get(slot) : null;
    }

    public Item getEquipped(EquipmentSlot slot) {
        return get(ContainerKind.EQUIPMENT, slot.ordinal());
    }

    /**
     * @return how many slots the container has; for the bank, how many stacks are in it
     */
    public int size(ContainerKind kind) {
        return containers.getOrDefault(kind, List.of()).size();
    }

    /**
     * @return how many of the item the container holds, across all its stacks
     */
    public int count(ContainerKind kind, int itemId) {
        return containers.getOrDefault(kind, List.of()).stream()
            .filter(item -> item != null && item.getId() == itemId)
            .mapToInt(Item::getQuantity)
            .sum();
    }

    public CombatBonuses equipmentBonuses() {
        return Arrays.stream(EquipmentSlot.values())
            .map(this::getEquipped)
            .filter(Objects::nonNull)
            .map(item -> CombatBonuses.of(item.getDefinition()))
            .reduce(CombatBonuses.NONE, CombatBonuses::plus);
    }
}
