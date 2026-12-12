package dev.midnightcoder.server.session;

import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * Tests for the secrets that let a player take back their character.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Resume tokens")
class ResumeTokensTest {
    private final ResumeTokens<String> tokens = new ResumeTokens<>();

    @Test
    @DisplayName("a token finds the player it was given to, until they get a new one or leave")
    void findAndForget() {
        var first = tokens.issue("alice");
        var bob = tokens.issue("bob");
        assertEquals(ServerPacket.ResumeToken.TOKEN_BYTES, first.length);
        assertFalse(Arrays.equals(first, bob), "each token is random");
        assertEquals(Optional.of("alice"), tokens.find(first));

        var second = tokens.issue("alice");
        assertEquals(Optional.empty(), tokens.find(first), "the old token stops working");
        assertEquals(Optional.of("alice"), tokens.find(second));
        tokens.forget("alice");
        assertEquals(Optional.empty(), tokens.find(second));
        assertEquals(Optional.of("bob"), tokens.find(bob));
        assertEquals(Optional.empty(), tokens.find(new byte[3]));
    }
}
