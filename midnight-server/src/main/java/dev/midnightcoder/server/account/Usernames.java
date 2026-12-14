package dev.midnightcoder.server.account;

import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The rules for usernames. Names are unique whatever their case, and a space and an underscore count as the same,
 * so "Zezima", "zezima" and "ZEZIMA" are one name, as are "Iron Man" and "iron_man".
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public final class Usernames {
    public static final int MAX_LENGTH = 12;
    private static final Pattern ALLOWED = Pattern.compile("[A-Za-z0-9 _]+");
    /** Names a player could use to pass for staff or the game itself. */
    private static final Set<String> RESERVED = Set.of(
        "admin", "administrator", "mod", "moderator", "staff", "system", "server", "midnight",
        "midnightrpg", "support", "owner", "dev", "developer", "null"
    );

    private Usernames() {
    }

    /** @return what's wrong with a name for a new account, or {@code null} when it will do */
    public static String problemWith(String username) {
        if (username.isEmpty()) {
            return "Please enter a username.";
        }
        if (username.length() > MAX_LENGTH) {
            return "Your username can't be longer than %d characters.".formatted(MAX_LENGTH);
        }
        if (! ALLOWED.matcher(username)
            .matches()) {
            return "Your username can only use letters, numbers, spaces and underscores.";
        }
        if (username.startsWith(" ") || username.endsWith(" ")) {
            return "Your username can't start or end with a space.";
        }
        if (username.contains("  ")) {
            return "Your username can't have two spaces in a row.";
        }
        if (RESERVED.contains(key(username).replace(" ", ""))) {
            return "That username isn't allowed.";
        }
        return null;
    }

    /** @return the form names are compared in */
    public static String key(String username) {
        return username.replace('_', ' ')
            .toLowerCase(Locale.ROOT);
    }
}
