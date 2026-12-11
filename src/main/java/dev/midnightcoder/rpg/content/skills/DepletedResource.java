package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.rpg.entity.object.GameObject;

/**
 * A gathered-out resource waiting to respawn, optionally shown as a different object (a stump) in the meantime.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-09-06
 */
public final class DepletedResource {
    private final GameObject original;
    private final GameObject replacement;
    private int remainingUpdates;

    /**
     * @param replacement the object shown while depleted, or {@code null} when the resource simply disappears
     */
    public DepletedResource(GameObject original, GameObject replacement, int remainingUpdates) {
        this.original = original;
        this.replacement = replacement;
        this.remainingUpdates = remainingUpdates;
    }

    /**
     * @return whether the resource is ready to respawn
     */
    public boolean tick() {
        return --remainingUpdates <= 0;
    }

    public GameObject getOriginal() {
        return original;
    }

    public GameObject getReplacement() {
        return replacement;
    }
}
