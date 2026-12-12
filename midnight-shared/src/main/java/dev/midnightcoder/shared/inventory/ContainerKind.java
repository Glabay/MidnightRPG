package dev.midnightcoder.shared.inventory;

/**
 * The item containers a player's screen shows. Equipment slots are numbered in {@code EquipmentSlot} order.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public enum ContainerKind {
    BACKPACK,
    EQUIPMENT,
    BANK,
    /** The stock of the shop the player has open, empty when none is. */
    SHOP
}
