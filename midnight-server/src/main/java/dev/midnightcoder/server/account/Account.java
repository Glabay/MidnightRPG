package dev.midnightcoder.server.account;

/**
 * An account as it's stored. The hash and salt never leave the server, and are never logged.
 *
 * @param username the name as it was registered, which is how it's shown
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public record Account(
    long id,
    String username,
    byte[] passwordHash,
    byte[] salt,
    int iterations,
    boolean banned,
    boolean muted
) {

    @Override
    public String toString() {
        return "Account[id=%d, username=%s]".formatted(id, username);
    }
}
