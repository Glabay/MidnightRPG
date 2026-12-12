package dev.midnightcoder.server.account;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class LoginGuardTest {
    private static final long SECOND = 1_000_000_000L;
    private static final int ATTEMPTS = 10;
    private final LoginGuard guard = new LoginGuard(ATTEMPTS);
    private final InetAddress home = InetAddress.getLoopbackAddress();

    @Test
    @DisplayName("one address gets ten attempts a minute")
    void perAddress() throws Exception {
        for (var i = 0; i < ATTEMPTS; i++) {
            assertNull(guard.attempt(home, "player" + i, i * SECOND));
        }
        assertEquals(LoginGuard.TOO_MANY_ATTEMPTS, guard.attempt(home, "another", 20 * SECOND));
        assertNull(guard.attempt(InetAddress.getByName("10.0.0.2"), "another", 20 * SECOND), "other addresses are separate");
        assertNull(guard.attempt(home, "another", 61 * SECOND), "the oldest attempts age out");
    }

    @Test
    @DisplayName("five wrong passwords lock the account for five minutes, whoever tries next")
    void lock() throws Exception {
        for (var i = 0; i < LoginGuard.WRONG_PASSWORDS_BEFORE_LOCK; i++) {
            guard.wrongPassword("zezima", i * SECOND);
        }
        var elsewhere = InetAddress.getByName("10.0.0.2");
        assertEquals(LoginGuard.LOCKED, guard.attempt(elsewhere, "zezima", 10 * SECOND));
        assertNull(guard.attempt(elsewhere, "someone else", 10 * SECOND));
        assertNull(guard.attempt(elsewhere, "zezima", 5 * 60 * SECOND + 10 * SECOND), "the lock ends");
    }

    @Test
    @DisplayName("a right password clears the wrong ones before it")
    void successClears() {
        for (var i = 0; i < LoginGuard.WRONG_PASSWORDS_BEFORE_LOCK - 1; i++) {
            guard.wrongPassword("zezima", 0);
        }
        guard.loggedIn(1, "zezima");
        guard.loggedOut(1);
        guard.wrongPassword("zezima", 0);
        assertNull(guard.attempt(home, "zezima", SECOND));
    }

    @Test
    @DisplayName("an account can be logged in once at a time")
    void oneSession() {
        assertTrue(guard.loggedIn(7, "zezima"));
        assertFalse(guard.loggedIn(7, "zezima"));
        guard.loggedOut(7);
        assertTrue(guard.loggedIn(7, "zezima"));
    }
}
