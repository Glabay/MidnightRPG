package dev.midnightcoder.shared.chat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for what a chat message may be.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Chat text")
class ChatTextTest {

    @Test
    @DisplayName("control and formatting characters and the spaces around the message go")
    void cleans() {
        assertEquals(Optional.of("hello there"), ChatText.clean("  hel\u0007lo\u202E there\n "));
    }

    @Test
    @DisplayName("an empty message, or one over 80 characters, is refused")
    void refuses() {
        assertEquals(Optional.empty(), ChatText.clean(" \t "));
        assertEquals(Optional.of("a".repeat(80)), ChatText.clean("a".repeat(80)));
        assertEquals(Optional.empty(), ChatText.clean("a".repeat(81)));
    }
}
