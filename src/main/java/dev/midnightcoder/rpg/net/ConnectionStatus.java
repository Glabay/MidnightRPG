package dev.midnightcoder.rpg.net;

/**
 * How the connection to the server stands, with what to tell the player about it.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface ConnectionStatus {

    String message();

    record Connecting() implements ConnectionStatus {
        @Override
        public String message() {
            return "Connecting to the server...";
        }
    }

    /** The server accepted the handshake. */
    record Connected() implements ConnectionStatus {
        @Override
        public String message() {
            return "Connected to the server.";
        }
    }

    /** The server won't talk to this version of the game; trying again won't help. */
    record Rejected(String message) implements ConnectionStatus {
    }

    /**
     * There's no connection: the server couldn't be reached or the connection was lost, which is worth trying again,
     * or the game's own settings are wrong, which isn't until they're fixed.
     */
    record Offline(String message, boolean worthRetrying) implements ConnectionStatus {
    }
}
