package dev.midnightcoder.rpg.item;

import dev.midnightcoder.shared.item.EquipmentSlot;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.rpg.content.skills.firemaking.FiremakingAction;
import dev.midnightcoder.rpg.content.skills.production.ProductionMenu;
import dev.midnightcoder.rpg.entity.mob.player.Player;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.rpg.entity.ground.GroundItem;
import dev.midnightcoder.rpg.GameContext;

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
    private final GameContext context;

    public ItemOptionHandler(GameContext context) {
        this.context = context;
    }

    public void handleBackpackOption(Player player, int slot, String option) {
        var item = player.getBackpack().getItemFromSlot(slot);
        if (item == null) {
            return;
        }
        switch (option.strip().toLowerCase(Locale.ROOT)) {
            case "wield", "wear", "equip" -> player.equipFromBackpack(slot);
            case "eat", "drink", "consume" -> player.consume(slot, option.strip());
            case "drop" -> drop(player, slot);
            case "light" -> light(player, slot, item);
            case "fletch" -> make(player, item, SkillType.FLETCHING, option.strip());
            case "craft" -> make(player, item, SkillType.CRAFTING, option.strip());
            case "examine" -> examine(player, item);
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }

    public void handleEquipmentOption(Player player, EquipmentSlot slot, String option) {
        var item = player.getEquipment().getEquippedItem(slot);
        if (item == null) {
            return;
        }
        switch (option.strip().toLowerCase(Locale.ROOT)) {
            case "remove", "unequip" -> player.unequip(slot);
            case "examine" -> examine(player, item);
            default -> player.sendMessage("Nothing interesting happens.");
        }
    }

    private void make(Player player, Item item, SkillType skill, String verb) {
        var recipes = context.getGameServices().cacheReader().getRecipesUsing(item.getId(), skill.name());
        ProductionMenu.open(player, null, recipes, verb, context);
    }

    private void light(Player player, int slot, Item item) {
        var server = player.serverSkilling();
        if (server.isPresent()) {
            server.get().light(slot, item.getId());
            return;
        }
        context.getGameServices().cacheReader().getFireLog(item.getId()).ifPresentOrElse(
            log -> player.startSkilling(new FiremakingAction(player, log, context)),
            () -> player.sendMessage("Nothing interesting happens.")
        );
    }

    private void drop(Player player, int slot) {
        var server = player.serverItems();
        if (server.isPresent()) {
            server.get().drop(slot, player.getBackpack().getItemFromSlot(slot).getId());
            return;
        }
        var item = player.getBackpack().removeFromSlot(slot);
        var tile = player.getTilePosition();
        context.getGameServices().groundItemManager().addGroundItem(
            GroundItem.of(item)
                .withOwner(player)
                .onMap(player.getCurrentMap())
                .at(tile)
        );
    }

    private void examine(Player player, Item item) {
        player.getInterfaces().showInfo(item.getDefinition().getName(), item.getItemDescription());
    }
}
