package dev.midnightcoder.server.session;

import dev.midnightcoder.shared.net.ServerPacket;

import java.security.SecureRandom;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;

/**
 * The secrets that let a player take back their character after the connection drops: one per player in the game,
 * random, and forgotten when that player leaves for good. Tokens are secrets: never log them. Used only on the game
 * thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
final class ResumeTokens<K> {
    private final SecureRandom random = new SecureRandom();
    private final Map<String, K> players = new HashMap<>();
    private final Map<K, String> tokens = new HashMap<>();

    /** @return a new token for the player, in place of any they had */
    byte[] issue(K key) {
        forget(key);
        var token = new byte[ServerPacket.ResumeToken.TOKEN_BYTES];
        random.nextBytes(token);
        var text = HexFormat.of()
            .formatHex(token);
        players.put(text, key);
        tokens.put(key, text);
        return token;
    }

    /** @return the player the token was given to, if they still have it */
    Optional<K> find(byte[] token) {
        return Optional.ofNullable(players.get(HexFormat.of()
                                                   .formatHex(token)));
    }

    /** The player has left for good, or has been given back their character: their token no longer works. */
    void forget(K key) {
        var text = tokens.remove(key);
        if (text != null) {
            players.remove(text);
        }
    }
}
