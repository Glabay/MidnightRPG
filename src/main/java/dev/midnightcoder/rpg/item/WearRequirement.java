package dev.midnightcoder.rpg.item;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.rpg.entity.skill.SkillType;

import java.util.Optional;
import java.util.function.ToIntFunction;

/**
 * The skill level an item asks for before it can be worn or wielded, as set in the cache.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class WearRequirement {

    private WearRequirement() {
    }

    /**
     * @param levels the wearer's current level in each skill
     * @return the message to show when the wearer's level is too low, or empty if they may equip it
     */
    public static Optional<String> missing(ItemDefinition definition, ToIntFunction<SkillType> levels) {
        if (definition.getRequiredSkill().isBlank()) {
            return Optional.empty();
        }
        var skill = SkillType.fromCache(definition.getRequiredSkill());
        if (levels.applyAsInt(skill) >= definition.getRequiredLevel()) {
            return Optional.empty();
        }
        return Optional.of("You need a %s level of %d to equip that.".formatted(skill.getDisplayName(), definition.getRequiredLevel()));
    }
}
