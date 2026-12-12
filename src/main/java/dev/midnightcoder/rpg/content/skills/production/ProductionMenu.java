package dev.midnightcoder.rpg.content.skills.production;

import dev.midnightcoder.shared.skill.Recipes;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.GameContext;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.List;
import java.util.Optional;

/**
 * Starts making something from a set of recipes: straight away when only one fits what the player carries,
 * otherwise by letting them pick from the make menu.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ProductionMenu {

    private ProductionMenu() {
    }

    /**
     * @param station where the recipes are made, or {@code null} for recipes made anywhere
     * @param verb    the option the player chose, such as "Smith" or "Fletch"
     */
    public static void open(Player player, GameObject station, List<SkillRecipeDefinition> recipes, String verb, GameContext context) {
        var choices = Recipes.offerable(recipes, player.getBackpack());
        if (choices.isEmpty()) {
            player.sendMessage("You have nothing to %s here.".formatted(verb.toLowerCase()));
            return;
        }
        if (choices.size() == 1) {
            make(player, station, choices.getFirst(), verb, context);
            return;
        }
        player.getInterfaces().offerMake(verb, choices, recipe -> make(player, station, recipe, verb, context));
    }

    /** Makes the recipe, asking the server to when it runs skilling. */
    private static void make(Player player, GameObject station, SkillRecipeDefinition recipe, String verb, GameContext context) {
        var server = player.serverSkilling();
        if (server.isEmpty()) {
            player.startSkilling(new ProductionAction(player, station, recipe, verb, context));
            return;
        }
        var tile = Optional.ofNullable(station).map(object -> new TilePoint(object.getPosition().getX(), object.getPosition().getY()));
        server.get().make(recipe.getId(), tile);
    }
}
