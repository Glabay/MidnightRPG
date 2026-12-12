package dev.midnightcoder.server.chat;

import dev.midnightcoder.server.account.Friend;
import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Tests for friends lists: adding and removing, their limit, and who shows as online.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Friend rules")
class FriendRulesTest {
    private static final Friend BOB = new Friend(2, "Bob Smith");

    private final Map<String, Friend> accounts = new HashMap<>(Map.of("bob smith", BOB, "carol", new Friend(3, "Carol")));
    private final List<String> removed = new ArrayList<>();
    private final Set<String> onIsland = new HashSet<>();
    private final List<CompletableFuture<Optional<Friend>>> lookups = new ArrayList<>();
    private final FriendRules<String> friends = new FriendRules<>(new FriendRules.Store() {
        @Override
        public CompletableFuture<Optional<Friend>> add(long accountId, String username) {
            var lookup = new CompletableFuture<Optional<Friend>>();
            lookups.add(lookup);
            lookup.complete(Optional.ofNullable(accounts.get(username.toLowerCase().replace('_', ' '))));
            return lookup;
        }

        @Override
        public void remove(long accountId, long friendId) {
            removed.add(accountId + "->" + friendId);
        }
    }, key -> !onIsland.contains(key));

    @Test
    @DisplayName("a friend found by name is added once looked up, and shows online only while in the game and off the tutorial")
    void addAndStatus() {
        friends.enter("alice", 1, "alice", List.of());
        assertEquals(List.of(list()), sync("alice"), "an empty list is sent at login");
        friends.add("alice", "bob_smith");
        friends.tick();
        assertEquals(List.of(list(offline("Bob Smith"))), sync("alice"));

        friends.enter("bob", 2, "Bob Smith", List.of());
        onIsland.add("bob");
        assertEquals(List.of(), sync("alice"), "nothing changed for alice: bob is on the tutorial");
        onIsland.clear();
        assertEquals(List.of(list(online("Bob Smith"))), sync("alice"));
        friends.leave("bob");
        assertEquals(List.of(list(offline("Bob Smith"))), sync("alice"));
    }

    @Test
    @DisplayName("an unknown name, yourself, or a friend already there is refused with a reason")
    void refusals() {
        friends.enter("alice", 1, "Alice", List.of(BOB));
        sync("alice");
        friends.add("alice", "nobody");
        friends.add("alice", "ALICE");
        friends.add("alice", "Bob_Smith");
        friends.add("alice", "a name far too long");
        friends.tick();
        assertEquals(List.of(message(FriendRules.YOURSELF), message(FriendRules.ALREADY),
            message(FriendRules.NO_SUCH_PLAYER), message(FriendRules.NO_SUCH_PLAYER)), sync("alice"));
    }

    @Test
    @DisplayName("a list holds at most a hundred friends")
    void full() {
        var hundred = IntStream.range(0, ServerPacket.FriendList.MAX_FRIENDS)
            .mapToObj(i -> new Friend(100 + i, "Friend " + i)).toList();
        friends.enter("alice", 1, "Alice", hundred);
        sync("alice");
        friends.add("alice", "Carol");
        assertEquals(List.of(message(FriendRules.FULL)), sync("alice"));
        assertTrue(lookups.isEmpty(), "the full list doesn't look anyone up");
    }

    @Test
    @DisplayName("removing a friend by name takes them off the list and the account")
    void remove() {
        friends.enter("alice", 1, "Alice", List.of(BOB, new Friend(3, "Carol")));
        sync("alice");
        friends.remove("alice", "bob smith");
        assertEquals(List.of(list(offline("Carol"))), sync("alice"));
        assertEquals(List.of("1->2"), removed);
    }

    private List<ServerPacket> sync(String name) {
        var sent = new ArrayList<ServerPacket>();
        friends.sync((to, packet) -> {
            if (to.equals(name)) {
                sent.add(packet);
            }
        });
        return sent;
    }

    private static ServerPacket.FriendList list(ServerPacket.FriendStatus... statuses) {
        return new ServerPacket.FriendList(List.of(statuses));
    }

    private static ServerPacket.FriendStatus online(String name) {
        return new ServerPacket.FriendStatus(name, true);
    }

    private static ServerPacket.FriendStatus offline(String name) {
        return new ServerPacket.FriendStatus(name, false);
    }

    private static ServerPacket message(String text) {
        return new ServerPacket.GameMessage(text);
    }
}
