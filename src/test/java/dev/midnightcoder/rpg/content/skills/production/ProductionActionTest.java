package dev.midnightcoder.rpg.content.skills.production;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.cache.model.SkillRecipeDefinition;
import dev.midnightcoder.shared.skill.SkillType;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the cache-driven recipe logic in {@link ProductionAction}.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("ProductionAction Tests")
class ProductionActionTest {
    private static final int RAW_FISH = 24;
    private static final int COOKED_FISH = 25;
    private static final int BURNT_FISH = 26;

    private static SkillRecipeDefinition cookFish(int levelRequired, int noFailLevel) {
        var recipe = new SkillRecipeDefinition(0);
        recipe.setSkill("COOKING");
        recipe.setInputItemId(RAW_FISH);
        recipe.setOutputItemId(COOKED_FISH);
        recipe.setFailItemId(BURNT_FISH);
        recipe.setLevelRequired(levelRequired);
        recipe.setNoFailLevel(noFailLevel);
        return recipe;
    }

    private static Backpack backpackWith(int itemId) {
        var backpack = new Backpack();
        backpack.add(new Item(new ItemDefinition(itemId), 1));
        return backpack;
    }

    @Nested
    @DisplayName("Success chance")
    class SuccessChance {

        @Test
        @DisplayName("rises from even at the requirement to certain at the no-fail level")
        void scalesBetweenRequirementAndNoFail() {
            var recipe = cookFish(1, 21);
            assertEquals(0.5, ProductionAction.successChance(1, recipe), 1e-9);
            assertEquals(0.75, ProductionAction.successChance(11, recipe), 1e-9);
            assertEquals(1.0, ProductionAction.successChance(21, recipe), 1e-9);
            assertEquals(1.0, ProductionAction.successChance(60, recipe), 1e-9);
        }

        @Test
        @DisplayName("never fails a recipe with no fail item")
        void noFailItemAlwaysSucceeds() {
            var recipe = cookFish(10, 50);
            recipe.setFailItemId(-1);
            assertEquals(1.0, ProductionAction.successChance(10, recipe), 1e-9);
        }

        @Test
        @DisplayName("is zero below the requirement")
        void zeroBelowRequirement() {
            assertEquals(0.0, ProductionAction.successChance(4, cookFish(5, 20)), 1e-9);
        }
    }

    @Nested
    @DisplayName("Offering recipes")
    class Offerable {

        @Test
        @DisplayName("offers recipes whose ingredients the player carries, even short of the full amount")
        void offersCarriedIngredients() {
            var platebody = cookFish(1, 1);
            platebody.setInputAmount(5);
            assertEquals(1, ProductionAction.offerable(List.of(platebody), backpackWith(RAW_FISH)).size());
            assertTrue(ProductionAction.offerable(List.of(platebody), backpackWith(COOKED_FISH)).isEmpty());
        }

        @Test
        @DisplayName("needs some of the secondary ingredient when the recipe has one")
        void needsSecondary() {
            var bronze = new SkillRecipeDefinition(1);
            bronze.setSkill("BLACKSMITH");
            bronze.setInputItemId(12);
            bronze.setSecondaryItemId(13);
            bronze.setOutputItemId(17);
            var backpack = backpackWith(12);
            assertTrue(ProductionAction.offerable(List.of(bronze), backpack).isEmpty());
            backpack.add(new Item(new ItemDefinition(13), 1));
            assertEquals(1, ProductionAction.offerable(List.of(bronze), backpack).size());
        }
    }

    @Nested
    @DisplayName("Requirements")
    class Requirements {
        private static final int HAMMER = 38;
        private static final int BAR = 17;

        private static SkillRecipeDefinition platebody() {
            var recipe = new SkillRecipeDefinition(0);
            recipe.setSkill("BLACKSMITH");
            recipe.setInputItemId(BAR);
            recipe.setInputAmount(5);
            recipe.setOutputItemId(59);
            recipe.setToolItemId(HAMMER);
            recipe.setLevelRequired(14);
            return recipe;
        }

        private static Backpack bars(int count, boolean hammer) {
            var backpack = new Backpack();
            for (var i = 0; i < count; i++) {
                backpack.add(new Item(new ItemDefinition(BAR), 1));
            }
            if (hammer) {
                backpack.add(new Item(new ItemDefinition(HAMMER), 1));
            }
            return backpack;
        }

        private static String problem(Backpack backpack, int level) {
            return ProductionAction.missingRequirement(platebody(), backpack, level, "smith", id -> "item" + id).orElse("");
        }

        @Test
        @DisplayName("checks level first")
        void levelFirst() {
            assertEquals("You need a Blacksmith level of 14 to smith that.", problem(bars(0, false), 13));
        }

        @Test
        @DisplayName("needs the tool, which is not one of the ingredients")
        void needsTool() {
            assertEquals("You need a item38 to smith that.", problem(bars(5, false), 14));
        }

        @Test
        @DisplayName("needs the full input amount")
        void needsFullAmount() {
            assertEquals("You need 5 x item17 to smith that.", problem(bars(4, true), 14));
        }

        @Test
        @DisplayName("is satisfied with level, tool and ingredients")
        void satisfied() {
            assertTrue(ProductionAction.missingRequirement(platebody(), bars(5, true), 20, "smith", id -> "").isEmpty());
        }
    }
}
