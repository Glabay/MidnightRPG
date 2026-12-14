package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.server.world.Presence;
import dev.midnightcoder.server.world.ServerRegion;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.skill.Recipes;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.Optional;

/**
 * Making a recipe, at the object it is made at or anywhere, again and again while the ingredients last.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class Production<K> extends Activity<K> {
    static final int CYCLE_TICKS = 4;

    private final ServerRegion region;
    /** Where the recipe is made; {@code null} for a recipe made anywhere. */
    private final TilePoint station;
    private final SkillRecipeDefinition recipe;
    private final SkillType skill;
    private final String verb;

    Production(K key, SkillingContext<K> context, ServerRegion region, TilePoint station, SkillRecipeDefinition recipe) {
        super(key, context);
        this.region = region;
        this.station = station;
        this.recipe = recipe;
        this.skill = SkillType.fromCache(recipe.getSkill());
        this.verb = context.definitions()
            .verb(recipe);
    }

    @Override
    protected boolean canStart(Presence presence) {
        var problem = missing();
        problem.ifPresent(this::message);
        return problem.isEmpty();
    }

    @Override
    protected boolean canContinue(Presence presence) {
        return station == null || presence.region() == region && SkillingContext.near(presence.tile(), station) && context.objects()
            .objectAt(region, station)
            .equals(Optional.of(recipe.getStationObjectId()));
    }

    @Override
    protected boolean performCycle(Presence presence) {
        if (missing().isPresent()) {
            message("You have run out of materials.");
            return false;
        }
        var succeeded = context.random()
                            .nextDouble() < Recipes.successChance(context.level(key, skill), recipe);
        var result = succeeded
            ? context.item(recipe.getOutputItemId(), recipe.getOutputAmount())
            : context.item(recipe.getFailItemId(), 1);
        if (result.isEmpty() || ! exchangeIngredients(result.get())) {
            message("Your backpack is too full to hold any more.");
            return false;
        }
        var inputName = context.itemName(recipe.getInputItemId());
        if (succeeded) {
            context.players()
                .addExperience(key, skill, recipe.getExperience());
            message("You %s the %s.".formatted(verb, inputName));
            context.players()
                .done(key, new ServerPacket.SkillDone(ServerPacket.SkillDoneKind.MADE, recipe.getOutputItemId()));
        }
        else {
            message("You fail to %s the %s.".formatted(verb, inputName));
        }
        return true;
    }

    private Optional<String> missing() {
        return Recipes.missingRequirement(recipe, context.backpack(key), context.level(key, skill), verb, context::itemName);
    }

    /** Swaps the ingredients for the result, putting them back if the result does not fit. */
    private boolean exchangeIngredients(Item result) {
        var backpack = context.backpack(key);
        backpack.remove(recipe.getInputItemId(), recipe.getInputAmount());
        if (recipe.getSecondaryItemId() >= 0) {
            backpack.remove(recipe.getSecondaryItemId(), recipe.getSecondaryAmount());
        }
        if (backpack.add(result)) {
            return true;
        }
        context.item(recipe.getInputItemId(), recipe.getInputAmount())
            .ifPresent(backpack::add);
        if (recipe.getSecondaryItemId() >= 0) {
            context.item(recipe.getSecondaryItemId(), recipe.getSecondaryAmount())
                .ifPresent(backpack::add);
        }
        return false;
    }

    @Override
    protected int cycleTicks() {
        return CYCLE_TICKS;
    }

    @Override
    protected int iconItemId() {
        return recipe.getOutputItemId();
    }
}
