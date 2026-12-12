package dev.midnightcoder.server.chat;

import dev.midnightcoder.server.TestServers;
import dev.midnightcoder.server.world.ServerWorld;
import dev.midnightcoder.server.world.WorldRules;
import dev.midnightcoder.shared.net.ServerPacket;
import dev.midnightcoder.shared.world.TilePoint;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static dev.midnightcoder.server.TestServers.EAST_REGION;
import static dev.midnightcoder.server.TestServers.WEST_REGION;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Tests for public chat: who hears it, and who may not speak.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Chat rules")
class ChatRulesTest {
    private static ServerWorld world;

    private final Set<String> onIsland = new HashSet<>();
    private final Set<String> muted = new HashSet<>();
    private final List<String> sent = new ArrayList<>();
    private WorldRules<String> places;
    private ChatRules<String> chat;

    @BeforeAll
    static void loadWorld(@TempDir Path folder) throws Exception {
        var cache = folder.resolve(TestServers.CACHE_FILE);
        TestServers.writeCache(cache);
        world = ServerWorld.load(cache);
    }

    @BeforeEach
    void setUp() {
        places = new WorldRules<>(world);
        chat = new ChatRules<>(places, new ChatRules.Players<>() {
            @Override
            public boolean finishedTutorial(String key) {
                return !onIsland.contains(key);
            }

            @Override
            public boolean muted(String key) {
                return muted.contains(key);
            }
        });
    }

    @Test
    @DisplayName("everyone in the speaker's region who has left the tutorial hears them, the speaker too, as plain text")
    void heardInTheRegion() {
        placed("alice", WEST_REGION);
        placed("bob", WEST_REGION);
        placed("carol", EAST_REGION);
        placed("dave", WEST_REGION);
        onIsland.add("dave");
        chat.say("alice", "  Hello\u0007 there ", 0);
        var hello = new ServerPacket.PublicChatMessage("alice", "Hello there");
        assertEquals(List.of("alice " + hello, "bob " + hello), sync());
    }

    @Test
    @DisplayName("a player on the tutorial, or muted, is told they can't chat, and nobody hears them")
    void mayNotSpeak() {
        placed("alice", WEST_REGION);
        placed("bob", WEST_REGION);
        onIsland.add("alice");
        muted.add("bob");
        chat.say("alice", "hi", 0);
        chat.say("bob", "hi", 0);
        assertEquals(List.of("alice " + new ServerPacket.GameMessage(ChatRules.ON_ISLAND),
            "bob " + new ServerPacket.GameMessage(ChatRules.MUTED)), sync());
    }

    @Test
    @DisplayName("an empty or overlong message goes nowhere, and spamming is throttled")
    void limits() {
        placed("alice", WEST_REGION);
        chat.say("alice", "   ", 0);
        chat.say("alice", "a".repeat(81), 0);
        assertEquals(List.of(), sync());
        for (var said = 0; said < 4; said++) {
            chat.say("alice", "spam", 0);
        }
        var heard = sync();
        assertEquals(4, heard.size());
        assertEquals("alice " + new ServerPacket.GameMessage(ChatRules.TOO_FAST), heard.getLast());
    }

    @Test
    @DisplayName("a private message reaches the player named, in any region, matched as names are, and the sender sees it sent")
    void whisper() {
        placed("alice", WEST_REGION);
        placed("Bob Smith", EAST_REGION);
        chat.whisper("alice", "bOB_smith", " hey ", 0);
        assertEquals(List.of("alice " + new ServerPacket.PrivateMessageSent("Bob Smith", "hey"),
            "Bob Smith " + new ServerPacket.PrivateMessageReceived("alice", "hey")), sync());
    }

    @Test
    @DisplayName("a message to nobody, or to a player on the tutorial, is answered as if they were offline")
    void offline() {
        placed("alice", WEST_REGION);
        placed("bob", WEST_REGION);
        onIsland.add("bob");
        chat.whisper("alice", "bob", "hey", 0);
        chat.whisper("alice", "nobody", "hey", 0);
        var offline = "alice " + new ServerPacket.GameMessage(ChatRules.OFFLINE);
        assertEquals(List.of(offline, offline), sync());
    }

    @Test
    @DisplayName("a player on the tutorial or muted can't send one, and it counts against the chat limit")
    void whisperLimits() {
        placed("alice", WEST_REGION);
        placed("bob", WEST_REGION);
        onIsland.add("alice");
        chat.whisper("alice", "bob", "hey", 0);
        assertEquals(List.of("alice " + new ServerPacket.GameMessage(ChatRules.ON_ISLAND)), sync());
        onIsland.clear();
        muted.add("alice");
        chat.whisper("alice", "bob", "hey", 0);
        assertEquals(List.of("alice " + new ServerPacket.GameMessage(ChatRules.MUTED)), sync());
        muted.clear();
        chat.say("alice", "one", 0);
        chat.say("alice", "two", 0);
        chat.whisper("alice", "bob", "three", 0);
        sync();
        chat.whisper("alice", "bob", "four", 0);
        assertEquals(List.of("alice " + new ServerPacket.GameMessage(ChatRules.TOO_FAST)), sync());
    }

    private void placed(String name, int regionId) {
        places.enter(name, name);
        places.place(name, regionId, new TilePoint(5, 5));
    }

    private List<String> sync() {
        sent.clear();
        chat.sync((to, packet) -> sent.add(to + " " + packet));
        return List.copyOf(sent);
    }
}
