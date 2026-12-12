package dev.midnightcoder.rpg.client;

import dev.midnightcoder.rpg.entity.skill.Skill;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The screen's copy of the player's skills and health, kept from the changes the game sends. Levels follow from
 * the experience sent, by the same curve the rules use.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ClientStats {
    private final Map<SkillType, Skill> skills = new EnumMap<>(SkillType.class);
    private int health;
    private int maxHealth;

    public ClientStats() {
        Arrays.stream(SkillType.values()).forEach(type -> skills.put(type, new Skill(type)));
    }

    public void apply(ClientEvent.SkillChanged change) {
        skills.get(change.skill()).setExperience(change.experience());
    }

    public void apply(ClientEvent.HealthChanged change) {
        health = change.current();
        maxHealth = change.max();
    }

    /**
     * @return every skill, in {@link SkillType} order
     */
    public List<Skill> getSkills() {
        return List.copyOf(skills.values());
    }

    public Skill getSkill(SkillType type) {
        return skills.get(type);
    }

    public int getHealth() {
        return health;
    }

    public int getMaxHealth() {
        return maxHealth;
    }
}
