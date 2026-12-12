package dev.midnightcoder.server.chat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for how fast a player may chat.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Chat limit")
class ChatLimitTest {
    private static final long SECOND = ChatLimit.INTERVAL_NANOS;
    /** Any start time: the game loop's clock can be anywhere, even below zero. */
    private static final long START = -5 * SECOND;

    @Test
    @DisplayName("a burst of three goes through, then one a second")
    void burstThenSteady() {
        var limit = new ChatLimit();
        assertTrue(limit.allow(START));
        assertTrue(limit.allow(START));
        assertTrue(limit.allow(START));
        assertFalse(limit.allow(START + SECOND / 2), "the burst is used up");
        assertTrue(limit.allow(START + SECOND));
        assertFalse(limit.allow(START + SECOND + 1));
    }

    @Test
    @DisplayName("a quiet spell earns the burst back, and no more")
    void quietSpell() {
        var limit = new ChatLimit();
        for (var sent = 0; sent < 3; sent++) {
            limit.allow(START);
        }
        var later = START + 60 * SECOND;
        assertTrue(limit.allow(later));
        assertTrue(limit.allow(later));
        assertTrue(limit.allow(later));
        assertFalse(limit.allow(later));
    }
}
