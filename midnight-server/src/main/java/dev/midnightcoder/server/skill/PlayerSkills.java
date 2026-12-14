package dev.midnightcoder.server.skill;

import dev.midnightcoder.shared.skill.Skill;
import dev.midnightcoder.shared.skill.SkillType;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * A player's levels and experience in every skill, as the server keeps them.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class PlayerSkills {
    private final Map<SkillType, Skill> skills = new EnumMap<>(SkillType.class);

    private PlayerSkills() {
        Arrays.stream(SkillType.values())
            .forEach(type -> skills.put(type, new Skill(type)));
    }

    /** @return a new character's skills: level 1 in all, but Hitpoints, which starts higher */
    public static PlayerSkills starter() {
        var skills = new PlayerSkills();
        skills.skills.get(SkillType.HITPOINTS)
            .setLevel(Skill.STARTING_HITPOINTS_LEVEL);
        return skills;
    }

    /** @return the skills as stored; any not stored start as a new character's do */
    public static PlayerSkills restore(List<StoredSkill> stored) {
        var skills = starter();
        stored.forEach(row -> skills.skills.get(row.skill())
            .setExperience(row.experience()));
        return skills;
    }

    public List<StoredSkill> stored() {
        return skills.values()
            .stream()
            .map(skill -> new StoredSkill(skill.getSkillType(), skill.getExperienceInt()))
            .toList();
    }

    public int level(SkillType type) {
        return skills.get(type)
            .getLevel();
    }

    public int experience(SkillType type) {
        return skills.get(type)
            .getExperienceInt();
    }

    /** Adds experience, stopping at the most a skill can hold. */
    public void addExperience(SkillType type, int amount) {
        var skill = skills.get(type);
        var room = Integer.MAX_VALUE - skill.getExperienceInt();
        skill.addExp(Math.min(room, Math.max(0, amount)));
    }
}
