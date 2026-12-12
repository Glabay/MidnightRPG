package dev.midnightcoder.rpg.net;

import dev.midnightcoder.cache.CacheReader;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * The player's backpack, equipment and bank, as {@link ItemSync} reads and replaces them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class PlayerContainers implements ItemSync.Containers {
    private static final Logger log = LoggerFactory.getLogger(PlayerContainers.class);
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = EquipmentSlot.values();

    private final Player player;
    private final CacheReader cache;

    public PlayerContainers(Player player, CacheReader cache) {
        this.player = player;
        this.cache = cache;
    }

    @Override
    public List<SlotContents> contents(ContainerKind kind) {
        return switch (kind) {
            case BACKPACK -> slots(player.getBackpack().getCapacity(), player.getBackpack()::getItemFromSlot);
            case EQUIPMENT -> slots(EQUIPMENT_SLOTS.length, slot -> player.getEquipment().getEquippedItem(EQUIPMENT_SLOTS[slot]));
            case BANK -> slots(player.getBank().size(), player.getBank()::getItem);
            case SHOP -> List.of();
        };
    }

    @Override
    public void replace(ContainerKind kind, List<SlotContents> slots) {
        switch (kind) {
            case BACKPACK -> {
                var backpack = player.getBackpack();
                for (var slot = 0; slot < backpack.getCapacity(); slot++) {
                    backpack.setSlot(slot, slot < slots.size() ? item(slots.get(slot)).orElse(null) : null);
                }
            }
            case EQUIPMENT -> {
                var equipment = player.getEquipment();
                for (var slot = 0; slot < EQUIPMENT_SLOTS.length; slot++) {
                    var item = slot < slots.size() ? item(slots.get(slot)) : Optional.<Item>empty();
                    var equipmentSlot = EQUIPMENT_SLOTS[slot];
                    item.ifPresentOrElse(worn -> equipment.equipItem(equipmentSlot, worn), () -> equipment.unequip(equipmentSlot));
                }
            }
            case BANK -> {
                var bank = player.getBank();
                bank.clear();
                slots.forEach(slot -> item(slot).ifPresent(item -> bank.add(item.getDefinition(), item.getQuantity())));
            }
            case SHOP -> { }
        }
    }

    private Optional<Item> item(SlotContents slot) {
        if (slot.isEmpty() || slot.amount() <= 0) {
            return Optional.empty();
        }
        var definition = cache.getItemDefinition(slot.itemId());
        if (definition.isEmpty()) {
            log.warn("The server sent item {}, which isn't in the cache", slot.itemId());
        }
        return definition.map(found -> new Item(found, slot.amount()));
    }

    private static List<SlotContents> slots(int size, IntFunction<Item> itemAt) {
        var slots = new ArrayList<SlotContents>(size);
        for (var slot = 0; slot < size; slot++) {
            var item = itemAt.apply(slot);
            slots.add(item == null ? SlotContents.empty(slot) : new SlotContents(slot, item.getId(), item.getQuantity()));
        }
        return slots;
    }
}
