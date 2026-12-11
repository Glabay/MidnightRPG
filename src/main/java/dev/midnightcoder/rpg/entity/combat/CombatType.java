package dev.midnightcoder.rpg.entity.combat;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public enum CombatType {
    MELEE,
    RANGED,
    MAGIC;

    /**
     * @throws IllegalStateException if the cache refers to a combat type the game does not have
     */
    public static CombatType fromCache(String name) {
        try {
            return valueOf(name.strip().toUpperCase());
        }
        catch (IllegalArgumentException | NullPointerException e) {
            throw new IllegalStateException("Cache refers to unknown combat type: '%s'".formatted(name), e);
        }
    }
}
