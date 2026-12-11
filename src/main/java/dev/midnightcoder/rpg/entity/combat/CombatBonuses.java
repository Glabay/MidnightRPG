package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.cache.model.ItemDefinition;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record CombatBonuses(
    int accuracy,
    int melee,
    int ranged,
    int magic,
    int defenceMelee,
    int defenceRanged,
    int defenceMagic
) {
    public static final CombatBonuses NONE = new CombatBonuses(0, 0, 0, 0, 0, 0, 0);

    public static CombatBonuses of(ItemDefinition def) {
        return new CombatBonuses(
            def.getOffAccuracy(),
            def.getOffMelee(),
            def.getOffRanged(),
            def.getOffMagic(),
            def.getDefMelee(),
            def.getDefRanged(),
            def.getDefMagic()
        );
    }

    public CombatBonuses plus(CombatBonuses other) {
        return new CombatBonuses(
            accuracy + other.accuracy,
            melee + other.melee,
            ranged + other.ranged,
            magic + other.magic,
            defenceMelee + other.defenceMelee,
            defenceRanged + other.defenceRanged,
            defenceMagic + other.defenceMagic
        );
    }

    /**
     * Offensive bonus for a combat type: general accuracy plus the type's own offensive bonus.
     */
    public int attackBonus(CombatType type) {
        return accuracy + switch (type) {
            case MELEE -> melee;
            case RANGED -> ranged;
            case MAGIC -> magic;
        };
    }

    public int defenceBonus(CombatType type) {
        return switch (type) {
            case MELEE -> defenceMelee;
            case RANGED -> defenceRanged;
            case MAGIC -> defenceMagic;
        };
    }
}
