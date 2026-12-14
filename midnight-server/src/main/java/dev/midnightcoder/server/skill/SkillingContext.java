package dev.midnightcoder.server.skill;

import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.server.item.ItemDefinitions;
import dev.midnightcoder.server.object.ObjectRules;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.Item;
import dev.midnightcoder.shared.skill.SkillChecks;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.world.TilePoint;

import java.util.*;

/**
 * What every skilling action works with: the players, the cache's skilling and item data, the objects that come and
 * go, and the dice.
 *
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record SkillingContext<K>(
    SkillingRules.Players<K> players,
    SkillingDefinitions definitions,
    ItemDefinitions items,
    ObjectRules<K> objects,
    Random random
) {
    /** How close the player must stand to what they work at: within two tiles of its top-left one, as in the game. */
    private static final int REACH_SQUARED = 2 * 2;

    int level(K key, SkillType skill) {
        return players.level(key, skill);
    }

    Backpack backpack(K key) {
        return players.items(key)
            .map(owned -> owned.backpack())
            .orElseGet(Backpack::new);
    }

    /** @return the best tool for the skill that the player wears or carries and has the level to use */
    Optional<SkillToolDefinition> bestTool(K key, SkillType skill) {
        var carried = new ArrayList<Item>();
        players.items(key)
            .ifPresent(owned -> {
                Arrays.stream(owned.backpack()
                                  .getItems())
                    .filter(Objects::nonNull)
                    .forEach(carried::add);
                carried.addAll(owned.equipment()
                                   .getEquippedItems()
                                   .values());
            });
        return SkillChecks.findBestTool(definitions.tools(skill), carried, level(key, skill));
    }

    String itemName(int itemId) {
        return items.definition(itemId)
            .map(item -> item.getName()
                .toLowerCase(Locale.ROOT))
            .orElse("item");
    }

    Optional<Item> item(int itemId, int amount) {
        return items.stack(itemId, amount);
    }

    static boolean near(TilePoint player, TilePoint object) {
        var dx = player.x() - object.x();
        var dy = player.y() - object.y();
        return dx * dx + dy * dy <= REACH_SQUARED;
    }
}
