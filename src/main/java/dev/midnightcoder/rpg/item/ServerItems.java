package dev.midnightcoder.rpg.item;

import dev.midnightcoder.shared.item.EquipmentSlot;

/**
 * Where the player's item requests go when the server owns their items: the game asks, and shows what the server
 * says came of it, instead of doing it itself.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public interface ServerItems {

    void drop(int slot, int itemId);

    void take(int groundItemUid);

    void equip(int slot, int itemId);

    void unequip(EquipmentSlot slot);
}
