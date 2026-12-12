package dev.midnightcoder.server.session;

/**
 * Where a connection is on its way into the game. It only moves forward, and a packet that doesn't belong to the
 * current state closes the connection.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public enum SessionState {
    /** Waiting for the client to say which protocol it speaks. */
    HANDSHAKE,
    /** Waiting for the client's cache manifest. */
    CACHE_CHECK,
    /** Sending the client the cache tables it's missing. */
    CACHE_UPDATE,
    /** Waiting for the player to log in or register. */
    LOGIN,
    /** Checking the player's name and password. */
    AUTHENTICATING,
    /** Playing. */
    IN_GAME
}
