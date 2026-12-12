package dev.midnightcoder.rpg.content.shop;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.shop.Shop;
import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.rpg.util.GameTick;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * Every shop in the world, keyed by its shopkeeper. Stock is kept for the whole session, so a shop the player
 * leaves still remembers what they sold it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class ShopManager {
    private static final int RESTOCK_UPDATES = GameTick.toUpdates(10);

    private final Map<Integer, Shop> shopsByNpc = new HashMap<>();
    private int restockTimer = RESTOCK_UPDATES;

    public ShopManager(List<ShopDefinition> definitions, IntFunction<ItemDefinition> items) {
        for (var definition : definitions) {
            var previous = shopsByNpc.put(definition.getNpcId(), new Shop(definition, items));
            if (previous != null) {
                throw new IllegalStateException("NPC %d runs both shop %d and shop %d"
                    .formatted(definition.getNpcId(), previous.getDefinition().getId(), definition.getId()));
            }
        }
    }

    public Optional<Shop> forNpc(int npcId) {
        return Optional.ofNullable(shopsByNpc.get(npcId));
    }

    /** Called once per update; restocks every shop now and then. */
    public void update() {
        if (--restockTimer > 0) {
            return;
        }
        restockTimer = RESTOCK_UPDATES;
        shopsByNpc.values().forEach(Shop::restock);
    }
}
