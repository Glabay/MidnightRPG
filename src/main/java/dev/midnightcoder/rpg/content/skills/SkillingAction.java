package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.rpg.util.GameTick;

/**
 * A repeating skill action. Each cycle runs once every {@link #getCycleTicks()} game ticks
 * until the action reports it is finished or can no longer continue.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-09-06
 */
public abstract class SkillingAction {
    private static final int INTERACTION_DISTANCE = 2;

    protected final Player player;
    protected final GameContext context;

    private int delay;
    private int cycleUpdates = 1;
    private int cyclesStarted;

    /**
     * Lets the tutorial know about something the player did, when a tutorial is running.
     */
    protected void reportToTutorial(TutorialEvent event) {
        if (context != null && context.getTutorial() != null) {
            context.getTutorial().onEvent(player, event);
        }
    }

    protected SkillingAction(Player player, GameContext context) {
        this.player = player;
        this.context = context;
    }

    /**
     * @return whether the action could begin; when it cannot, the player has already been told why
     */
    public final boolean begin() {
        if (!canStart()) {
            return false;
        }
        restartCycle();
        return true;
    }

    public final void process() {
        if (!canContinue()) {
            player.stopSkilling();
            return;
        }
        if (delay > 0) {
            delay--;
            return;
        }
        restartCycle();
        if (!performCycle()) {
            player.stopSkilling();
        }
    }

    private void restartCycle() {
        cycleUpdates = Math.max(1, GameTick.toUpdates(getCycleTicks()));
        delay = cycleUpdates;
        cyclesStarted++;
    }

    /**
     * @return how many updates one attempt takes
     */
    public int getCycleUpdates() {
        return cycleUpdates;
    }

    /**
     * @return how many attempts have begun; a screen restarts its progress bar when this changes
     */
    public int getCyclesStarted() {
        return cyclesStarted;
    }

    /**
     * @return how far through the current attempt the player is, from 0 to 1
     */
    public double getCycleProgress() {
        return 1.0 - delay / (double) cycleUpdates;
    }

    /**
     * @return the item to show over the player's head while this runs, or -1 for none
     */
    public abstract int getIconItemId();

    protected abstract boolean canStart();

    /**
     * Checked before every update; returning false ends the action silently, such as when the player walked away.
     */
    protected abstract boolean canContinue();

    /**
     * @return whether the action should keep going
     */
    protected abstract boolean performCycle();

    protected abstract int getCycleTicks();

    protected int getLevel(SkillType skillType) {
        return player.getSkillSet().getSkill(skillType).getLevel();
    }

    protected String itemName(int itemId) {
        return context.getGameServices().cacheReader()
            .getItemDefinition(itemId)
            .map(def -> def.getName().toLowerCase())
            .orElse("item");
    }

    /**
     * Whether the object is still in the world and the player is still standing by it.
     */
    protected boolean isNear(GameObject object) {
        return object.entityWithinDist(object, INTERACTION_DISTANCE, player)
            && player.getCurrentMap().getGameObjects().contains(object);
    }
}
