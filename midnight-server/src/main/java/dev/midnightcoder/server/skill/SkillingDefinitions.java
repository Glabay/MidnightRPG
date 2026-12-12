package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.DatabaseManager;
import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.ObjectDefinition;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.cache.model.SkillResourceDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.shared.skill.SkillType;

import java.io.IOException;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * What the cache says about skilling: what each object gives when gathered, the recipes, the logs that burn, the
 * tools for each skill, and the word each object's first option uses, such as "cook" at a range.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class SkillingDefinitions {
    private final Map<Integer, SkillResourceDefinition> resources = new HashMap<>();
    private final Map<Integer, SkillRecipeDefinition> recipes = new HashMap<>();
    private final List<FireLogDefinition> fireLogs;
    private final Map<SkillType, List<SkillToolDefinition>> tools;
    private final Map<Integer, String> verbs = new HashMap<>();

    public SkillingDefinitions(List<SkillResourceDefinition> resources, List<SkillRecipeDefinition> recipes,
                               List<FireLogDefinition> fireLogs, List<SkillToolDefinition> tools,
                               List<ObjectDefinition> objects) {
        resources.forEach(resource -> this.resources.putIfAbsent(resource.getObjectId(), resource));
        recipes.forEach(recipe -> this.recipes.put(recipe.getId(), recipe));
        this.fireLogs = List.copyOf(fireLogs);
        this.tools = tools.stream().collect(Collectors.groupingBy(tool -> SkillType.fromCache(tool.getSkill())));
        objects.forEach(object -> Arrays.stream(object.getActions())
            .filter(action -> action != null && !action.isBlank())
            .findFirst()
            .ifPresent(action -> verbs.put(object.getId(), action.strip().toLowerCase(Locale.ROOT))));
    }

    public static SkillingDefinitions load(Path cacheFile) throws IOException, SQLException {
        var cache = DatabaseManager.readOnly(cacheFile);
        return new SkillingDefinitions(cache.loadSkillResources(), cache.loadSkillRecipes(), cache.loadFireLogs(),
            cache.loadSkillTools(), cache.loadObjects());
    }

    /** @return what gathering the object gives, if it can be gathered */
    public Optional<SkillResourceDefinition> resource(int objectId) {
        return Optional.ofNullable(resources.get(objectId));
    }

    public Optional<SkillRecipeDefinition> recipe(int recipeId) {
        return Optional.ofNullable(recipes.get(recipeId));
    }

    /** @return the logs that burn, in the cache's order, which is the order they are fed into a fire */
    public List<FireLogDefinition> fireLogs() {
        return fireLogs;
    }

    public Optional<FireLogDefinition> fireLog(int itemId) {
        return fireLogs.stream().filter(log -> log.getItemId() == itemId).findFirst();
    }

    public List<SkillToolDefinition> tools(SkillType skill) {
        return tools.getOrDefault(skill, List.of());
    }

    /**
     * @return the word for making a recipe: the first option of the object it is made at, such as "smelt" at a
     * furnace, or the skill's own name for one made anywhere, such as "fletch"
     */
    public String verb(SkillRecipeDefinition recipe) {
        var skill = SkillType.fromCache(recipe.getSkill()).getDisplayName().toLowerCase(Locale.ROOT);
        return recipe.getStationObjectId() < 0 ? skill : verbs.getOrDefault(recipe.getStationObjectId(), skill);
    }
}
