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
 * down. Skills the game doesn't train itself, such as those fights train on the server, can't be claimed at all.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class ExperienceLimits {
    private final Map<SkillType, Integer> limits = new EnumMap<>(SkillType.class);

    public ExperienceLimits(List<SkillResourceDefinition> resources, List<SkillRecipeDefinition> recipes,
                            List<FireLogDefinition> fireLogs) {
        resources.forEach(resource -> raise(SkillType.fromCache(resource.getSkill()), resource.getExperience()));
        recipes.forEach(recipe -> raise(SkillType.fromCache(recipe.getSkill()), recipe.getExperience()));
        fireLogs.forEach(log -> raise(SkillType.FIREMAKING, log.getExperience()));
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
