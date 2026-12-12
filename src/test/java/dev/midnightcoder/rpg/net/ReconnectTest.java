package dev.midnightcoder.rpg.net;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for taking the character back after the connection drops.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Reconnect")
class ReconnectTest {
    private static final byte[] TOKEN = {1, 2, 3};
    private static final long WINDOW = Reconnect.WINDOW.toNanos();

    private final Reconnect reconnect = new Reconnect();

    @Test
    @DisplayName("the token is sent once, as soon as a connection is ready, and the answer ends the attempt")
    void sendsOnce() {
        assertEquals(Optional.empty(), reconnect.due(true, 0), "nothing dropped yet");
        reconnect.dropped(TOKEN, 0);
        assertTrue(reconnect.active());
        assertEquals(Optional.empty(), reconnect.due(false, 1));
        assertArrayEquals(TOKEN, reconnect.due(true, 2).orElseThrow());
        assertTrue(reconnect.sent());
        assertEquals(Optional.empty(), reconnect.due(true, 3));
        assertFalse(reconnect.expired(WINDOW + 1), "an answer is awaited, however late");

        reconnect.finish();
        assertFalse(reconnect.active());
    }

    @Test
    @DisplayName("with no connection before the window closes, the attempt ends once")
    void expires() {
        reconnect.dropped(TOKEN, 0);
        assertFalse(reconnect.expired(WINDOW - 1));
        assertTrue(reconnect.expired(WINDOW));
        assertFalse(reconnect.expired(WINDOW + 1));
        assertEquals(Optional.empty(), reconnect.due(true, WINDOW + 2));
    }
}
