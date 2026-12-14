package dev.midnightcoder.server.combat;

import dev.midnightcoder.cache.model.SpellDefinition;
import dev.midnightcoder.server.npc.ServerNpc;
import dev.midnightcoder.shared.combat.CombatStyle;
import dev.midnightcoder.shared.combat.CombatType;

/**
 * A player's side of fights: their health, what they fight, how, and when they may next attack.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Fighter {
    ServerNpc target;
    CombatStyle melee = CombatStyle.ACCURATE;
    CombatStyle ranged = CombatStyle.RANGED_ACCURATE;
    SpellDefinition spell;
    /** Ticks until the next attack may land. */
    int delay;
    /** Ticks until the player is out of combat and may log out. */
    int combatTicks;
    int health;
    int sentHealth = - 1;
    int sentMaxHealth = - 1;

    Fighter(int health) {
        this.health = health;
    }

    /** @return the style for the kind of attack; magic has none, and defends as the melee style does not */
    CombatStyle style(CombatType type) {
        return type == CombatType.RANGED
            ? ranged
            : melee;
    }

    void choose(CombatStyle style) {
        switch (style.getCombatType()) {
            case MELEE -> melee = style;
            case RANGED -> ranged = style;
            case MAGIC -> {
            }
        }
    }
}
