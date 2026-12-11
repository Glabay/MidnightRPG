package dev.midnightcoder.rpg.content.shop;

import dev.midnightcoder.rpg.scene.impl.GameScreen;
import dev.midnightcoder.rpg.util.AmountOption;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Carries out the options of the shop screen and of the backpack beside it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ShopTrading {
    public static final List<String> BUY_OPTIONS = List.of("Value", "Buy-1", "Buy-5", "Buy-10", "Buy-X");
    public static final List<String> SELL_OPTIONS = List.of("Value", "Sell-1", "Sell-5", "Sell-10", "Sell-X");

    private final GameScreen gameScreen;

    public ShopTrading(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    public static boolean isTradeOption(String option) {
        var lower = option.toLowerCase(Locale.ROOT);
        return lower.equals("value") || lower.startsWith("buy-") || lower.startsWith("sell-");
    }

    /** An option on one of the shop's stock slots. */
    public void onStockOption(Shop shop, int slot, String option) {
        if (slot < 0 || slot >= shop.getStock().size()) {
            return;
        }
        var item = shop.getStock().get(slot).getDefinition();
        if (option.equalsIgnoreCase("Value")) {
            tell("%s: currently costs %s.".formatted(item.getName(), coins(Shop.buyPrice(item))));
            return;
        }
        var itemId = item.getId();
        withAmount(option, amount -> {
            var current = indexOf(shop, itemId);
            if (current >= 0) {
                shop.sellToPlayer(current, amount, gameScreen.getPlayer().getBackpack()).problem().ifPresent(this::tell);
            }
        });
    }

    /** An option on a backpack slot while a shop is open. */
    public void onBackpackOption(Shop shop, int slot, String option) {
        var backpackItem = gameScreen.getPlayer().getBackpack().getItemFromSlot(slot);
        if (backpackItem == null) {
            return;
        }
        var item = backpackItem.getDefinition();
        if (option.equalsIgnoreCase("Value")) {
            tell(shop.buys(item)
                ? "%s: the shop will buy it for %s.".formatted(item.getName(), coins(Shop.sellPrice(item)))
                : "The shop won't buy that.");
            return;
        }
        withAmount(option, amount ->
            shop.buyFromPlayer(item, amount, gameScreen.getPlayer().getBackpack()).problem().ifPresent(this::tell));
    }

    private static int indexOf(Shop shop, int itemId) {
        var stock = shop.getStock();
        for (var i = 0; i < stock.size(); i++) {
            if (stock.get(i).getDefinition().getId() == itemId) {
                return i;
            }
        }
        return -1;
    }

    static String coins(int amount) {
        return amount == 1 ? "1 coin" : amount + " coins";
    }

    private void tell(String message) {
        gameScreen.getPlayer().sendMessage(message);
    }

    private void withAmount(String option, IntConsumer trade) {
        AmountOption.parse(option).ifPresentOrElse(trade, () -> gameScreen.getPlayer().getInterfaces().requestAmount(trade));
    }
}
