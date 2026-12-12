package dev.midnightcoder.rpg.entity.mob.player;

import dev.midnightcoder.shared.net.ClientPacket;

/**
 * Where the player's bank and shop requests go once the server runs them: the game asks, and the server opens the
 * window, moves the items and says what the shop holds.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public interface ServerWindows {

    /** Chooses an option of the NPC with that number on the server, such as Talk-to, Bank or Trade. */
    void npcOption(int npcIndex, String option);

    /** @param slot a bank slot to withdraw from, or a backpack slot to deposit from */
    void bankTransfer(ClientPacket.BankMove move, int slot, int itemId, int amount);

    void depositBackpack();

    /** @param slot a stock slot to buy from, or a backpack slot to sell from */
    void shopTrade(ClientPacket.ShopMove move, int slot, int itemId, int amount);

    void closeWindow();

    /** Reads on past the server's line of conversation numbered {@code frame}. */
    void dialogueContinue(int frame);

    /** Picks the option at {@code choice} on the server's line of conversation numbered {@code frame}. */
    void dialogueChoose(int frame, int choice);
}
