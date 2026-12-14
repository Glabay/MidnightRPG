package dev.midnightcoder.server.item;

import dev.midnightcoder.shared.inventory.ContainerKind;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemAmount;
import dev.midnightcoder.shared.net.ClientPacket;

import java.util.Arrays;

/**
 * Applies what the game says its own rules took from a container and put in it, while those rules still run on the
 * client. A claim is taken only if everything it says was taken is there and everything it gives fits; it can't
 * check that the game was right to do it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class ItemClaims {

    private ItemClaims() {
    }

    /**
     * Takes, then gives, as the claim says. A claim that fails part way leaves the items changed: the caller keeps
     * a copy to put back.
     *
     * @return whether the whole claim was applied
     */
    static boolean apply(PlayerItems items, ItemDefinitions definitions, ClientPacket.ItemsChanged claim) {
        if (claim.container() == ContainerKind.SHOP || ! positive(claim)) {
            return false;
        }
        for (var removed : claim.removed()) {
            if (! take(items, claim.container(), removed)) {
                return false;
            }
        }
        for (var added : claim.added()) {
            var stack = definitions.stack(added.itemId(), added.amount());
            if (stack.isEmpty() || ! give(items, claim.container(), stack.get())) {
                return false;
            }
        }
        return true;
    }

    private static boolean positive(ClientPacket.ItemsChanged claim) {
        return claim.removed()
                   .stream()
                   .allMatch(amount -> amount.amount() > 0) && claim.added()
                   .stream()
                   .allMatch(amount -> amount.amount() > 0);
    }

    private static boolean take(PlayerItems items, ContainerKind container, ItemAmount amount) {
        return switch (container) {
            case BACKPACK -> items.backpack()
                .remove(amount.itemId(), amount.amount());
            case BANK -> items.bank()
                .remove(amount.itemId(), amount.amount());
            case EQUIPMENT -> Arrays.stream(EquipmentSlot.values())
                .filter(slot -> worn(items, slot, amount.itemId()))
                .findFirst()
                .map(slot -> items.equipment()
                    .consume(slot, amount.amount()))
                .orElse(false);
            case SHOP -> false;
        };
    }

    private static boolean give(PlayerItems items, ContainerKind container, Item item) {
        return switch (container) {
            case BACKPACK -> items.backpack()
                                 .roomFor(item.getDefinition()) >= item.getQuantity() && items.backpack()
                                 .add(item);
            case BANK -> items.bank()
                             .roomFor(item.getId()) >= item.getQuantity() && items.bank()
                             .add(item.getDefinition(), item.getQuantity());
            // Only more of a stack already worn, such as arrows picked back up into the quiver.
            case EQUIPMENT -> Arrays.stream(EquipmentSlot.values())
                .map(slot -> items.equipment()
                    .getEquippedItem(slot))
                .filter(worn -> worn != null && worn.getId() == item.getId() && worn.isStackable() &&
                                Integer.MAX_VALUE - worn.getQuantity() >= item.getQuantity())
                .findFirst()
                .map(worn -> worn.add(item.getQuantity()) == 0)
                .orElse(false);
            case SHOP -> false;
        };
    }

    private static boolean worn(PlayerItems items, EquipmentSlot slot, int itemId) {
        var item = items.equipment()
            .getEquippedItem(slot);
        return item != null && item.getId() == itemId;
    }
}
