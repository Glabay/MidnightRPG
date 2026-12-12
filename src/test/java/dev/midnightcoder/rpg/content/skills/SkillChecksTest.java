package dev.midnightcoder.rpg.content.skills;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.SkillToolDefinition;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the shared skill formulas in {@link SkillChecks}, used by gathering and firemaking.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("SkillChecks Tests")
class SkillChecksTest {

    private static SkillToolDefinition tool(int itemId, int power, int levelRequired) {
        var tool = new SkillToolDefinition(itemId);
        tool.setItemId(itemId);
        tool.setSkill("MINING");
        tool.setPower(power);
        tool.setLevelRequired(levelRequired);
        return tool;
    }

    private static Item item(int itemId) {
        return new Item(new ItemDefinition(itemId), 1);
    }

    @Nested
    @DisplayName("Success chance")
    class SuccessChance {

        @Test
        @DisplayName("is a probability for any level, tool and requirement")
        void staysWithinBounds() {
            for (var level = 1; level <= 99; level += 7) {
                for (var power = 1; power <= 3; power++) {
                    var chance = SkillChecks.successChance(level, power, 55);
                    assertTrue(chance > 0.0 && chance < 1.0, "chance was " + chance);
                }
            }
        }

        @Test
        @DisplayName("matching the requirement with the weakest tool is a coin flip")
        void evenAtRequirement() {
            assertEquals(0.5, SkillChecks.successChance(15, 1, 15), 1e-9);
        }

        @Test
        @DisplayName("improves with level and with tool power")
        void improvesWithLevelAndPower() {
            assertTrue(SkillChecks.successChance(20, 1, 15) > SkillChecks.successChance(15, 1, 15));
            assertTrue(SkillChecks.successChance(15, 3, 15) > SkillChecks.successChance(15, 2, 15));
        }

        @Test
        @DisplayName("lighting a log well below your level is nearly certain")
        void outlevelledIsNearlyCertain() {
            assertTrue(SkillChecks.successChance(99, 1, 1) > 0.98);
        }

        @Test
        @DisplayName("treats a zero requirement as level one rather than dividing by zero")
        void zeroRequirementIsSafe() {
            assertEquals(SkillChecks.successChance(5, 1, 1), SkillChecks.successChance(5, 1, 0), 1e-9);
        }
    }

    @Nested
    @DisplayName("Choosing a tool")
    class BestTool {
        private final List<SkillToolDefinition> pickaxes = List.of(tool(7, 1, 1), tool(8, 2, 5), tool(9, 3, 20));

        @Test
        @DisplayName("picks the most powerful carried tool the player can use")
        void picksStrongestUsable() {
            var best = SkillChecks.findBestTool(pickaxes, List.of(item(7), item(8), item(9)), 10);
            assertEquals(8, best.orElseThrow().getItemId());
        }

        @Test
        @DisplayName("ignores tools the player is not carrying")
        void ignoresMissingTools() {
            var best = SkillChecks.findBestTool(pickaxes, List.of(item(7), item(12)), 99);
            assertEquals(7, best.orElseThrow().getItemId());
        }

        @Test
        @DisplayName("finds nothing without a usable tool")
        void emptyWithoutTool() {
            assertTrue(SkillChecks.findBestTool(pickaxes, List.of(item(9)), 10).isEmpty());
        }
    }
}
