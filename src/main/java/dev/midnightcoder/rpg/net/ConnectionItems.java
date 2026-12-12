package dev.midnightcoder.rpg.net;

import dev.midnightcoder.rpg.item.ServerItems;
import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.function.Consumer;

/**
 * Sends the player's item requests to the server as packets.
 *
 * @param send sends an item request to the server
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ConnectionItems(Consumer<ClientPacket> send) implements ServerItems {

    @Override
    public void drop(int slot, int itemId) {
        send.accept(new ClientPacket.DropItem(slot, itemId));
    }

    @Override
    public void take(int groundItemUid) {
        send.accept(new ClientPacket.TakeGroundItem(groundItemUid));
    }

    @Override
    public void equip(int slot, int itemId) {
        send.accept(new ClientPacket.Equip(slot, itemId));
    }

    @Override
    public void unequip(EquipmentSlot slot) {
        send.accept(new ClientPacket.Unequip(slot));
    }

    @Override
    public void killed(int npcId, TilePoint tile) {
        send.accept(new ClientPacket.NpcKilled(npcId, tile));
    }
}
