package dev.midnightcoder.rpg.ui.interfaces;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests which lines the chat box keeps.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
@DisplayName("ChatHUD")
class ChatHUDTest {

    @Test
    @DisplayName("keeps the six newest lines, oldest first")
    void keepsNewestLines() {
        var chat = new ChatHUD();
        for (var i = 1; i <= 8; i++) {
            chat.addMessage("line " + i);
        }
        assertEquals(List.of("line 3", "line 4", "line 5", "line 6", "line 7", "line 8"), chat.getMessages());
    }
}
