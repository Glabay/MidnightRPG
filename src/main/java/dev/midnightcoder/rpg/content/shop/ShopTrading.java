package dev.midnightcoder.rpg.content.shop;

import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.net.ClientPacket;
import dev.midnightcoder.shared.shop.Shop;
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

    public static boolean isTradeOption(String option) {
        var lower = option.toLowerCase(Locale.ROOT);
        return lower.equals("value") || lower.startsWith("buy-") || lower.startsWith("sell-");
    }

    /** An option on one of the stock slots of the shop the player has open; nothing happens if none is. */
    public void onStockOption(Player player, int slot, String option) {
        player.getInterfaces().getOpenShop().ifPresent(shop -> onStockOption(player, shop, slot, option));
    }

    /** An option on a backpack slot, selling to the shop the player has open; nothing happens if none is. */
    public void onBackpackOption(Player player, int slot, String option) {
        player.getInterfaces().getOpenShop().ifPresent(shop -> onBackpackOption(player, shop, slot, option));
    }

    /** An option on one of the shop's stock slots. */
    public void onStockOption(Player player, Shop shop, int slot, String option) {
        if (slot < 0 || slot >= shop.getStock().size()) {
            return;
        }
        var item = shop.getStock().get(slot).getDefinition();
        if (option.equalsIgnoreCase("Value")) {
            player.sendMessage("%s: currently costs %s.".formatted(item.getName(), coins(Shop.buyPrice(item))));
            return;
        }
        var itemId = item.getId();
        var server = player.serverWindows();
        if (server.isPresent()) {
            withAmount(player, option, amount -> server.get().shopTrade(ClientPacket.ShopMove.BUY, slot, itemId, amount));
            return;
        }
        withAmount(player, option, amount -> {
            var current = indexOf(shop, itemId);
            if (current >= 0) {
                shop.sellToPlayer(current, amount, player.getBackpack()).problem().ifPresent(player::sendMessage);
            }
        });
    }

    /** An option on a backpack slot while a shop is open. */
    public void onBackpackOption(Player player, Shop shop, int slot, String option) {
        var backpackItem = player.getBackpack().getItemFromSlot(slot);
        if (backpackItem == null) {
            return;
        }
        var item = backpackItem.getDefinition();
        if (option.equalsIgnoreCase("Value")) {
            player.sendMessage(shop.buys(item)
                ? "%s: the shop will buy it for %s.".formatted(item.getName(), coins(Shop.sellPrice(item)))
                : "The shop won't buy that.");
            return;
        }
        var server = player.serverWindows();
        if (server.isPresent()) {
            withAmount(player, option, amount -> server.get().shopTrade(ClientPacket.ShopMove.SELL, slot, item.getId(), amount));
            return;
        }
        withAmount(player, option, amount ->
            shop.buyFromPlayer(item, amount, player.getBackpack()).problem().ifPresent(player::sendMessage));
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

    private void withAmount(Player player, String option, IntConsumer trade) {
        AmountOption.parse(option).ifPresentOrElse(trade, () -> player.getInterfaces().requestAmount(trade));
    }
}
