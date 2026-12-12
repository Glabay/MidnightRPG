package dev.midnightcoder.shared.skill;

import dev.midnightcoder.shared.skill.SkillType;
import java.text.DecimalFormat;

/**
 * @author Glabay | Glabay-Studios
 * @project MidnightRPG
 * @social Discord: Glabay
 * @since 2026-05-03
 */
public class Skill {
    /** A new character's Hitpoints level, which is also how much health they start with. */
    public static final int STARTING_HITPOINTS_LEVEL = 10;
    private static final double XP_MULTIPLIER = 25;
    private static final double XP_CURVE = 2.4;

    private final SkillType skillType;

    private int level;
    private int experience;

    public Skill(SkillType skillType) {
        this.skillType = skillType;
        this.level = 1;
        this.experience = 0;
    }

    public void addExp(int amount) {
        this.experience += amount;
        var oldLevel = this.level;
        recalculateLevel();
        if (this.level > oldLevel) {
            onLevelUp(oldLevel, this.level);
        }
    }

    /**
     * Restores saved experience. Unlike {@link #addExp(int)} this is not a level-up, so no level-up handling runs.
     */
    public void setExperience(int experience) {
        this.experience = Math.max(0, experience);
        recalculateLevel();
    }

    public void setLevel(int level) {
        this.experience = Math.toIntExact(getExperienceForLevel(level));
        recalculateLevel();
    }

    public void recalculateLevel() {
        this.level = getLevelForExp(this.experience);
    }

    private long getExperienceForLevel(int level) {
        return (long) (XP_MULTIPLIER * Math.pow(level, XP_CURVE));
    }

    private int getLevelForExp(int exp) {
        var level = 1;
        while (level < 99 && getExperienceForLevel(level + 1) <= exp) {
            level++;
        }
        return level;
    }

    public SkillType getSkillType() {
        return skillType;
    }

    public int getLevel() {
        return level;
    }

    public String getExperience() {
        return DecimalFormat.getInstance().format(experience);
    }

    public int getExperienceInt() {
        return experience;
    }

    public String getNextLevel() {
        return DecimalFormat.getInstance().format(getExperienceForLevel(level + 1));
    }

    protected void onLevelUp(int oldLevel, int newLevel) {}
}
