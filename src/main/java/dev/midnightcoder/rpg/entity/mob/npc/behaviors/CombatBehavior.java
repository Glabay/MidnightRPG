package dev.midnightcoder.rpg.entity.mob.npc.behaviors;

import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.entity.mob.player.Player;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-07
 */
public class CombatBehavior extends WanderBehavior {

    public CombatBehavior(NPC npc) {
        super(npc, npc.getWalkRadius());
    }

    @Override
    public void update(Mob mob, double delta) {
        var npc = (NPC) mob;
        Mob target = null;
        if (npc instanceof Monster monster)
            target = monster.getTarget();
        else if (npc.getCombat() != null)
            target = npc.getCombat().getTarget();

        if (target == null || target.isDead()) {
            if (target != null && target.isDead()) {
                if (npc instanceof Monster monster)
                    monster.setTarget(null);
                if (npc.getCombat() != null)
                    npc.getCombat().setTarget(null);
            }
            wander(npc);
            return;
        }
        if (!npc.isReadyToStep()) {
            return;
        }
        // Stop on the same reach check the attack uses, or the NPC can halt just short of hitting a ranged attacker.
        var combat = npc.getCombat();
        if (combat != null && combat.isWithinAttackRange(target)) {
            npc.stopWalking();
            return;
        }
        npc.stepToward(target.getTile());
    }

    @Override
    public void onInteraction(Mob npc, Player player) {
        if (npc instanceof Monster monster)
            monster.setTarget(player);
        if (npc.getCombat() != null)
            npc.getCombat().retaliate(player);
    }
}
