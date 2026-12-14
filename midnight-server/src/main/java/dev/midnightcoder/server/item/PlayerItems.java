package dev.midnightcoder.server.item;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.inventory.container.Bank;
import dev.midnightcoder.shared.inventory.container.Equipment;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.StarterPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntFunction;

/**
 * What a logged-in player carries, wears and banks. The server's copy is the one that counts. Used only on the game
 * thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class PlayerItems {
    private static final Logger log = LoggerFactory.getLogger(PlayerItems.class);
    private static final EquipmentSlot[] EQUIPMENT_SLOTS = EquipmentSlot.values();

    private final Backpack backpack = new Backpack();
    private final Equipment equipment = new Equipment();
    private final Bank bank = new Bank();

    /** @return a new character's items: the starter pack, as far as the cache has its items */
    public static PlayerItems starter(ItemDefinitions definitions) {
        var items = new PlayerItems();
        for (var entry : StarterPack.ITEMS) {
            definitions.stack(entry.itemId(), entry.amount())
                .ifPresentOrElse(items.backpack::add, () -> log.warn("The starter pack's item {} isn't in the cache", entry.itemId()));
        }
        return items;
    }

    /** @return the items as they were stored; any the cache no longer has, or that don't fit, are left out */
    public static PlayerItems restore(ItemDefinitions definitions, List<StoredItem> stored) {
        var items = new PlayerItems();
        stored.stream()
            .sorted(Comparator.comparingInt(StoredItem::slot))
            .forEach(row -> definitions.stack(row.itemId(), row.amount())
                .ifPresentOrElse(
                    item -> items.put(row, item),
                    () -> log.warn("Dropped stored item {} x{}: not in the cache", row.itemId(), row.amount())
                ));
        return items;
    }

    private void put(StoredItem row, Item item) {
        if (! place(row.container(), row.slot(), item)) {
            log.warn("Dropped stored item {} x{}: no room for it in {} slot {}", row.itemId(), row.amount(), row.container(), row.slot());
        }
    }

    private boolean place(ContainerKind container, int slot, Item item) {
        return switch (container) {
            case BACKPACK -> {
                if (slot < 0 || slot >= backpack.getCapacity() || backpack.getItemFromSlot(slot) != null) {
                    yield false;
                }
                backpack.setSlot(slot, item);
                yield true;
            }
            case EQUIPMENT -> {
                if (slot < 0 || slot >= EQUIPMENT_SLOTS.length || equipment.getEquippedItem(EQUIPMENT_SLOTS[slot]) != null) {
                    yield false;
                }
                equipment.equipItem(EQUIPMENT_SLOTS[slot], item);
                yield true;
            }
            case BANK -> bank.add(item.getDefinition(), item.getQuantity());
            case SHOP -> false;
        };
    }

    /** @return every stack, as the accounts database keeps them */
    public List<StoredItem> stored() {
        var rows = new ArrayList<StoredItem>();
        for (var kind : List.of(ContainerKind.BACKPACK, ContainerKind.EQUIPMENT, ContainerKind.BANK)) {
            contents(kind).stream()
                .filter(contents -> ! contents.isEmpty())
                .forEach(contents -> rows.add(new StoredItem(kind, contents.slot(), contents.itemId(), contents.amount())));
        }
        return rows;
    }

    /** @return every slot of the container, empty ones included; a shop isn't the player's, so it has none */
    public List<SlotContents> contents(ContainerKind kind) {
        return switch (kind) {
            case BACKPACK -> slots(backpack.getItems().length, slot -> backpack.getItems()[slot]);
            case EQUIPMENT -> slots(EQUIPMENT_SLOTS.length, slot -> equipment.getEquippedItem(EQUIPMENT_SLOTS[slot]));
            case BANK -> slots(bank.size(), bank::getItem);
            case SHOP -> List.of();
        };
    }

    private static List<SlotContents> slots(int size, IntFunction<Item> itemAt) {
        var slots = new ArrayList<SlotContents>(size);
        for (var slot = 0; slot < size; slot++) {
            var item = itemAt.apply(slot);
            slots.add(item == null
                          ? SlotContents.empty(slot)
                          : new SlotContents(slot, item.getId(), item.getQuantity()));
        }
        return slots;
    }

    public Backpack backpack() {
        return backpack;
    }

    public Equipment equipment() {
        return equipment;
    }

    public Bank bank() {
        return bank;
    }
}
