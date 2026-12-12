package dev.midnightcoder.server.session;

import dev.midnightcoder.server.account.Accounts;
import dev.midnightcoder.server.account.Friend;
import dev.midnightcoder.server.chat.FriendRules;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/**
 * Keeps friends lists with the accounts.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
record AccountFriends(Accounts accounts) implements FriendRules.Store {

    @Override
    public CompletableFuture<Optional<Friend>> add(long accountId, String username) {
        return accounts.addFriend(accountId, username);
    }

    @Override
    public void remove(long accountId, long friendId) {
        accounts.removeFriend(accountId, friendId);
    }
}
