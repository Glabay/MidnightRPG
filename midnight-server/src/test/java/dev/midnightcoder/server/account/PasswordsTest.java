package dev.midnightcoder.server.account;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
class PasswordsTest {
    private static final int ITERATIONS = 1000;

    @Test
    @DisplayName("a password matches its own hash and nothing else does")
    void hashAndCheck() {
        var salt = Passwords.newSalt();
        var hash = Passwords.hash("correct horse", salt, ITERATIONS);
        assertTrue(Passwords.matches("correct horse", salt, ITERATIONS, hash));
        assertFalse(Passwords.matches("correct hors", salt, ITERATIONS, hash));
        assertFalse(Passwords.matches("Correct horse", salt, ITERATIONS, hash));
        assertFalse(Passwords.matches("correct horse", salt, ITERATIONS + 1, hash), "the round count is part of the hash");
    }

    @Test
    @DisplayName("each account's salt makes the same password hash differently")
    void salted() {
        var first = Passwords.newSalt();
        var second = Passwords.newSalt();
        assertFalse(Arrays.equals(first, second));
        assertFalse(Arrays.equals(Passwords.hash("same", first, ITERATIONS), Passwords.hash("same", second, ITERATIONS)));
    }

    @Test
    @DisplayName("new passwords need 8 to 64 characters, counting letters outside English as one each")
    void lengthRules() {
        assertNotNull(Passwords.problemWith("short"));
        assertNull(Passwords.problemWith("eight ch"));
        assertNull(Passwords.problemWith("ü".repeat(64)));
        assertNotNull(Passwords.problemWith("x".repeat(65)));
    }
}
