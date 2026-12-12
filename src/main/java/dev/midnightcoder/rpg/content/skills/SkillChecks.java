package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.shared.item.Item;

import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Formulas shared by skills that roll for success with a tool each cycle, such as gathering and firemaking.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class SkillChecks {

    private SkillChecks() {
    }

    /**
     * Chance of success on one attempt: the player's level scaled by tool power, against the level requirement.
     * Meeting the requirement with the weakest tool is a coin flip; higher levels approach certainty.
     */
    public static double successChance(int level, int toolPower, int levelRequired) {
        var ratio = (double) level * toolPower / Math.max(1, levelRequired);
        return ratio / (ratio + 1.0);
    }

    /**
     * The most powerful tool the player carries and has the level to use.
     */
    public static Optional<SkillToolDefinition> findBestTool(List<SkillToolDefinition> tools, Collection<Item> carried, int level) {
        return tools.stream()
            .filter(tool -> tool.getLevelRequired() <= level)
            .filter(tool -> carried.stream().anyMatch(item -> item.getId() == tool.getItemId()))
            .max(Comparator.comparingInt(SkillToolDefinition::getPower));
    }
}
