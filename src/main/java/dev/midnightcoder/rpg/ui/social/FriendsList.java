package dev.midnightcoder.rpg.ui.social;

import dev.midnightcoder.shared.net.ServerPacket;

import java.util.Comparator;
import java.util.List;

/**
 * The player's friends as the server last sent them, always in order: everyone online first, then everyone offline,
 * each alphabetically, ignoring case.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
public final class FriendsList {
    private static final Comparator<ServerPacket.FriendStatus> ORDER =
        Comparator.comparing((ServerPacket.FriendStatus friend) -> !friend.online())
            .thenComparing(ServerPacket.FriendStatus::username, String.CASE_INSENSITIVE_ORDER);

    private List<ServerPacket.FriendStatus> friends = List.of();

    public void set(List<ServerPacket.FriendStatus> friends) {
        this.friends = friends.stream().sorted(ORDER).toList();
    }

    public List<ServerPacket.FriendStatus> friends() {
        return friends;
    }

    public int size() {
        return friends.size();
    }
}
