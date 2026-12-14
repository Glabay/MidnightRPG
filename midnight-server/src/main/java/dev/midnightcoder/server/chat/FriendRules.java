package dev.midnightcoder.server.chat;

import dev.midnightcoder.server.account.Friend;
import dev.midnightcoder.server.account.Usernames;
import dev.midnightcoder.shared.net.ServerPacket;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;

/**
 * Each player's friends list: up to {@link ServerPacket.FriendList#MAX_FRIENDS} other accounts, kept with the
 * account, and whether each can be messaged now. A friend still on the tutorial shows as offline, as they can't
 * receive messages. Seeing a friend's status doesn't need them to add the player back. Used only on the game thread.
 *
 * @param <K> what a player is known by, such as their session
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class FriendRules<K> {
    private static final Logger log = LoggerFactory.getLogger(FriendRules.class);
    static final String FULL = "Your friends list is full.";
    static final String ALREADY = "They're already on your friends list.";
    static final String YOURSELF = "You can't add yourself to your friends list.";
    static final String NO_SUCH_PLAYER = "There's no player with that name.";
    static final String NOT_NOW = "Your friends list can't be changed just now. Please try again.";

    /** Where friends lists are kept. */
    public interface Store {
        /** @return the friend added; empty when no account has that name */
        CompletableFuture<Optional<Friend>> add(long accountId, String username);

        void remove(long accountId, long friendId);
    }

    /** What friends lists need to know of a player. */
    public interface Players<K> {
        /** @return whether the player has finished the tutorial, and so can be messaged */
        boolean finishedTutorial(K key);
    }

    private final Store store;
    private final Players<K> players;
    private final Map<K, Holder> holders = new LinkedHashMap<>();

    public FriendRules(Store store, Players<K> players) {
        this.store = store;
        this.players = players;
    }

    /** A player who just logged in, with the friends their account keeps. */
    public void enter(K key, long accountId, String username, List<Friend> friends) {
        holders.put(key, new Holder(accountId, username, friends));
    }

    public void leave(K key) {
        holders.remove(key);
    }

    /** The player asks to add the player of that username; the account is looked up, and the list changes after. */
    public void add(K key, String username) {
        var holder = holders.get(key);
        if (holder == null) {
            return;
        }
        var wanted = Usernames.key(username.strip());
        if (holder.friends.size() + holder.adding.size() >= ServerPacket.FriendList.MAX_FRIENDS) {
            holder.tell(FULL);
        }
        else if (wanted.equals(Usernames.key(holder.username))) {
            holder.tell(YOURSELF);
        }
        else if (holder.has(wanted)) {
            holder.tell(ALREADY);
        }
        else if (! wanted.isEmpty() && Usernames.problemWith(username.strip()) == null) {
            holder.adding.add(store.add(holder.accountId, username.strip()));
        }
        else {
            holder.tell(NO_SUCH_PLAYER);
        }
    }

    public void remove(K key, String username) {
        var holder = holders.get(key);
        if (holder == null) {
            return;
        }
        var wanted = Usernames.key(username);
        holder.friends.stream()
            .filter(friend -> Usernames.key(friend.username())
                .equals(wanted))
            .findFirst()
            .ifPresent(friend -> {
                holder.friends.remove(friend);
                store.remove(holder.accountId, friend.accountId());
            });
    }

    /** Adds the friends whose accounts have been looked up since the last tick. */
    public void tick() {
        holders.values()
            .forEach(Holder::collect);
    }

    /** Sends each player their list, and anything they were told, when it changed since it was last sent. */
    public void sync(BiConsumer<K, ServerPacket> send) {
        var online = new HashSet<Long>();
        holders.forEach((key, holder) -> {
            if (players.finishedTutorial(key)) {
                online.add(holder.accountId);
            }
        });
        holders.forEach((key, holder) -> {
            holder.outbox.forEach(packet -> send.accept(key, packet));
            holder.outbox.clear();
            var list = holder.list(online);
            if (! list.equals(holder.sent)) {
                holder.sent = list;
                send.accept(key, list);
            }
        });
    }

    /** One player's friends, the lookups still under way, and what they are still to be told. */
    private static final class Holder {
        final long accountId;
        final String username;
        final List<Friend> friends;
        final List<CompletableFuture<Optional<Friend>>> adding = new ArrayList<>();
        final List<ServerPacket> outbox = new ArrayList<>();
        ServerPacket.FriendList sent;

        Holder(long accountId, String username, List<Friend> friends) {
            this.accountId = accountId;
            this.username = username;
            this.friends = new ArrayList<>(friends);
        }

        boolean has(String key) {
            return friends.stream()
                .anyMatch(friend -> Usernames.key(friend.username())
                    .equals(key));
        }

        void tell(String text) {
            outbox.add(new ServerPacket.GameMessage(text));
        }

        void collect() {
            adding.removeIf(lookup -> {
                if (! lookup.isDone()) {
                    return false;
                }
                try {
                    lookup.join()
                        .ifPresentOrElse(this::added, () -> tell(NO_SUCH_PLAYER));
                }
                catch (RuntimeException e) {
                    log.error("Couldn't add a friend for account {}", accountId, e);
                    tell(NOT_NOW);
                }
                return true;
            });
        }

        private void added(Friend friend) {
            if (! has(Usernames.key(friend.username()))) {
                friends.add(friend);
            }
        }

        ServerPacket.FriendList list(Set<Long> online) {
            return new ServerPacket.FriendList(friends.stream()
                                                   .map(friend -> new ServerPacket.FriendStatus(
                                                       friend.username(),
                                                       online.contains(friend.accountId())
                                                   ))
                                                   .toList());
        }
    }
}
