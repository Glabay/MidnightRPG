package dev.midnightcoder.server.account;

import dev.midnightcoder.server.item.StoredItem;
import dev.midnightcoder.server.skill.StoredSkill;
import dev.midnightcoder.server.tutorial.StoredTutorial;
import dev.midnightcoder.server.world.StoredPlace;

import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * How an attempt to log in or register turned out.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-11
 */
public sealed interface LoginOutcome {
    String WRONG_DETAILS = "Invalid username or password.";

    /**
     * @param save  the account's saved game, compressed; empty when it has none
     * @param items  what the account carries, wears and banks; none for a new account
     * @param skills the account's experience in each skill; none for a new account
     * @param health the account's health when it last left the game; empty if it never did
     * @param tutorial the account's tutorial progress; empty for one that hasn't started it
     * @param place    where the account's player last stood; empty for a new player
     * @param muted    whether the account may not chat
     * @param friends  the accounts on its friends list
     */
    record LoggedIn(
        long accountId,
        String username,
        boolean newAccount,
        byte[] save,
        List<StoredItem> items,
        List<StoredSkill> skills,
        OptionalInt health,
        Optional<StoredTutorial> tutorial,
        Optional<StoredPlace> place,
        boolean muted,
        List<Friend> friends
    ) implements LoginOutcome {
        public LoggedIn {
            items = List.copyOf(items);
            skills = List.copyOf(skills);
        }

        @Override
        public String toString() {
            return "LoggedIn[accountId=%d, username=%s, newAccount=%s]".formatted(accountId, username, newAccount);
        }
    }

    /** The name or password didn't match an account; counted against the name, to slow down guessing. */
    record WrongDetails(String usernameKey) implements LoginOutcome {}

    /** Refused for a reason the player can act on, such as a taken name. */
    record Refused(String reason) implements LoginOutcome {}
}
