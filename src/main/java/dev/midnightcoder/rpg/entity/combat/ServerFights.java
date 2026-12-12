package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.shared.combat.CombatStyle;

/**
 * Where the player's fighting goes when the server runs fights: the game walks the player up to their target and
 * shows the hits the server lands, instead of landing them itself.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public interface ServerFights {

    /** @param npcIndex the NPC's number on the server */
    void attack(int npcIndex);

    void chooseStyle(CombatStyle style);

    /** @param spellId the spell to cast on every attack, or -1 to fight with the weapon */
    void autocast(int spellId);
}
