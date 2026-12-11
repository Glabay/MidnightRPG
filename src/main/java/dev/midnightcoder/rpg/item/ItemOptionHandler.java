package dev.midnightcoder.rpg.item;

import dev.midnightcoder.rpg.content.skills.firemaking.FiremakingAction;
import dev.midnightcoder.rpg.content.skills.production.ProductionMenu;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.scene.impl.GameScreen;

import java.util.Locale;

/**
 * Carries out the options a player picks on items in their backpack and equipment, by the option text in the cache.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class ItemOptionHandler {
    private final GameScreen gameScreen;

    public ItemOptionHandler(GameScreen gameScreen) {
        this.gameScreen = gameScreen;
    }

    public void handleBackpackOption(int slot, String option) {
        var player = gameScreen.getPlayer();
        var item = player.getBackpack().getItemFromSlot(slot);
        if (item == null) {
            return;
        }
        switch (option.strip().toLowerCase(Locale.ROOT)) {
            case "wield", "wear", "equip" -> player.equipFromBackpack(slot);
            case "eat", "drink", "consume" -> player.consume(slot, option.strip());
            case "drop" -> drop(slot);
            case "light" -> light(item);
            case "fletch" -> make(item, SkillType.FLETCHING, option.strip());
            case "craft" -> make(item, SkillType.CRAFTING, option.strip());
            case "examine" -> examine(item);
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }

    public void handleEquipmentOption(EquipmentSlot slot, String option) {
        var player = gameScreen.getPlayer();
        var item = player.getEquipment().getEquippedItem(slot);
        if (item == null) {
            return;
        }
        switch (option.strip().toLowerCase(Locale.ROOT)) {
            case "remove", "unequip" -> player.unequip(slot);
            case "examine" -> examine(item);
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }

    private void make(Item item, SkillType skill, String verb) {
        var recipes = gameScreen.getGameServices().cacheReader().getRecipesUsing(item.getId(), skill.name());
        ProductionMenu.open(gameScreen.getPlayer(), null, recipes, verb, gameScreen);
    }

    private void light(Item item) {
        var player = gameScreen.getPlayer();
        gameScreen.getGameServices().cacheReader().getFireLog(item.getId()).ifPresentOrElse(
            log -> player.startSkilling(new FiremakingAction(player, log, gameScreen)),
            () -> player.sendMessage("Nothing interesting happens.")
        );
    }

    private void drop(int slot) {
        var player = gameScreen.getPlayer();
        var item = player.getBackpack().removeFromSlot(slot);
        var tile = player.getTilePosition();
        gameScreen.getGameServices().groundItemManager().addGroundItem(
            GroundItem.of(item)
                .withOwner(player)
                .onMap(player.getCurrentMap())
                .at(tile)
        );
    }

    private void examine(Item item) {
        gameScreen.getDialogueInterface()
            .sendInfoInter(item.getDefinition().getName(), item.getItemDescription());
    }
}
