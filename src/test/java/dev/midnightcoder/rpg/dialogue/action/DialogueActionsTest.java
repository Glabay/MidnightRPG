package dev.midnightcoder.rpg.dialogue.action;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for looking up the game actions dialogues may run.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("DialogueActions Tests")
class DialogueActionsTest {

    @Test
    @DisplayName("knows the bank action, ignoring stray spaces")
    void knowsOpenBank() {
        assertTrue(DialogueActions.exists("open_bank"));
        assertTrue(DialogueActions.exists(" open_bank "));
    }

    @Test
    @DisplayName("knows the shop action, which does nothing without a shopkeeper")
    void knowsOpenShop() {
        assertTrue(DialogueActions.exists("open_shop"));
        assertDoesNotThrow(() -> DialogueActions.run("open_shop", null, null, null));
    }

    @Test
    @DisplayName("rejects names no action has")
    void unknown() {
        assertFalse(DialogueActions.exists("open_vault"));
        assertFalse(DialogueActions.exists(null));
        assertThrows(IllegalArgumentException.class, () -> DialogueActions.run("open_vault", null, null, null));
    }
}
