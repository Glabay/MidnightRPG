package dev.midnightcoder.rpg.entity.combat;

import java.util.random.RandomGenerator;

/**
 * The hit and experience maths shared by every attacker, kept free of game state so it can be tuned and tested in isolation.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class CombatFormulas {
    /** Keeps level 1 fighters with no gear able to land hits. */
    private static final int LEVEL_BASE = 8;
    private static final int BONUS_BASE = 64;
    private static final double MAX_HIT_DIVISOR = 640.0;
    private static final int EXPERIENCE_PER_DAMAGE = 4;
    private static final int MAGIC_EXPERIENCE_PER_DAMAGE = 2;

    private CombatFormulas() {
    }

    public static int effectiveLevel(int level, int styleBoost) {
        return Math.max(1, level) + styleBoost + LEVEL_BASE;
    }

    public static int roll(int effectiveLevel, int bonus) {
        return effectiveLevel * Math.max(1, bonus + BONUS_BASE);
    }

    public static double hitChance(int attackRoll, int defenceRoll) {
        return (double) attackRoll / (attackRoll + defenceRoll);
    }

    public static int maxHit(int effectiveStrength, int strengthBonus) {
        return Math.max(1, (int) (0.5 + effectiveStrength * Math.max(0, strengthBonus + BONUS_BASE) / MAX_HIT_DIVISOR));
    }

    /**
     * @return the damage dealt: zero on a miss, otherwise anywhere from zero to the max hit
     */
    public static int rollDamage(RandomGenerator random, double hitChance, int maxHit) {
        if (random.nextDouble() >= hitChance) {
            return 0;
        }
        return random.nextInt(maxHit + 1);
    }

    /**
     * Experience for each skill a style trains; styles training several skills split it evenly.
     */
    public static int styleExperience(int damage, int trainedSkillCount) {
        return damage * EXPERIENCE_PER_DAMAGE / Math.max(1, trainedSkillCount);
    }

    public static int hitpointsExperience(int damage) {
        return damage * EXPERIENCE_PER_DAMAGE / 3;
    }

    /**
     * Spells always grant their base experience, even when they deal no damage.
     */
    public static int magicExperience(int spellBaseExperience, int damage) {
        return spellBaseExperience + damage * MAGIC_EXPERIENCE_PER_DAMAGE;
    }
}
