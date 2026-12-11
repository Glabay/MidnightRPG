package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.rpg.util.GameTick;

/**
 * Tracks whether a player is in combat: from their last attack or hit taken until {@link #COOLDOWN_SECONDS}
 * have passed. Used to stop players logging out of a fight.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public class CombatTimer {
    public static final int COOLDOWN_SECONDS = 5;
    static final int COOLDOWN_UPDATES = COOLDOWN_SECONDS * GameTick.UPDATES_PER_SECOND;

    private int remainingUpdates;

    /** Marks combat as happening now, restarting the cooldown. */
    public void engage() {
        remainingUpdates = COOLDOWN_UPDATES;
    }

    /** Called once per update. */
    public void tick() {
        if (remainingUpdates > 0) {
            remainingUpdates--;
        }
    }

    public boolean isInCombat() {
        return remainingUpdates > 0;
    }

    /**
     * @return whole seconds until the player is out of combat, rounded up
     */
    public int secondsRemaining() {
        return (remainingUpdates + GameTick.UPDATES_PER_SECOND - 1) / GameTick.UPDATES_PER_SECOND;
    }

    public void clear() {
        remainingUpdates = 0;
    }
}
