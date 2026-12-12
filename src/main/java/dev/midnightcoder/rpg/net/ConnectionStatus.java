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

    /** The server accepted the handshake and is comparing the game's data with its own. */
    record CheckingCache() implements ConnectionStatus {
        @Override
        public String message() {
            return "Checking the game's data...";
        }
    }

    /** The server is sending the tables of the game's data that differ from its own. */
    record UpdatingCache(int tablesDone, int tables, long bytesDone, long bytes) implements ConnectionStatus {
        @Override
        public String message() {
            return "Updating the game's data: %d%% (%.1f of %.1f MB)"
                .formatted(percent(), bytesDone / 1_048_576.0, bytes / 1_048_576.0);
        }

        public int percent() {
            return bytes == 0 ? 100 : (int) (bytesDone * 100 / bytes);
        }
    }

    /**
     * The game's data matches the server's, and the connection is ready for logging in.
     *
     * @param cacheUpdated whether the data was just updated, so the game must load it again
     */
    record Connected(boolean cacheUpdated) implements ConnectionStatus {
        @Override
        public String message() {
            return "Connected to the server.";
        }
    }

    /** The server is checking the player's name and password. */
    record LoggingIn() implements ConnectionStatus {
        @Override
        public String message() {
            return "Logging in...";
        }
    }

    record LoggedIn(String username) implements ConnectionStatus {
        @Override
        public String message() {
            return "Logged in as %s.".formatted(username);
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
