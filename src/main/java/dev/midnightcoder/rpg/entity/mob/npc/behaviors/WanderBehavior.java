package dev.midnightcoder.rpg.entity.mob.npc.behaviors;

import dev.midnightcoder.rpg.entity.mob.Mob;
import dev.midnightcoder.rpg.entity.mob.npc.Behavior;
import dev.midnightcoder.rpg.entity.mob.npc.NPC;
import dev.midnightcoder.shared.world.TilePoint;
import dev.midnightcoder.shared.world.WalkGoal;

import java.util.Random;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-07
 */
public class WanderBehavior implements Behavior {
    /** An idle NPC sets off about once every four seconds. */
    private static final int WANDER_CHANCE = 240;
    private static final int DEFAULT_RADIUS = 4;

    private final Random random = new Random();
    private final TilePoint home;
    private final int radius;

    /**
     * @param radius how many tiles from where it spawned the NPC picks places to walk to
     */
    public WanderBehavior(NPC npc, int radius) {
        this.home = npc.getTile();
        this.radius = Math.max(1, radius);
    }

    public WanderBehavior(NPC npc) {
        this(npc, DEFAULT_RADIUS);
    }

    @Override
    public void update(Mob mob, double delta) {
        wander((NPC) mob);
    }

    /**
     * Now and then, walks to a random tile near home.
     */
    protected void wander(NPC npc) {
        if (!npc.isIdle() || random.nextInt(WANDER_CHANCE) != 0) {
            return;
        }
        var destination = home.step(random.nextInt(2 * radius + 1) - radius, random.nextInt(2 * radius + 1) - radius);
        npc.walkTo(WalkGoal.tile(destination));
    }
}
