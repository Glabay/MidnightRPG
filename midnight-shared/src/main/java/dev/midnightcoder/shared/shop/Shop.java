package dev.midnightcoder.shared.shop;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.ShopDefinition;
import dev.midnightcoder.shared.inventory.Inventory;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.item.ItemId;
import dev.midnightcoder.shared.net.ServerPacket;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * A shop's current stock and its trades with the player. Shops sell at an item's value and buy at
 * {@link #SELL_PERCENT}% of it. Over time stock drifts back to the amounts in the shop's definition.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class Shop {
    public static final int CAPACITY = 40;
    static final int SELL_PERCENT = 40;

    /** One line of the shop's stock. {@code baseAmount} is 0 for something a player sold to a general store. */
    public static final class StockItem {
        private final ItemDefinition definition;
        private final int baseAmount;
        private int amount;

        StockItem(ItemDefinition definition, int baseAmount, int amount) {
            this.definition = definition;
            this.baseAmount = baseAmount;
            this.amount = amount;
        }

        public ItemDefinition getDefinition() {
            return definition;
        }

        public int getAmount() {
            return amount;
        }

        public int getBaseAmount() {
            return baseAmount;
        }
    }

    /**
     * @param amount how many changed hands
     * @param problem why fewer than asked for changed hands, if that is worth telling the player
     */
    public record Trade(int amount, Optional<String> problem) {
        static Trade refused(String problem) {
            return new Trade(0, Optional.of(problem));
        }
    }

    private final ShopDefinition definition;
    private final ItemDefinition coins;
    private final IntFunction<ItemDefinition> items;
    private final List<StockItem> stock = new ArrayList<>();

    public Shop(ShopDefinition definition, IntFunction<ItemDefinition> items) {
        this.definition = definition;
        this.coins = items.apply(ItemId.COINS);
        this.items = items;
        for (var entry : definition.parseStock()) {
            stock.add(new StockItem(items.apply(entry.itemId()), entry.amount(), entry.amount()));
        }
    }

    public ShopDefinition getDefinition() {
        return definition;
    }

    public List<StockItem> getStock() {
        return Collections.unmodifiableList(stock);
    }

    /** Puts the stock the server has in place of this one's; lines of items it can't find are left out. */
    public void replaceStock(List<ServerPacket.StockLine> lines) {
        stock.clear();
        for (var line : lines) {
            var definition = items.apply(line.itemId());
            if (definition != null) {
                stock.add(new StockItem(definition, line.baseAmount(), line.amount()));
            }
        }
    }

    public static int buyPrice(ItemDefinition item) {
        return Math.max(1, item.getValue());
    }

    public static int sellPrice(ItemDefinition item) {
        return item.getValue() * SELL_PERCENT / 100;
    }

    /**
     * @return whether the shop will take this item off the player
     */
    public boolean buys(ItemDefinition item) {
        if (item.getId() == ItemId.COINS || !item.isTradeable()) {
            return false;
        }
        return definition.isGeneralStore() || stock.stream().anyMatch(line -> line.baseAmount > 0 && line.definition.getId() == item.getId());
    }

    /**
     * Sells the player up to {@code requested} of the item in a stock slot, as many as the stock, their coins and
     * their backpack space allow.
     */
    public Trade sellToPlayer(int slot, int requested, Inventory backpack) {
        if (slot < 0 || slot >= stock.size()) {
            return new Trade(0, Optional.empty());
        }
        var line = stock.get(slot);
        var price = buyPrice(line.definition);
        var affordable = backpack.count(ItemId.COINS) / price;
        var space = backpack.roomFor(line.definition);
        var inStock = line.amount;
        var amount = Math.min(Math.min(requested, inStock), Math.min(affordable, space));
        if (amount > 0) {
            backpack.remove(ItemId.COINS, amount * price);
            backpack.add(new Item(line.definition, amount));
            line.amount -= amount;
        }
        if (amount >= requested) {
            return new Trade(amount, Optional.empty());
        }
        if (amount == inStock) {
            return new Trade(amount, Optional.of("The shop has run out of stock."));
        }
        if (amount == affordable) {
            return new Trade(amount, Optional.of("You don't have enough coins."));
        }
        return new Trade(amount, Optional.of("You don't have enough inventory space."));
    }

    /**
     * Buys up to {@code requested} of an item from the player's backpack and pays them in coins.
     */
    public Trade buyFromPlayer(ItemDefinition item, int requested, Inventory backpack) {
        if (!buys(item)) {
            return Trade.refused("The shop won't buy that.");
        }
        var line = findLine(item.getId());
        if (line.isEmpty() && stock.size() >= CAPACITY) {
            return Trade.refused("The shop is too full to buy that.");
        }
        var price = sellPrice(item);
        var amount = Math.min(requested, backpack.count(item.getId()));
        if (price > 0) {
            amount = (int) Math.min(amount, (long) roomForCoinsAfterSelling(item, amount, backpack) / price);
        }
        if (amount <= 0) {
            return Trade.refused("You don't have enough inventory space for the coins.");
        }
        backpack.remove(item.getId(), amount);
        if (price > 0) {
            backpack.add(new Item(coins, amount * price));
        }
        var sold = amount;
        line.ifPresentOrElse(existing -> existing.amount += sold, () -> stock.add(new StockItem(item, 0, sold)));
        return new Trade(amount, Optional.empty());
    }

    /**
     * Selling something that takes a slot of its own, or a whole stack, frees a slot the coins can go in.
     */
    private int roomForCoinsAfterSelling(ItemDefinition item, int amount, Inventory backpack) {
        var room = backpack.roomFor(coins);
        if (room > 0) {
            return room;
        }
        var freesSlot = !item.isStackable() || amount >= backpack.count(item.getId());
        return freesSlot ? Integer.MAX_VALUE : 0;
    }

    /**
     * Moves each stock line one step back toward its usual amount, and drops things sold to a general store once
     * they've run out.
     */
    public void restock() {
        for (var line : stock) {
            if (line.amount < line.baseAmount) {
                line.amount++;
            }
            else if (line.amount > line.baseAmount) {
                line.amount--;
            }
        }
        stock.removeIf(line -> line.baseAmount == 0 && line.amount == 0);
    }

    private Optional<StockItem> findLine(int itemId) {
        return stock.stream().filter(line -> line.definition.getId() == itemId).findFirst();
    }
}
