package dev.midnightcoder.rpg.content.combat;

import dev.midnightcoder.rpg.entity.combat.CombatStyle;
import dev.midnightcoder.rpg.entity.combat.CombatType;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * What a player may change about how they fight: the attack style for their weapon and the spell to autocast. The
 * choice comes from the player's screen, so it is checked here, not trusted.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CombatOptions {
    private static final Logger logger = LoggerFactory.getLogger(CombatOptions.class);

    private CombatOptions() {
    }

    /** Switches to the style, if it is one of the styles of the weapon the player is fighting with. */
    public static void chooseStyle(Player player, CombatStyle style) {
        var combat = player.getCombat();
        var type = combat.getCombatType();
        if (type == CombatType.MAGIC || !CombatStyle.forType(type).contains(style)) {
            logger.debug("Refused style {} for a player fighting with {}", style, type);
            return;
        }
        combat.setStyle(style);
    }

    /** Starts autocasting the spell, or stops if it is the one already being autocast. */
    public static void toggleAutocast(Player player, int spellId) {
        var spell = player.getGameServices().cacheReader().getSpells().stream()
            .filter(candidate -> candidate.getId() == spellId)
            .findFirst()
            .orElse(null);
        if (spell == null) {
            logger.debug("Refused autocasting unknown spell {}", spellId);
            return;
        }
        var combat = player.getCombat();
        if (combat.getAutocastSpell() != null && combat.getAutocastSpell().getId() == spellId) {
            combat.setAutocastSpell(null);
            player.sendMessage("You stop autocasting.");
            return;
        }
        if (player.getSkillLevel(SkillType.MAGIC) < spell.getLevelRequired()) {
            player.sendMessage("You need a Magic level of %d to cast %s.".formatted(spell.getLevelRequired(), spell.getName()));
            return;
        }
        combat.setAutocastSpell(spell);
        player.sendMessage("You will now autocast %s.".formatted(spell.getName()));
    }
}
