package dev.midnightcoder.server.net;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for how many connections one address may have open.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Connection limit")
class ConnectionLimitTest {

    @Test
    @DisplayName("an address gets its limit, the next is refused, and a closed connection frees a place")
    void perAddress() throws Exception {
        var limit = new ConnectionLimit(2);
        var home = InetAddress.getByName("10.0.0.1");
        var other = InetAddress.getByName("10.0.0.2");
        assertTrue(limit.take(home));
        assertTrue(limit.take(home));
        assertFalse(limit.take(home));
        assertTrue(limit.take(other), "another address has its own count");

        limit.release(home);
        assertEquals(1, limit.openFrom(home));
        assertTrue(limit.take(home));
        limit.release(other);
        assertEquals(0, limit.openFrom(other));
    }
}
