package dev.midnightcoder.rpg.ui.chat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Tests for the chat box's lines and channels.
 *
 * @author Glabay | The Midnight Coder
 * @project MidnightRPG
 * @social Discord: Glabay
 * @website <a href="https://midnightcoder.dev">Midnight Coder</a>
 * @since 2026-12-12
 */
@DisplayName("Chat log")
class ChatLogTest {
    private final ChatLog log = new ChatLog();

    @Test
    @DisplayName("All shows every line, and each other tab only its own, newest last")
    void channels() {
        log.add(ChatLog.Channel.SYSTEM, "You get some logs.");
        log.add(ChatLog.Channel.PUBLIC, "Zezima: hi");
        log.add(ChatLog.Channel.SYSTEM, "You light a fire.");
        assertEquals(List.of("You get some logs.", "Zezima: hi", "You light a fire."), texts(ChatLog.Channel.ALL, 6));
        assertEquals(List.of("You get some logs.", "You light a fire."), texts(ChatLog.Channel.SYSTEM, 6));
        assertEquals(List.of("Zezima: hi"), texts(ChatLog.Channel.PUBLIC, 6));
        assertEquals(List.of(), texts(ChatLog.Channel.PRIVATE, 6));
    }

    @Test
    @DisplayName("a tab shows its newest lines, and only the newest hundred are kept")
    void newest() {
        for (var i = 1; i <= ChatLog.KEPT + 5; i++) {
            log.add(ChatLog.Channel.SYSTEM, "line " + i);
        }
        assertEquals(List.of("line 104", "line 105"), texts(ChatLog.Channel.SYSTEM, 2));
        assertEquals(ChatLog.KEPT, log.newest(ChatLog.Channel.ALL, 1000).size());
        assertEquals("line 6", log.newest(ChatLog.Channel.ALL, 1000).getFirst().text());
    }

    @Test
    @DisplayName("no line is put in the All tab itself")
    void notInAll() {
        assertThrows(IllegalArgumentException.class, () -> log.add(ChatLog.Channel.ALL, "hm"));
    }

    private List<String> texts(ChatLog.Channel channel, int count) {
        return log.newest(channel, count).stream().map(ChatLog.Line::text).toList();
    }
}
