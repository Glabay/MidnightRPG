package dev.midnightcoder.rpg.net;

import dev.midnightcoder.rpg.entity.combat.ServerFights;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.net.ClientPacket;

import java.util.function.Consumer;

/**
 * Sends the player's fighting to the server.
 *
 * @param send sends a packet to the server
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public record ConnectionFights(Consumer<ClientPacket> send) implements ServerFights {

    @Override
    public void attack(int npcIndex) {
        send.accept(new ClientPacket.Attack(npcIndex));
    }

    @Override
    public void chooseStyle(CombatStyle style) {
        send.accept(new ClientPacket.ChooseCombatStyle(style));
    }

    @Override
    public void autocast(int spellId) {
        send.accept(new ClientPacket.Autocast(spellId));
    }
}
