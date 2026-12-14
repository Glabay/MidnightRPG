package dev.midnightcoder.server.window;

import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.shop.Shop;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Every shop in the world, each with one stock that all players buy from and sell to. Used only on the game thread.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ServerShops {
    private static final Logger log = LoggerFactory.getLogger(ServerShops.class);
    /** About ten seconds, as often as the game restocked its own shops. */
    static final int RESTOCK_TICKS = 17;

    private final Map<Integer, Shop> byNpc = new HashMap<>();
    private int restockTimer = RESTOCK_TICKS;

    /** Shops whose items or coins aren't all in the cache are left out, with a warning. */
    public ServerShops(List<ShopDefinition> definitions, ItemDefinitions items) {
        for (var definition : definitions) {
            var missing = definition.parseStock()
                .stream()
                .map(ShopDefinition.StockEntry::itemId)
                .filter(itemId -> items.definition(itemId)
                    .isEmpty())
                .toList();
            if (missing.isEmpty() && items.definition(ItemId.COINS)
                .isPresent()) {
                byNpc.put(definition.getNpcId(), new Shop(
                              definition, itemId -> items.definition(itemId)
                              .orElseThrow()
                          )
                );
            }
            else {
                log.warn("Left out shop {}: items {} or coins aren't in the cache", definition.getId(), missing);
            }
        }
        log.info("Loaded {} shops", byNpc.size());
    }

    /** @return the shop the NPC runs, if it runs one */
    public Optional<Shop> forNpc(int npcId) {
        return Optional.ofNullable(byNpc.get(npcId));
    }

    /** Restocks every shop now and then. */
    public void tick() {
        if (-- restockTimer > 0) {
            return;
        }
        restockTimer = RESTOCK_TICKS;
        byNpc.values()
            .forEach(Shop::restock);
    }
}
