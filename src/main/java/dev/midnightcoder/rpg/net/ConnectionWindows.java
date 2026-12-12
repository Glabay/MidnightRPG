package dev.midnightcoder.rpg.net;

import dev.midnightcoder.rpg.entity.mob.player.ServerWindows;
import dev.midnightcoder.shared.net.ClientPacket;

import java.util.function.Consumer;

/**
 * Sends the player's bank and shop requests to the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ConnectionWindows(Consumer<ClientPacket> send) implements ServerWindows {

    @Override
    public void npcOption(int npcIndex, String option) {
        send.accept(new ClientPacket.NpcOption(npcIndex, option));
    }

    @Override
    public void bankTransfer(ClientPacket.BankMove move, int slot, int itemId, int amount) {
        send.accept(new ClientPacket.BankTransfer(move, slot, itemId, amount));
    }

    @Override
    public void depositBackpack() {
        send.accept(new ClientPacket.DepositBackpack());
    }

    @Override
    public void shopTrade(ClientPacket.ShopMove move, int slot, int itemId, int amount) {
        send.accept(new ClientPacket.ShopTrade(move, slot, itemId, amount));
    }

    @Override
    public void closeWindow() {
        send.accept(new ClientPacket.CloseWindow());
    }

    @Override
    public void dialogueContinue(int frame) {
        send.accept(new ClientPacket.DialogueContinue(frame));
    }

    @Override
    public void dialogueChoose(int frame, int choice) {
        send.accept(new ClientPacket.DialogueChoose(frame, choice));
    }
}
