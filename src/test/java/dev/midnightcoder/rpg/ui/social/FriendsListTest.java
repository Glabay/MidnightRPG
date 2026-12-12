package dev.midnightcoder.rpg.ui.social;

import dev.midnightcoder.shared.net.ServerPacket;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for the order friends are listed in.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Friends list")
class FriendsListTest {

    @Test
    @DisplayName("online friends come first, then offline ones, each A to Z ignoring case")
    void order() {
        var list = new FriendsList();
        list.set(List.of(friend("zed", true), friend("Bob", false), friend("alice", false), friend("Carol", true)));
        assertEquals(List.of(friend("Carol", true), friend("zed", true), friend("alice", false), friend("Bob", false)),
            list.friends());
    }

    private static ServerPacket.FriendStatus friend(String name, boolean online) {
        return new ServerPacket.FriendStatus(name, online);
    }
}
