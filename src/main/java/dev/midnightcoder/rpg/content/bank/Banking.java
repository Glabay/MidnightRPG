package dev.midnightcoder.rpg.content.bank;

import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.util.AmountOption;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.net.ClientPacket;

import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/**
 * Carries out the Withdraw and Deposit options of the bank screen and the backpack beside it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Banking {
    public static final List<String> WITHDRAW_OPTIONS =
        List.of("Withdraw-1", "Withdraw-5", "Withdraw-10", "Withdraw-X", "Withdraw-All", "Examine");
    public static final List<String> DEPOSIT_OPTIONS =
        List.of("Deposit-1", "Deposit-5", "Deposit-10", "Deposit-X", "Deposit-All", "Examine");
    static final int ALL = AmountOption.ALL;

    public static boolean isTransferOption(String option) {
        var lower = option.toLowerCase(Locale.ROOT);
        return lower.startsWith("withdraw-") || lower.startsWith("deposit-");
    }

    public void withdraw(Player player, int bankSlot, String option) {
        if (!player.getInterfaces().isBankOpen()) {
            return;
        }
        var stack = player.getBank().getItem(bankSlot);
        if (stack == null) {
            return;
        }
        if (option.equalsIgnoreCase("Examine")) {
            player.sendMessage(stack.getDefinition().getDescription());
            return;
        }
        var itemId = stack.getId();
        var server = player.serverWindows();
        if (server.isPresent()) {
            withAmount(player, option, amount -> server.get().bankTransfer(ClientPacket.BankMove.WITHDRAW, bankSlot, itemId, amount));
            return;
        }
        withAmount(player, option, amount -> withdrawItem(player, itemId, amount));
    }

    private void withdrawItem(Player player, int itemId, int requested) {
        var bank = player.getBank();
        var slot = bank.findSlot(itemId);
        if (slot < 0) {
            return;
        }
        var wanted = Math.min(requested, bank.count(itemId));
        if (bank.withdrawTo(player.getBackpack(), slot, wanted) < wanted) {
            player.sendMessage("You don't have enough inventory space.");
        }
    }

    public void deposit(Player player, int backpackSlot, String option) {
        if (!player.getInterfaces().isBankOpen()) {
            return;
        }
        var item = player.getBackpack().getItemFromSlot(backpackSlot);
        if (item == null) {
            return;
        }
        var definition = item.getDefinition();
        var server = player.serverWindows();
        if (server.isPresent()) {
            withAmount(player, option, amount ->
                server.get().bankTransfer(ClientPacket.BankMove.DEPOSIT, backpackSlot, definition.getId(), amount));
            return;
        }
        withAmount(player, option, amount -> depositItem(player, definition, amount));
    }

    private void depositItem(Player player, ItemDefinition definition, int requested) {
        var moved = player.getBank().depositFrom(player.getBackpack(), definition, requested);
        if (moved == 0 && player.getBackpack().count(definition.getId()) > 0) {
            player.sendMessage("Your bank is full.");
        }
    }

    public void depositBackpack(Player player) {
        if (!player.getInterfaces().isBankOpen()) {
            return;
        }
        var server = player.serverWindows();
        if (server.isPresent()) {
            server.get().depositBackpack();
            return;
        }
        var full = false;
        for (var item : player.getBackpack().getItems()) {
            if (item != null && player.getBank().depositFrom(player.getBackpack(), item.getDefinition(), ALL) == 0) {
                full = true;
            }
        }
        if (full) {
            player.sendMessage("Your bank is full.");
        }
    }

    private void withAmount(Player player, String option, IntConsumer transfer) {
        AmountOption.parse(option).ifPresentOrElse(transfer, () -> player.getInterfaces().requestAmount(transfer));
    }
}
