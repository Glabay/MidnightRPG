package dev.midnightcoder.rpg.content.skills.firemaking;

import dev.midnightcoder.rpg.entity.object.GameObject;

/**
 * A lit fire in the world and how long it has left to burn. Adding logs keeps it going, up to a cap.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Campfire {
    private final GameObject fire;
    private final int maxUpdates;
    private int remainingUpdates;

    /**
     * @param burnUpdates how long the fire burns before more logs are added
     * @param maxUpdates  the most burn time the fire can hold at once
     */
    public Campfire(GameObject fire, int burnUpdates, int maxUpdates) {
        this.fire = fire;
        this.maxUpdates = maxUpdates;
        this.remainingUpdates = Math.min(burnUpdates, maxUpdates);
    }

    /**
     * @return whether the fire has burnt out
     */
    public boolean tick() {
        return --remainingUpdates <= 0;
    }

    /**
     * Adds burn time, without going over the cap.
     *
     * @return whether the fire had room for more fuel
     */
    public boolean addFuel(int updates) {
        if (isFull()) {
            return false;
        }
        remainingUpdates = Math.min(maxUpdates, remainingUpdates + updates);
        return true;
    }

    public boolean isFull() {
        return remainingUpdates >= maxUpdates;
    }

    public int getRemainingUpdates() {
        return remainingUpdates;
    }

    public GameObject getFire() {
        return fire;
    }
}
