package dev.midnightcoder.rpg.util;

/**
 * Durations stored in the cache (attack speeds, respawn and death delays) are measured in game ticks
 * so they stay meaningful if the engine's update rate changes.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class GameTick {
    /** The engine's fixed update rate. */
    public static final int UPDATES_PER_SECOND = 60;
    /** 600ms at the engine's fixed 60 updates per second. */
    public static final int UPDATES_PER_TICK = 36;

    private GameTick() {
    }

    public static int toUpdates(int ticks) {
        return Math.max(0, ticks) * UPDATES_PER_TICK;
    }
}
