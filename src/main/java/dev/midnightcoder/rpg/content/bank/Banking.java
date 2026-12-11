package dev.midnightcoder.rpg.content.bank;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.List;
import java.util.Locale;
import java.util.OptionalInt;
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
    static final int ALL = Integer.MAX_VALUE;

    private final GameScreen gameScreen;

    public Banking(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    public static boolean isTransferOption(String option) {
        var lower = option.toLowerCase(Locale.ROOT);
        return lower.startsWith("withdraw-") || lower.startsWith("deposit-");
    }

    /**
     * @return how many items an option moves: a number, {@link #ALL}, or empty for "X", where the player is asked
     */
    static OptionalInt amountOf(String option) {
        var suffix = option.substring(option.indexOf('-') + 1).strip().toUpperCase(Locale.ROOT);
        return switch (suffix) {
            case "X" -> OptionalInt.empty();
            case "ALL" -> OptionalInt.of(ALL);
            default -> OptionalInt.of(Integer.parseInt(suffix));
        };
    }

    public void withdraw(int bankSlot, String option) {
        var player = gameScreen.getPlayer();
        var stack = player.getBank().getItem(bankSlot);
        if (stack == null) {
            return;
        }
        if (option.equalsIgnoreCase("Examine")) {
            player.sendMessage(stack.getDefinition().getDescription());
            return;
        }
        var itemId = stack.getId();
        withAmount(option, amount -> withdrawItem(itemId, amount));
    }

    private void withdrawItem(int itemId, int requested) {
        var player = gameScreen.getPlayer();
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

    public void deposit(int backpackSlot, String option) {
        var item = gameScreen.getPlayer().getBackpack().getItemFromSlot(backpackSlot);
        if (item == null) {
            return;
        }
        var definition = item.getDefinition();
        withAmount(option, amount -> depositItem(definition, amount));
    }

    private void depositItem(ItemDefinition definition, int requested) {
        var player = gameScreen.getPlayer();
        var moved = player.getBank().depositFrom(player.getBackpack(), definition, requested);
        if (moved == 0 && player.getBackpack().count(definition.getId()) > 0) {
            player.sendMessage("Your bank is full.");
        }
    }

    public void depositBackpack() {
        var player = gameScreen.getPlayer();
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

    private void withAmount(String option, IntConsumer transfer) {
        amountOf(option).ifPresentOrElse(transfer, () -> gameScreen.getAmountPrompt().open(transfer));
    }
}
