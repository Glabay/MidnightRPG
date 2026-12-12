package dev.midnightcoder.rpg.content.skills.firemaking;

import dev.midnightcoder.cache.model.FireLogDefinition;
import dev.midnightcoder.cache.model.ItemDefinition;
import dev.midnightcoder.shared.inventory.container.Backpack;
import dev.midnightcoder.shared.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for which log {@link AddLogsAction} feeds into a fire.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("AddLogsAction Tests")
class AddLogsActionTest {
    private static final int LOGS = 10;
    private static final int OAK_LOGS = 21;

    private static FireLogDefinition log(int itemId, int levelRequired) {
        var log = new FireLogDefinition(itemId);
        log.setItemId(itemId);
        log.setLevelRequired(levelRequired);
        return log;
    }

    private final List<FireLogDefinition> logs = List.of(log(LOGS, 1), log(OAK_LOGS, 15));

    private static Backpack carrying(int... itemIds) {
        var backpack = new Backpack();
        for (var itemId : itemIds) {
            backpack.add(new Item(new ItemDefinition(itemId), 1));
        }
        return backpack;
    }

    @Test
    @DisplayName("skips logs the player is not carrying")
    void skipsMissingLogs() {
        assertEquals(OAK_LOGS, AddLogsAction.findLog(logs, carrying(OAK_LOGS), 20).orElseThrow().getItemId());
    }

    @Test
    @DisplayName("skips logs above the player's level")
    void skipsLogsAboveLevel() {
        assertTrue(AddLogsAction.findLog(logs, carrying(OAK_LOGS), 14).isEmpty());
        assertEquals(LOGS, AddLogsAction.findLog(logs, carrying(LOGS, OAK_LOGS), 14).orElseThrow().getItemId());
    }

    @Test
    @DisplayName("finds nothing in a backpack without logs")
    void nothingWithoutLogs() {
        assertTrue(AddLogsAction.findLog(logs, carrying(24), 99).isEmpty());
    }
}
