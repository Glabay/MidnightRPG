package dev.midnightcoder.rpg.content.shop;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for shop prices, buying, selling and restocking.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("Shop")
class ShopTest {
    private static final ItemDefinition COINS = definition(ItemId.COINS, 1, true);
    private static final ItemDefinition SWORD = definition(54, 15, false);
    private static final ItemDefinition ARROW = definition(29, 1, true);
    private static final ItemDefinition LOGS = definition(10, 5, false);
    private static final Map<Integer, ItemDefinition> ITEMS = Map.of(
        ItemId.COINS, COINS, SWORD.getId(), SWORD, ARROW.getId(), ARROW, LOGS.getId(), LOGS);

    private static ItemDefinition definition(int id, int value, boolean stackable) {
        var definition = new ItemDefinition(id);
        definition.setName("Item " + id);
        definition.setValue(value);
        definition.setStackable(stackable);
        return definition;
    }

    private static Shop shop(boolean general, String stock) {
        var definition = new ShopDefinition(0);
        definition.setName("Test shop");
        definition.setGeneralStore(general);
        definition.setStock(stock);
        return new Shop(definition, ITEMS::get);
    }

    private static Backpack backpackWithCoins(int coins) {
        var backpack = new Backpack();
        if (coins > 0) {
            backpack.add(new Item(COINS, coins));
        }
        return backpack;
    }

    @Test
    @DisplayName("sells at the item's value and buys back at 40% of it, rounded down")
    void prices() {
        assertEquals(15, Shop.buyPrice(SWORD));
        assertEquals(6, Shop.sellPrice(SWORD));
        assertEquals(0, Shop.sellPrice(ARROW));
    }

    @Test
    @DisplayName("buying takes the coins, hands over the item and lowers the stock")
    void buy() {
        var shop = shop(false, "54:3");
        var backpack = backpackWithCoins(40);

        var trade = shop.sellToPlayer(0, 2, backpack);

        assertEquals(new Shop.Trade(2, Optional.empty()), trade);
        assertEquals(10, backpack.count(ItemId.COINS));
        assertEquals(2, backpack.count(SWORD.getId()));
        assertEquals(1, shop.getStock().getFirst().getAmount());
    }

    @Test
    @DisplayName("buying stops at what the player can afford, and says why")
    void buyLimitedByCoins() {
        var shop = shop(false, "54:5");
        var backpack = backpackWithCoins(31);

        var trade = shop.sellToPlayer(0, 5, backpack);

        assertEquals(2, trade.amount());
        assertEquals(Optional.of("You don't have enough coins."), trade.problem());
        assertEquals(1, backpack.count(ItemId.COINS));
    }

    @Test
    @DisplayName("buying stops when the shop runs out")
    void buyLimitedByStock() {
        var shop = shop(false, "29:10");
        var trade = shop.sellToPlayer(0, 50, backpackWithCoins(100));

        assertEquals(10, trade.amount());
        assertEquals(Optional.of("The shop has run out of stock."), trade.problem());
    }

    @Test
    @DisplayName("buying stops when the backpack is full")
    void buyLimitedBySpace() {
        var shop = shop(false, "54:30");
        var backpack = backpackWithCoins(1000);

        var trade = shop.sellToPlayer(0, 30, backpack);

        assertEquals(backpack.getCapacity() - 1, trade.amount());
        assertEquals(Optional.of("You don't have enough inventory space."), trade.problem());
    }

    @Test
    @DisplayName("a specialist shop only buys what it stocks")
    void specialistBuysOwnStock() {
        var shop = shop(false, "54:1");
        assertTrue(shop.buys(SWORD));
        assertFalse(shop.buys(LOGS));
        assertFalse(shop.buys(COINS));
    }

    @Test
    @DisplayName("a general store buys anything tradeable, but not coins")
    void generalStoreBuysAnything() {
        var untradeable = definition(70, 10, false);
        untradeable.setTradeable(false);
        var shop = shop(true, "");

        assertTrue(shop.buys(LOGS));
        assertFalse(shop.buys(untradeable));
        assertFalse(shop.buys(COINS));
    }

    @Test
    @DisplayName("selling pays the player and adds the item to the shop's stock")
    void sell() {
        var shop = shop(true, "");
        var backpack = backpackWithCoins(0);
        backpack.add(new Item(SWORD, 2));

        var trade = shop.buyFromPlayer(SWORD, 5, backpack);

        assertEquals(2, trade.amount());
        assertEquals(12, backpack.count(ItemId.COINS));
        assertEquals(0, backpack.count(SWORD.getId()));
        assertEquals(2, shop.getStock().getFirst().getAmount());
    }

    @Test
    @DisplayName("selling with a full backpack works when it frees the slot the coins need")
    void sellIntoFullBackpack() {
        var shop = shop(true, "");
        var backpack = new Backpack();
        backpack.add(new Item(SWORD, backpack.getCapacity()));

        var trade = shop.buyFromPlayer(SWORD, 1, backpack);

        assertEquals(1, trade.amount());
        assertEquals(6, backpack.count(ItemId.COINS));
    }

    @Test
    @DisplayName("a refused sale leaves the backpack alone")
    void refusedSale() {
        var shop = shop(false, "54:1");
        var backpack = backpackWithCoins(0);
        backpack.add(new Item(LOGS, 1));

        var trade = shop.buyFromPlayer(LOGS, 1, backpack);

        assertEquals(0, trade.amount());
        assertEquals(Optional.of("The shop won't buy that."), trade.problem());
        assertEquals(1, backpack.count(LOGS.getId()));
    }

    @Test
    @DisplayName("restocking drifts stock back to normal and clears out sold items that ran out")
    void restock() {
        var shop = shop(true, "54:2");
        shop.sellToPlayer(0, 2, backpackWithCoins(100));
        var seller = backpackWithCoins(0);
        seller.add(new Item(LOGS, 1));
        shop.buyFromPlayer(LOGS, 1, seller);

        shop.restock();

        assertEquals(1, shop.getStock().size());
        assertEquals(1, shop.getStock().getFirst().getAmount());
    }
}
