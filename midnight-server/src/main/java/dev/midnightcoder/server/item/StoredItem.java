package dev.midnightcoder.server.item;

import dev.midnightcoder.shared.inventory.ContainerKind;

/**
 * One stack in one of an account's containers, as the accounts database keeps it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record StoredItem(
    ContainerKind container,
    int slot,
    int itemId,
    int amount
) {}
