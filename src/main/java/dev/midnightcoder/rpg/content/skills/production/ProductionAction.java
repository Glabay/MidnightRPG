package dev.midnightcoder.rpg.content.skills.production;

import dev.midnightcoder.rpg.content.tutorial.TutorialEvent;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.content.skills.SkillingAction;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.inventory.Inventory;
import dev.midnightcoder.rpg.item.Item;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntFunction;

/**
 * Makes one recipe over and over (cooking, smelting, smithing, fletching, crafting) until the player runs out of
 * ingredients, moves away from the station, or does something else.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ProductionAction extends SkillingAction {
    static final int CYCLE_TICKS = 4;

    /** Where the recipe is made; {@code null} for recipes made anywhere. */
    private final GameObject station;
    private final SkillRecipeDefinition recipe;
    private final SkillType skillType;
    private final String verb;

    public ProductionAction(Player player, GameObject station, SkillRecipeDefinition recipe, String verb, GameScreen gameScreen) {
        super(player, gameScreen);
        this.station = station;
        this.recipe = recipe;
        this.skillType = SkillType.fromCache(recipe.getSkill());
        this.verb = verb.toLowerCase();
    }

    /**
     * Recipes with a fail item succeed half the time at the required level, rising evenly to always at the no-fail level.
     */
    static double successChance(int level, SkillRecipeDefinition recipe) {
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
    static List<SkillRecipeDefinition> offerable(List<SkillRecipeDefinition> recipes, Inventory inventory) {
        return recipes.stream()
            .filter(recipe -> inventory.contains(recipe.getInputItemId(), 1))
            .filter(recipe -> recipe.getSecondaryItemId() < 0 || inventory.contains(recipe.getSecondaryItemId(), 1))
            .toList();
    }

    /**
     * @return why the recipe can't be made right now, or empty if it can
     */
    static Optional<String> missingRequirement(SkillRecipeDefinition recipe, Inventory inventory, int level,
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

    @Override
    protected boolean canContinue() {
        return station == null || isNear(station);
    }

    @Override
    protected boolean canStart() {
        var problem = missingRequirement(recipe, player.getBackpack(), getLevel(skillType), verb, this::itemName);
        problem.ifPresent(player::sendMessage);
        return problem.isEmpty();
    }

    @Override
    protected boolean performCycle() {
        if (missingRequirement(recipe, player.getBackpack(), getLevel(skillType), verb, this::itemName).isPresent()) {
            player.sendMessage("You have run out of materials.");
            return false;
        }
        var succeeded = ThreadLocalRandom.current().nextDouble() < successChance(getLevel(skillType), recipe);
        var result = succeeded
            ? Item.of(recipe.getOutputItemId(), recipe.getOutputAmount())
            : Item.of(recipe.getFailItemId());

        if (!exchangeIngredients(result)) {
            player.sendMessage("Your backpack is too full to hold any more.");
            return false;
        }
        var inputName = itemName(recipe.getInputItemId());
        if (succeeded) {
            player.getSkillSet().getSkill(skillType).addExp(recipe.getExperience());
            player.sendMessage("You %s the %s.".formatted(verb, inputName));
            reportToTutorial(new TutorialEvent.Made(recipe.getOutputItemId()));
        }
        else {
            player.sendMessage("You fail to %s the %s.".formatted(verb, inputName));
        }
        return true;
    }

    /**
     * Swaps ingredients for the result, putting the ingredients back if the result does not fit.
     */
    private boolean exchangeIngredients(Item result) {
        var backpack = player.getBackpack();
        backpack.remove(recipe.getInputItemId(), recipe.getInputAmount());
        if (recipe.getSecondaryItemId() >= 0) {
            backpack.remove(recipe.getSecondaryItemId(), recipe.getSecondaryAmount());
        }
        if (backpack.add(result)) {
            return true;
        }
        backpack.add(Item.of(recipe.getInputItemId(), recipe.getInputAmount()));
        if (recipe.getSecondaryItemId() >= 0) {
            backpack.add(Item.of(recipe.getSecondaryItemId(), recipe.getSecondaryAmount()));
        }
        return false;
    }

    @Override
    protected int getCycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    public int getIconItemId() {
        return recipe.getOutputItemId();
    }
}
