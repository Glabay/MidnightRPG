package dev.midnightcoder.rpg.content.skills.production;

import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.rpg.entity.object.GameObject;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.List;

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
    public static void open(Player player, GameObject station, List<SkillRecipeDefinition> recipes, String verb, GameScreen gameScreen) {
        var choices = ProductionAction.offerable(recipes, player.getBackpack());
        if (choices.isEmpty()) {
            player.sendMessage("You have nothing to %s here.".formatted(verb.toLowerCase()));
            return;
        }
        if (choices.size() == 1) {
            player.startSkilling(new ProductionAction(player, station, choices.getFirst(), verb, gameScreen));
            return;
        }
        gameScreen.getMakeMenuHUD().open(verb, choices,
            recipe -> player.startSkilling(new ProductionAction(player, station, recipe, verb, gameScreen)));
    }
}
