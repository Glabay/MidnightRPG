package dev.midnightcoder.rpg.net;

import java.time.Duration;
import java.util.Optional;

/**
 * Taking the character back after the connection drops in play: the token the server gave, sent once a new
 * connection is ready, for as long as the server keeps the character waiting.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class Reconnect {
    /** How long the server keeps the character waiting in the world. */
    static final Duration WINDOW = Duration.ofSeconds(30);

    private byte[] token;
    private long deadlineNanos;
    private boolean sent;

    /** The connection dropped in play; the character can be taken back with the token until the window closes. */
    public void dropped(byte[] token, long nowNanos) {
        this.token = token;
        deadlineNanos = nowNanos + WINDOW.toNanos();
        sent = false;
    }

    /** @return whether the game is still trying to take the character back */
    public boolean active() {
        return token != null;
    }

    /** @return whether the window has closed without the token being sent, which ends the attempt */
    public boolean expired(long nowNanos) {
        if (token == null || sent || nowNanos - deadlineNanos < 0) {
            return false;
        }
        token = null;
        return true;
    }

    /** @return the token to send now, once, if a connection is ready and the window is open */
    public Optional<byte[]> due(boolean connected, long nowNanos) {
        if (token == null || sent || !connected || nowNanos - deadlineNanos >= 0) {
            return Optional.empty();
        }
        sent = true;
        return Optional.of(token);
    }

    /** @return whether the token was sent, so the login answer is to it */
    public boolean sent() {
        return token != null && sent;
    }

    /** The server answered, or the player logged in another way: the attempt is over. */
    public void finish() {
        token = null;
        sent = false;
    }
}
