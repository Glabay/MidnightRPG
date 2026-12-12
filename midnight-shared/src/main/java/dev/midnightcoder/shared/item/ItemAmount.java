package dev.midnightcoder.shared.item;

/**
 * How many of an item, without the item itself: what a drop rolls, or what the game took or gave.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ItemAmount(int itemId, int amount) {
}
