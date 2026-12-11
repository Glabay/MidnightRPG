package dev.midnightcoder.rpg.entity.mob.npc.behaviors;

import dev.midnightcoder.engine.util.Vec2i;
import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.npc.Behavior;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.rpg.entity.mob.npc.monster.Monster;
import dev.midnightcoder.rpg.entity.mob.player.Player;

import java.util.Comparator;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-07
 */
public class AggressiveBehavior implements Behavior {
    private final int aggroRadius;

    public AggressiveBehavior(int aggroRadius) {
        this.aggroRadius = aggroRadius;
    }

    public AggressiveBehavior() {
        this(4);
    }

    @Override
    public void update(Mob npc, double delta) {
        if (npc.isDead()) return;


        Mob target = null;
        if (npc instanceof Monster monster)
            target = monster.getTarget();
        else if (npc.getCombat() != null)
            target = npc.getCombat().getTarget();

        if (target != null) {
            if (target.isDead()) {
                if (npc instanceof Monster monster)
                    monster.setTarget(null);
                if (npc.getCombat() != null)
                    npc.getCombat().setTarget(null);
            }
            else return;
        }

        var player = nearestPlayer(npc);
        if (player != null) {
            double distance = Vec2i.getDistance(npc.getPosition(), player.getPosition());
            if (distance <= (aggroRadius << 5)) {
                if (npc instanceof Monster monster)
                    monster.setTarget(player);
                if (npc.getCombat() != null)
                    npc.getCombat().retaliate(player);
            }
        }
    }

    private static Player nearestPlayer(Mob npc) {
        if (!(npc instanceof NPC character) || character.getContext() == null) {
            return null;
        }
        return character.getContext().getPlayersOn(npc.getCurrentMap()).stream()
            .filter(player -> !player.isDead())
            .min(Comparator.comparingDouble(player -> Vec2i.getDistance(npc.getPosition(), player.getPosition())))
            .orElse(null);
    }
}
