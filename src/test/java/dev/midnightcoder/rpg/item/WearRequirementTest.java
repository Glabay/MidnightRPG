package dev.midnightcoder.rpg.item;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.rpg.entity.skill.SkillType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link WearRequirement}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("WearRequirement Tests")
class WearRequirementTest {

    private static ItemDefinition needing(String skill, int level) {
        var definition = new ItemDefinition(64);
        definition.setRequiredSkill(skill);
        definition.setRequiredLevel(level);
        return definition;
    }

    @Test
    @DisplayName("anyone can wear an item with no requirement")
    void noRequirement() {
        assertTrue(WearRequirement.missing(new ItemDefinition(1), _ -> 1).isEmpty());
    }

    @Test
    @DisplayName("checks the level in the item's skill only")
    void checksNamedSkill() {
        var platebody = needing("DEFENCE", 10);
        assertEquals("You need a Defence level of 10 to equip that.",
            WearRequirement.missing(platebody, skill -> skill == SkillType.ATTACK ? 99 : 9).orElseThrow());
        assertTrue(WearRequirement.missing(platebody, skill -> skill == SkillType.DEFENCE ? 10 : 1).isEmpty());
    }

    @Test
    @DisplayName("a skill name the game doesn't know is an error, not a free pass")
    void unknownSkill() {
        assertThrows(IllegalStateException.class, () -> WearRequirement.missing(needing("SAILING", 5), _ -> 99));
    }
}
