package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.rpg.client.ClientEvent;
import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.inventory.SlotContents;
import dev.midnightcoder.rpg.content.shop.Shop;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Keeps a player's screen up to date with their backpack, equipment and bank. Rules change items in place in many
 * ways, so rather than catching every change this compares each container with what the screen was last told and
 * sends only the slots that differ. The first sync sends everything.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ContainerSync {
    private final Map<ContainerKind, SlotContents[]> sent = new EnumMap<>(ContainerKind.class);

    public void sync(Player player) {
        send(player, ContainerKind.BACKPACK, contents(player.getBackpack().getItems()));
        var equipment = player.getEquipment();
        send(player, ContainerKind.EQUIPMENT, contents(slot -> equipment.getEquippedItem(EquipmentSlot.values()[slot]),
            EquipmentSlot.values().length));
        var bank = player.getBank();
        send(player, ContainerKind.BANK, contents(bank::getItem, bank.size()));
        var stock = player.getInterfaces().getOpenShop().map(Shop::getStock).orElse(List.of());
        send(player, ContainerKind.SHOP, contents(slot -> Item.of(stock.get(slot).getDefinition().getId(), stock.get(slot).getAmount()),
            stock.size()));
    }

    /** Forgets what was sent, so the next sync sends every container whole, as for a newly attached screen. */
    public void reset() {
        sent.clear();
    }

    private void send(Player player, ContainerKind kind, SlotContents[] now) {
        var before = sent.get(kind);
        if (before != null && Arrays.equals(before, now)) {
            return;
        }
        var changed = new ArrayList<SlotContents>();
        for (var slot = 0; slot < now.length; slot++) {
            if (before == null || slot >= before.length || !before[slot].equals(now[slot])) {
                changed.add(now[slot]);
            }
        }
        sent.put(kind, now);
        player.getInterfaces().send(new ClientEvent.ContainerChanged(kind, now.length, List.copyOf(changed)));
    }

    private static SlotContents[] contents(Item[] items) {
        return contents(slot -> items[slot], items.length);
    }

    private static SlotContents[] contents(Function<Integer, Item> itemAt, int size) {
        var contents = new SlotContents[size];
        for (var slot = 0; slot < size; slot++) {
            var item = itemAt.apply(slot);
            contents[slot] = item == null ? SlotContents.empty(slot) : new SlotContents(slot, item.getId(), item.getQuantity());
        }
        return contents;
    }
}
