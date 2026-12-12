package dev.midnightcoder.rpg.entity.combat;

import dev.midnightcoder.shared.combat.CombatType;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.Arrays;
import java.util.List;

/**
 * How a player fights with a melee or ranged weapon: which levels get a boost and which skills the experience trains.
 * Magic has no style; autocast spells always train Magic.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public enum CombatStyle {
    ACCURATE(CombatType.MELEE, "Accurate", 3, 0, 0, 0, 0, List.of(SkillType.ATTACK)),
    AGGRESSIVE(CombatType.MELEE, "Aggressive", 0, 3, 0, 0, 0, List.of(SkillType.STRENGTH)),
    DEFENSIVE(CombatType.MELEE, "Defensive", 0, 0, 3, 0, 0, List.of(SkillType.DEFENCE)),
    RANGED_ACCURATE(CombatType.RANGED, "Accurate", 3, 0, 0, 0, 0, List.of(SkillType.RANGED)),
    RAPID(CombatType.RANGED, "Rapid", 0, 0, 0, -1, 0, List.of(SkillType.RANGED)),
    LONGRANGE(CombatType.RANGED, "Longrange", 0, 0, 3, 0, 2, List.of(SkillType.RANGED, SkillType.DEFENCE));

    private final CombatType combatType;
    private final String displayName;
    private final int attackBoost;
    private final int strengthBoost;
    private final int defenceBoost;
    private final int speedModifierTicks;
    private final int rangeModifier;
    private final List<SkillType> trainedSkills;

    CombatStyle(CombatType combatType, String displayName, int attackBoost, int strengthBoost, int defenceBoost,
                int speedModifierTicks, int rangeModifier, List<SkillType> trainedSkills) {
        this.combatType = combatType;
        this.displayName = displayName;
        this.attackBoost = attackBoost;
        this.strengthBoost = strengthBoost;
        this.defenceBoost = defenceBoost;
        this.speedModifierTicks = speedModifierTicks;
        this.rangeModifier = rangeModifier;
        this.trainedSkills = trainedSkills;
    }

    public static List<CombatStyle> forType(CombatType combatType) {
        return Arrays.stream(values())
            .filter(style -> style.combatType == combatType)
            .toList();
    }

    public CombatType getCombatType() {
        return combatType;
    }

    public String getDisplayName() {
        return displayName;
    }

    public int getAttackBoost() {
        return attackBoost;
    }

    public int getStrengthBoost() {
        return strengthBoost;
    }

    public int getDefenceBoost() {
        return defenceBoost;
    }

    public int getSpeedModifierTicks() {
        return speedModifierTicks;
    }

    public int getRangeModifier() {
        return rangeModifier;
    }

    public List<SkillType> getTrainedSkills() {
        return trainedSkills;
    }
}
