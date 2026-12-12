package dev.midnightcoder.rpg.entity.ground;

import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for what a left click on a {@link GroundItem} does.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("GroundItem Tests")
class GroundItemTest {

    private static GroundItem withActions(String... actions) {
        var definition = new ItemDefinition(1);
        System.arraycopy(actions, 0, definition.getGroundActions(), 0, actions.length);
        return GroundItem.of(new Item(definition, 1));
    }

    @Test
    @DisplayName("left click picks the item up")
    void pickUpFirst() {
        assertEquals("Pick-up", withActions("Pick-up", "", "", "", "Examine").getDefaultOption().orElseThrow());
    }

    @Test
    @DisplayName("skips blank slots to the first real option")
    void skipsBlanks() {
        assertEquals("Examine", withActions("", "", "", "", "Examine").getDefaultOption().orElseThrow());
    }
}
