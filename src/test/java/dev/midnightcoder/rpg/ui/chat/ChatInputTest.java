package dev.midnightcoder.rpg.ui.chat;

import dev.midnightcoder.shared.chat.ChatText;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the line typed into the chat box.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Chat input")
class ChatInputTest {
    private final ChatInput input = new ChatInput();

    @Test
    @DisplayName("typing stops at the longest message the server takes")
    void staysWithinTheLimit() {
        input.type("a".repeat(ChatText.MAX_CHARS - 1));
        input.type("bcd");
        assertEquals("a".repeat(ChatText.MAX_CHARS - 1) + "b", input.text());
    }

    @Test
    @DisplayName("backspace takes off a whole character, even one outside the basic plane")
    void backspace() {
        input.type("hi\uD83D\uDE00");
        input.backspace();
        assertEquals("hi", input.text());
        input.backspace();
        input.backspace();
        input.backspace();
        assertEquals("", input.text());
    }

    @Test
    @DisplayName("sending gives the line cleaned and empties it; a blank line sends nothing")
    void submit() {
        input.type("  hello  ");
        assertEquals(Optional.of("hello"), input.submit());
        assertEquals("", input.text());
        input.type("   ");
        assertEquals(Optional.empty(), input.submit());
    }
}
