package dev.midnightcoder.shared.item;

import java.util.List;

/**
 * What every new character starts with in their backpack.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class StarterPack {

    /** An item and how many of it. */
    public record Entry(int itemId, int amount) {
    }

    public static final List<Entry> ITEMS = List.of(
        new Entry(ItemId.COINS, 25),
        new Entry(ItemId.HEALTH_POTION, 1),
        new Entry(ItemId.STONE_HATCHET, 1),
        new Entry(ItemId.STONE_PICKAXE, 1),
        new Entry(ItemId.BRONZE_SWORD, 1),
        new Entry(ItemId.WOODEN_STAFF, 1),
        new Entry(ItemId.FISHING_ROD, 1),
        new Entry(ItemId.TINDERBOX, 1),
        new Entry(ItemId.HAMMER, 1),
        new Entry(ItemId.KNIFE, 1),
        new Entry(ItemId.NEEDLE, 1),
        new Entry(ItemId.SHORTBOW, 1),
        new Entry(ItemId.BRONZE_ARROW, 50),
        new Entry(ItemId.AIR_RUNE, 100),
        new Entry(ItemId.WATER_RUNE, 50),
        new Entry(ItemId.EARTH_RUNE, 50),
        new Entry(ItemId.FIRE_RUNE, 50)
    );

    private StarterPack() {
    }
}
