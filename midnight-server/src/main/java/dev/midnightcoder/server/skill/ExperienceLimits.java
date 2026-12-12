package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.shared.skill.SkillType;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The most experience one action of the game's own skilling rules gives in each skill, so a claim of more is turned
 * down. Skills the game doesn't train itself can't be claimed at all.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ExperienceLimits {
    /**
     * Fights still run in the game until the server runs combat, so combat experience is claimed too, up to a hit's
     * worth from the strongest attack in the game.
     */
    static final int INTERIM_COMBAT_LIMIT = 200;
    private static final List<SkillType> COMBAT = List.of(SkillType.ATTACK, SkillType.STRENGTH, SkillType.DEFENCE,
        SkillType.RANGED, SkillType.MAGIC, SkillType.HITPOINTS);

    private final Map<SkillType, Integer> limits = new EnumMap<>(SkillType.class);

    public ExperienceLimits(List<SkillResourceDefinition> resources, List<SkillRecipeDefinition> recipes,
                            List<FireLogDefinition> fireLogs) {
        resources.forEach(resource -> raise(SkillType.fromCache(resource.getSkill()), resource.getExperience()));
        recipes.forEach(recipe -> raise(SkillType.fromCache(recipe.getSkill()), recipe.getExperience()));
        fireLogs.forEach(log -> raise(SkillType.FIREMAKING, log.getExperience()));
        COMBAT.forEach(skill -> raise(skill, INTERIM_COMBAT_LIMIT));
    }

    public static ExperienceLimits load(Path cacheFile) throws IOException, SQLException {
        var cache = DatabaseManager.readOnly(cacheFile);
        return new ExperienceLimits(cache.loadSkillResources(), cache.loadSkillRecipes(), cache.loadFireLogs());
    }

    private void raise(SkillType skill, int experience) {
        limits.merge(skill, experience, Math::max);
    }

    /** @return whether one action could give that much experience in the skill */
    public boolean allows(SkillType skill, int experience) {
        return experience > 0 && experience <= limits.getOrDefault(skill, 0);
    }
}
