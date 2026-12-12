package dev.midnightcoder.shared.skill;

import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.shared.inventory.Inventory;

import java.util.List;
import java.util.Optional;
import java.util.function.IntFunction;

/**
 * The cache-driven rules for making things from a recipe, the same in the game and on the server.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Recipes {

    private Recipes() {
    }

    /**
     * Recipes with a fail item succeed half the time at the required level, rising evenly to always at the no-fail level.
     */
    public static double successChance(int level, SkillRecipeDefinition recipe) {
        if (recipe.getFailItemId() < 0 || level >= recipe.getNoFailLevel()) {
            return 1.0;
        }
        if (level < recipe.getLevelRequired()) {
            return 0.0;
        }
        var span = recipe.getNoFailLevel() - recipe.getLevelRequired();
        return 0.5 + 0.5 * (level - recipe.getLevelRequired()) / span;
    }

    /**
     * Recipes worth offering the player: they carry at least one of each ingredient, even if not enough yet.
     */
    public static List<SkillRecipeDefinition> offerable(List<SkillRecipeDefinition> recipes, Inventory inventory) {
        return recipes.stream()
            .filter(recipe -> inventory.contains(recipe.getInputItemId(), 1))
            .filter(recipe -> recipe.getSecondaryItemId() < 0 || inventory.contains(recipe.getSecondaryItemId(), 1))
            .toList();
    }

    /**
     * @return why the recipe can't be made right now, or empty if it can
     */
    public static Optional<String> missingRequirement(SkillRecipeDefinition recipe, Inventory inventory, int level,
                                               String verb, IntFunction<String> itemNames) {
        if (level < recipe.getLevelRequired()) {
            return Optional.of("You need a %s level of %d to %s that.".formatted(
                SkillType.fromCache(recipe.getSkill()).getDisplayName(), recipe.getLevelRequired(), verb));
        }
        if (recipe.getToolItemId() >= 0 && !inventory.contains(recipe.getToolItemId(), 1)) {
            return Optional.of("You need a %s to %s that.".formatted(itemNames.apply(recipe.getToolItemId()), verb));
        }
        if (!inventory.contains(recipe.getInputItemId(), recipe.getInputAmount())) {
            return Optional.of(needMore(recipe.getInputAmount(), recipe.getInputItemId(), verb, itemNames));
        }
        if (recipe.getSecondaryItemId() >= 0 && !inventory.contains(recipe.getSecondaryItemId(), recipe.getSecondaryAmount())) {
            return Optional.of(needMore(recipe.getSecondaryAmount(), recipe.getSecondaryItemId(), verb, itemNames));
        }
        return Optional.empty();
    }

    private static String needMore(int amount, int itemId, String verb, IntFunction<String> itemNames) {
        return "You need %d x %s to %s that.".formatted(amount, itemNames.apply(itemId), verb);
    }
}
