package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.shared.combat.CombatFormulas;
import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.rpg.util.GameTick;

/**
 * NPCs fight in melee using the levels from their cache definition.
 *
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-09-05
 */
public class NpcCombat extends Combat {
    public NpcCombat(NPC owner) {
        super(owner, GameTick.toUpdates(attackSpeedTicks(owner)), DEFAULT_ATTACK_RANGE);
    }

    private static int attackSpeedTicks(NPC owner) {
        var def = owner.getDefinition();
        return def != null && def.getAttackSpeed() > 0 ? def.getAttackSpeed() : 4;
    }

    @Override
    public void attack(Mob target) {
        if (getOwner() instanceof NPC npc && npc.isRunByServer()) {
            // The server lands this NPC's hits; the game only shows them.
            return;
        }
        if (target == null || target.isDead() || (getOwner() != null && getOwner().isDead())) {
            reset();
            return;
        }

        deliverHit(target, calculateDamage());

        if (target.isDead())
            reset();
    }

    @Override
    public int calculateDamage() {
        if (target == null) {
            return 0;
        }
        var attacker = getOwner();
        var effectiveAttack = CombatFormulas.effectiveLevel(attacker.getSkillLevel(SkillType.ATTACK), 0);
        var attackRoll = CombatFormulas.roll(effectiveAttack, attacker.getCombatBonuses().attackBonus(CombatType.MELEE));
        var chance = CombatFormulas.hitChance(attackRoll, defenceRoll(target, CombatType.MELEE));
        var effectiveStrength = CombatFormulas.effectiveLevel(attacker.getSkillLevel(SkillType.STRENGTH), 0);
        var maxHit = CombatFormulas.maxHit(effectiveStrength, attacker.getCombatBonuses().melee());
        return CombatFormulas.rollDamage(RANDOM, chance, maxHit);
    }

    @Override
    public void retaliate(Mob attacker) {
        super.retaliate(attacker);
        if (getOwner() instanceof Monster monster) {
            monster.setTarget(attacker);
        }
    }
}
