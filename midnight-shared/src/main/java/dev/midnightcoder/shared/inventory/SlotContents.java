package dev.midnightcoder.shared.inventory;

/**
 * What one slot of a container holds.
 *
 * @param itemId {@link #EMPTY} for an empty slot
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record SlotContents(int slot, int itemId, int amount) {
    public static final int EMPTY = -1;

    public static SlotContents empty(int slot) {
        return new SlotContents(slot, EMPTY, 0);
    }

    public boolean isEmpty() {
        return itemId == EMPTY;
    }
}
